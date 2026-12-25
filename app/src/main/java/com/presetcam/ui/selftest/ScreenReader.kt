package com.presetcam.ui.selftest

import android.app.Activity
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import com.presetcam.domain.selftest.FullTestPlan
import com.presetcam.domain.selftest.PixelStats
import com.presetcam.domain.selftest.ScreenInfo
import com.presetcam.domain.selftest.ScreenProbe
import com.presetcam.domain.selftest.ScreenRead
import com.presetcam.domain.selftest.UiNode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Reads what is on the app's screen for the self-test's user-experience cases: every element's
 * place and size, its name as a screen reader says it, its text size and whether the text fits,
 * and the text's contrast measured on a copy of the screen. [show] brings up the screen asked for.
 */
class ScreenReader(
    val activity: Activity,
    private val show: suspend (FullTestPlan.Screen) -> Unit,
) : ScreenProbe {
    override suspend fun read(screen: FullTestPlan.Screen): ScreenRead? {
        val start = System.nanoTime()
        withContext(Dispatchers.Main) { show(screen) }
        // The screen counts as open once its elements stop changing.
        var last = -1
        var steady = 0
        var nodes: List<UiNode> = emptyList()
        val deadline = start + OPEN_LIMIT_NS
        while (System.nanoTime() < deadline) {
            nodes = withContext(Dispatchers.Main) { readNodes() } ?: emptyList()
            val sig = nodes.sumOf { it.left * 31 + it.top * 17 + it.width + it.name.hashCode() }
            if (nodes.isNotEmpty() && sig == last) {
                steady++
                if (steady >= 2) break
            } else {
                steady = 0
            }
            last = sig
            delay(POLL_MS)
        }
        val openMs = ((System.nanoTime() - start) / 1_000_000 - 2 * POLL_MS).coerceAtLeast(0)
        if (nodes.isEmpty()) return null
        val shot = capture()
        val withContrast = if (shot == null) nodes else withContext(Dispatchers.Default) { nodes.map { n -> contrastOf(n, shot) } }
        shot?.recycle()
        return ScreenRead(withContrast, info(), openMs, note = if (shot == null) "The screen copy for contrast could not be taken" else null)
    }

    private fun info(): ScreenInfo {
        val view = activity.window.decorView
        val m = activity.resources.displayMetrics
        val bars = androidx.core.view.ViewCompat.getRootWindowInsets(view)?.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        return ScreenInfo(view.width.takeIf { it > 0 } ?: m.widthPixels, view.height.takeIf { it > 0 } ?: m.heightPixels, m.density, bars?.top ?: 0, bars?.bottom ?: 0)
    }

    private fun root(): ViewRootForTest? {
        fun search(v: View): ViewRootForTest? {
            if (v is ViewRootForTest) return v
            if (v is android.view.ViewGroup) for (i in 0 until v.childCount) search(v.getChildAt(i))?.let { return it }
            return null
        }
        return search(activity.window.decorView)
    }

    private fun readNodes(): List<UiNode>? {
        val root = root() ?: return null
        val out = mutableListOf<UiNode>()
        val density = activity.resources.displayMetrics.density
        val fontScale = activity.resources.configuration.fontScale
        fun ownName(n: SemanticsNode): String {
            val desc = n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ").orEmpty()
            val text = n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }.orEmpty()
            return desc.ifBlank { text }
        }
        fun mergedName(n: SemanticsNode): String {
            val own = ownName(n)
            if (own.isNotBlank()) return own
            return n.children.filter { it.config.getOrNull(SemanticsActions.OnClick) == null }.joinToString(" ") { mergedName(it) }.trim()
        }
        fun walk(n: SemanticsNode) {
            val b = n.boundsInWindow
            val hidden = n.config.getOrNull(SemanticsProperties.InvisibleToUser) != null
            if (!hidden && b.width > 0f && b.height > 0f) {
                val clickable = n.config.getOrNull(SemanticsActions.OnClick) != null
                val text = n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }
                var overflow = false
                var sp: Float? = null
                if (!text.isNullOrBlank()) {
                    val layouts = mutableListOf<TextLayoutResult>()
                    runCatching { n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts) }
                    layouts.firstOrNull()?.let { l ->
                        val p = l.multiParagraph
                        overflow = p.didExceedMaxLines || (l.lineCount == 1 && p.maxIntrinsicWidth > l.size.width + 1f) || p.height > l.size.height + 1f
                        val size = l.layoutInput.style.fontSize
                        sp = if (size.isSp) size.value * fontScale else if (size.isEm) null else null
                        if (sp == null && l.lineCount > 0) sp = (p.getLineBottom(0) - p.getLineTop(0)) / density / LINE_TO_SP
                    }
                }
                if (clickable || !text.isNullOrBlank()) {
                    out += UiNode(
                        left = b.left.toInt(), top = b.top.toInt(), right = b.right.toInt(), bottom = b.bottom.toInt(),
                        clickable = clickable,
                        name = if (clickable) mergedName(n) else ownName(n),
                        text = text,
                        textOverflow = overflow,
                        fontSp = sp,
                        tag = n.config.getOrNull(SemanticsProperties.TestTag),
                        clipped = n.size.width > b.width + 1f || n.size.height > b.height + 1f,
                    )
                }
            }
            n.children.forEach(::walk)
        }
        walk(root.semanticsOwner.unmergedRootSemanticsNode)
        return out
    }

    private suspend fun capture(): Bitmap? {
        val view = activity.window.decorView
        if (view.width <= 0 || view.height <= 0) return null
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val ok = suspendCancellableCoroutine { cont ->
            runCatching {
                PixelCopy.request(activity.window, bmp, { result -> if (cont.isActive) cont.resume(result == PixelCopy.SUCCESS) }, Handler(Looper.getMainLooper()))
            }.onFailure { if (cont.isActive) cont.resume(false) }
        }
        return if (ok) bmp else bmp.recycle().let { null }
    }

    private fun contrastOf(n: UiNode, shot: Bitmap): UiNode {
        if (n.text.isNullOrBlank()) return n
        val l = n.left.coerceIn(0, shot.width - 1)
        val t = n.top.coerceIn(0, shot.height - 1)
        val r = n.right.coerceIn(l + 1, shot.width)
        val b = n.bottom.coerceIn(t + 1, shot.height)
        val w = r - l
        val h = b - t
        if (w < 2 || h < 2) return n
        val px = IntArray(w * h)
        shot.getPixels(px, 0, w, l, t, w, h)
        return n.copy(contrast = PixelStats.textContrast(px))
    }

    private companion object {
        const val POLL_MS = 150L
        const val OPEN_LIMIT_NS = 6_000_000_000L
        /** A line is about 1.2 to 1.4 times the font size; 1.3 turns a line height into an sp size. */
        const val LINE_TO_SP = 1.3f
    }
}
