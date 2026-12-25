package com.presetcam.ui.selftest

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.presetcam.domain.selftest.CaseResult
import com.presetcam.domain.selftest.CaseStatus
import com.presetcam.domain.selftest.FullTestReport
import com.presetcam.domain.selftest.RunPhase
import com.presetcam.domain.selftest.RunSnapshot
import com.presetcam.domain.selftest.TestArea
import com.presetcam.domain.selftest.TestCase
import com.presetcam.processing.selftest.FullTestHub
import com.presetcam.ui.halo.AccentButton
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.DuoIcon
import com.presetcam.ui.halo.HaloChip
import com.presetcam.ui.halo.PageTop
import com.presetcam.ui.halo.PlainIconButton
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.HaloType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Which cases the list shows. */
private enum class ListFilter(val label: String) {
    ALL("All"),
    LEFT("Left"),
    PROBLEMS("Problems"),
    PASS("Passed"),
    SKIPPED("Skipped"),
}

/**
 * The full self-test (Settings > Diagnostics > Full self-test), in style A: the run's progress
 * and counts, one main action (Start, Pause or Resume), Stop, Export and Share, and every case
 * of the plan with its state. A case opens to show its steps, what was expected, what happened,
 * its timings, measurements, problems, remarks and pictures.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun FullTestScreen(hub: FullTestHub, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snap by hub.runner.snapshot.collectAsState()
    var filter by rememberSaveable { mutableStateOf(ListFilter.ALL) }
    var areas by rememberSaveable { mutableStateOf(TestArea.entries.map { it.name }.toSet()) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val running = snap?.phase == RunPhase.RUNNING && hub.runner.running
    val results = remember(snap) { snap?.let { FullTestReport.latest(it) } ?: emptyMap() }
    val counts = remember(snap) { snap?.let { FullTestReport.counts(hub.plan, it) } }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val zip = hub.export() ?: return@runCatching false
                    context.contentResolver.openOutputStream(uri)?.use { out -> zip.inputStream().use { it.copyTo(out) } } != null
                }.getOrDefault(false)
            }
            message = if (ok) "Saved the results and the run's state" else "Could not save the file"
        }
    }

    fun share(file: File, type: String) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".probe", file)
        val send = Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, "PresetCam self-test ${file.nameWithoutExtension}")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            context.startActivity(Intent.createChooser(send, "Share the self-test").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            message = "No app can receive the file"
        }
    }

    var packing by remember { mutableStateOf(false) }
    fun exportResults() {
        if (packing) return
        packing = true
        message = "Writing the results with full-size photos…"
        scope.launch {
            val r = runCatching { hub.exportResults() }.getOrNull()
            packing = false
            message = when {
                r == null -> "Could not write the results"
                r.parts.isEmpty() -> "Could not write to Downloads"
                !r.zipped -> "Results saved as one file (${r.bytes / 1_000_000} MB of pictures) in ${r.folder}" +
                    if (r.missing > 0) ". ${r.missing} photos could not be read" else ""
                else -> "Results saved as ${r.parts.size} zip parts under 28 MB each in ${r.folder}" +
                    if (r.missing > 0) ". ${r.missing} photos could not be read" else ""
            }
        }
    }

    LaunchedEffect(message) {
        if (message != null) {
            delay(6_000)
            message = null
        }
    }

    Box(Modifier.fillMaxSize().background(CamColors.Ink).semantics { testTagsAsResourceId = true }.testTag("full_selftest")) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 120.dp)) {
            item {
                PageTop {
                    PlainIconButton(Duo.ArrowLeft, "Back", onClick = onBack)
                    Text("Full self-test", style = HaloType.Title, color = Color.White, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            item { Summary(hub, snap, counts, running) }
            item {
                Actions(
                    snap = snap,
                    running = running,
                    canResume = hub.runner.canResume(),
                    onStart = {
                        val chosen = TestArea.entries.filter { it.name in areas }.toSet()
                        hub.runner.startNew(if (chosen.size == TestArea.entries.size) null else chosen)
                    },
                    onQuick = {
                        val chosen = TestArea.entries.filter { it.name in areas }.toSet()
                        hub.runner.startNew(if (chosen.size == TestArea.entries.size) null else chosen, quick = true)
                    },
                    onRetest = { hub.runner.retestProblems() },
                    onPause = { hub.runner.pause() },
                    onResume = { hub.runner.resume() },
                    onStop = { hub.runner.stop() },
                    onExport = { saveLauncher.launch("PresetCam-selftest_${snap?.info?.runId ?: "run"}.zip") },
                    onShare = {
                        scope.launch {
                            val zip = hub.export()
                            if (zip == null) message = "Nothing to share yet" else share(zip, "application/zip")
                        }
                    },
                    onResults = { exportResults() },
                    onShareReport = {
                        scope.launch {
                            val f = hub.reportFile()
                            if (f == null) message = "Nothing to share yet" else share(f, "text/html")
                        }
                    },
                )
            }
            if (!running) {
                item {
                    Text("Areas for a new run", style = HaloType.Small, color = CamColors.TextSoft, modifier = Modifier.padding(start = 20.dp, top = 12.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                        TestArea.entries.filter { a -> hub.plan.any { it.area == a } }.forEach { a ->
                            val on = a.name in areas
                            HaloChip("${a.label} (${hub.plan.count { it.area == a }})", active = on) {
                                areas = if (on) areas - a.name else areas + a.name
                            }
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp)) {
                    ListFilter.entries.forEach { f -> HaloChip(f.label, active = filter == f) { filter = f } }
                }
            }
            val shown = hub.plan.filter { tc ->
                val r = results[tc.id]
                when (filter) {
                    ListFilter.ALL -> true
                    ListFilter.LEFT -> r == null
                    ListFilter.PROBLEMS -> r?.status?.isProblem == true
                    ListFilter.PASS -> r?.status == CaseStatus.PASS
                    ListFilter.SKIPPED -> r?.status == CaseStatus.SKIP
                }
            }
            items(shown, key = { it.id }) { tc ->
                CaseRow(
                    hub = hub,
                    case = tc,
                    result = results[tc.id],
                    current = snap?.current == tc.id && running,
                    expanded = open == tc.id,
                    runId = snap?.info?.runId,
                    canRerun = !running && snap != null,
                    onToggle = { open = if (open == tc.id) null else tc.id },
                    onRerun = { hub.runner.rerun(tc.id) },
                )
            }
        }
        message?.let { m ->
            Text(
                m,
                style = HaloType.Label,
                color = CamColors.OnAccent,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(24.dp)
                    .clip(CircleShape).background(Color.White).padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun Summary(hub: FullTestHub, snap: RunSnapshot?, counts: com.presetcam.domain.selftest.RunCounts?, running: Boolean) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (snap == null || counts == null) {
            Text("${hub.plan.size} cases", style = HaloType.Display, color = Color.White)
            Text(
                "Every camera mode and zoom, all ${hub.plan.mapNotNull { it.params["preset"] }.distinct().size} presets, every look, slider and tool, saving, speed and every screen. " +
                    "It runs on its own; keep the phone pointed at a scene for the camera cases. Pause or export at any time.",
                style = HaloType.Body,
                color = CamColors.TextSoft,
            )
            if (com.presetcam.BuildConfig.DEBUG) {
                Text(
                    "This is the debug build. Android doesn't fully compile it, so merges, edits and saving run several times slower " +
                        "and every speed result comes out too slow. For a real run, install PresetCam-${com.presetcam.BuildConfig.VERSION_NAME}.apk (the one without \"debug\").",
                    style = HaloType.Body,
                    color = Color(0xFFFFC46B),
                )
            }
            return@Column
        }
        Text("${counts.done} of ${counts.total}", style = HaloType.Display, color = Color.White, modifier = Modifier.testTag("selftest_progress"))
        Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(CamColors.Divider)) {
            Box(Modifier.fillMaxWidth(if (counts.total == 0) 0f else counts.done / counts.total.toFloat()).height(4.dp).clip(CircleShape).background(Color.White))
        }
        Text(
            "${counts.pass} passed · ${counts.warn} warnings · ${counts.fail} failed · ${counts.error} errors · ${counts.skip} skipped · ${counts.left} left",
            style = HaloType.SmallStrong,
            color = Color.White,
        )
        val phase = if (running) "Running" else snap.phase.label
        Text("$phase · ${FullTestReport.duration(snap.activeMs)} of test time · run ${snap.info.runId}", style = HaloType.Small, color = CamColors.TextSoft)
        if (running) {
            val current = hub.plan.firstOrNull { it.id == snap.current }
            if (current != null) Text("Now: ${current.id} ${current.title}", style = HaloType.Label, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        snap.note?.let { Text(it, style = HaloType.Small, color = CamColors.TextSoft) }
    }
}

@Composable
private fun Actions(
    snap: RunSnapshot?,
    running: Boolean,
    canResume: Boolean,
    onStart: () -> Unit,
    onQuick: () -> Unit,
    onRetest: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onExport: () -> Unit,
    onShare: () -> Unit,
    onShareReport: () -> Unit,
    onResults: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                running -> AccentButton("Pause", icon = Duo.Pause, modifier = Modifier.testTag("selftest_pause"), onClick = onPause)
                canResume -> AccentButton("Resume", icon = Duo.Play, modifier = Modifier.testTag("selftest_resume"), onClick = onResume)
                else -> AccentButton(if (snap == null) "Start" else "Start again", icon = Duo.Play, modifier = Modifier.testTag("selftest_start"), onClick = onStart)
            }
            if (running) TextAction("Stop", onStop)
            if (canResume) TextAction("Start new", onStart)
            if (!running) TextAction("Quick run", onQuick)
            if (!running && snap != null && snap.results.any { it.status.isProblem }) TextAction("Retest problems", onRetest)
        }
        if (snap != null) {
            Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                IconAction(Duo.DownloadSimple, "Export", onExport)
                IconAction(Duo.Export, "Share all", onShare)
                IconAction(Duo.ClipboardText, "Share report", onShareReport)
                IconAction(Duo.Images, "Results, full size", onResults)
            }
        }
    }
}

@Composable
private fun TextAction(label: String, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = HaloType.Label, color = Color.White, maxLines = 1) }
}

@Composable
private fun IconAction(icon: Duo, label: String, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DuoIcon(icon, size = 22.dp)
        Text(label, style = HaloType.Label, color = Color.White, maxLines = 1)
    }
}

private fun statusText(r: CaseResult?, current: Boolean): String = when {
    current -> "Running"
    r == null -> "Left"
    else -> r.status.label
}

private fun statusTint(r: CaseResult?, current: Boolean): Color = when {
    current -> Color.White
    r == null -> CamColors.TextFaint
    r.status == CaseStatus.FAIL || r.status == CaseStatus.ERROR -> CamColors.Record
    r.status == CaseStatus.WARN -> Color(0xFFFFC857)
    else -> Color.White
}

@Composable
private fun CaseRow(
    hub: FullTestHub,
    case: TestCase,
    result: CaseResult?,
    current: Boolean,
    expanded: Boolean,
    runId: String?,
    canRerun: Boolean,
    onToggle: () -> Unit,
    onRerun: () -> Unit,
) {
    val status = statusText(result, current)
    Column(
        Modifier.fillMaxWidth()
            .clickable(onClickLabel = if (expanded) "Close" else "Open", onClick = onToggle)
            .semantics { contentDescription = "${case.id} ${case.title}, $status" }
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(10.dp).clip(CircleShape).then(
                    if (result == null && !current) Modifier.border(1.dp, CamColors.TextFaint, CircleShape) else Modifier.background(statusTint(result, current)),
                ),
            )
            Column(Modifier.weight(1f)) {
                Text(case.title, style = HaloType.Label, color = Color.White, maxLines = if (expanded) 4 else 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${case.id} · ${case.kind.label} · ${result?.let { FullTestReport.duration(it.durationMs) } ?: case.area.label}",
                    style = HaloType.Small,
                    color = CamColors.TextSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(status, style = HaloType.SmallStrong, color = statusTint(result, current), maxLines = 1)
        }
        if (expanded) Details(hub, case, result, runId, canRerun, onRerun)
    }
}

@Composable
private fun Details(hub: FullTestHub, case: TestCase, r: CaseResult?, runId: String?, canRerun: Boolean, onRerun: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 22.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (case.config.isNotEmpty()) Field("Config", case.config.entries.joinToString(" · ") { "${it.key}: ${it.value}" })
        Field("Steps", case.steps.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n"))
        Field("Expected", case.expected)
        Field("Severity if it fails", case.severity.label)
        if (r != null) {
            Field("Actual", r.actual)
            r.severity?.let { Field("Severity", it.label) }
            if (r.problems.isNotEmpty()) Field("Problems", r.problems.joinToString("\n") { "• $it" })
            if (r.remarks.isNotEmpty()) Field("Remarks", r.remarks.joinToString("\n") { "• $it" })
            if (r.timingsMs.isNotEmpty()) Field("Timings", r.timingsMs.entries.joinToString(" · ") { "${FullTestReport.label(it.key)} ${it.value} ms" })
            if (r.metrics.isNotEmpty()) Field("Measured", r.metrics.entries.joinToString(" · ") { "${FullTestReport.label(it.key)} ${FullTestReport.num(it.value)}" })
            if (runId != null && r.images.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    r.images.forEach { path -> Thumb(File(hub.store.dir(runId), path)) }
                }
            }
        }
        if (canRerun) TextAction("Run this case again", onRerun)
    }
}

@Composable
private fun Field(label: String, value: String) {
    Column {
        Text(label, style = HaloType.Micro, color = CamColors.TextFaint)
        Text(value, style = HaloType.Body, color = Color.White)
    }
}

@Composable
private fun Thumb(file: File) {
    val bitmap by produceState<android.graphics.Bitmap?>(null, file) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, o)
                var s = 1
                while (o.outHeight / (s * 2) >= THUMB_PX) s *= 2
                BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = s })
            }.getOrNull()
        }
    }
    val b = bitmap
    if (b == null) {
        Box(Modifier.size(120.dp, 90.dp).clip(RoundedCornerShape(8.dp)).background(CamColors.Card))
    } else {
        Image(
            b.asImageBitmap(),
            contentDescription = file.nameWithoutExtension.replace('_', ' '),
            contentScale = ContentScale.Fit,
            modifier = Modifier.height(120.dp).width((120f * b.width / b.height.coerceAtLeast(1)).dp.coerceAtMost(480.dp)).clip(RoundedCornerShape(8.dp)),
        )
    }
}

/** The run's progress over the other screens while it runs: shows where it is, and opens the self-test. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun FullTestPill(hub: FullTestHub, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val snap by hub.runner.snapshot.collectAsState()
    val s = snap ?: return
    if (s.phase != RunPhase.RUNNING) return
    val counts = remember(s) { FullTestReport.counts(hub.plan, s) }
    Row(
        modifier.statusBarsPadding().padding(top = 56.dp).clip(CircleShape).background(CamColors.Scrim)
            .clickable(onClickLabel = "Open the self-test", onClick = onOpen)
            .padding(start = 16.dp, end = 4.dp).heightIn(min = 48.dp)
            .semantics { testTagsAsResourceId = true }
            .testTag("selftest_pill"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Self-test ${counts.done} of ${counts.total}${s.current?.let { " · $it" } ?: ""}", style = HaloType.SmallStrong, color = Color.White, maxLines = 1)
        PlainIconButton(Duo.Pause, "Pause the self-test", iconSize = 22.dp) { hub.runner.pause() }
    }
}

private const val THUMB_PX = 360
