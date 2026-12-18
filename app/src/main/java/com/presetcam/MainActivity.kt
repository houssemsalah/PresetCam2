package com.presetcam

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.presetcam.ui.CameraScreen
import com.presetcam.ui.CameraViewModel
import com.presetcam.ui.PermissionScreen
import com.presetcam.ui.editor.EditorScreen
import com.presetcam.ui.editor.EditorViewModel
import com.presetcam.ui.lab.CameraLabScreen
import com.presetcam.ui.lab.CameraLabViewModel
import com.presetcam.ui.settings.SettingsScreen
import com.presetcam.ui.theme.PresetCamTheme

private enum class Screen { CAMERA, SETTINGS, LAB, EDITOR }

class MainActivity : ComponentActivity() {

    private val viewModel: CameraViewModel by viewModels {
        CameraViewModel.factory((application as PresetCamApp).container)
    }

    private val labViewModel: CameraLabViewModel by viewModels { CameraLabViewModel.factory(applicationContext) }

    private val editorViewModel: EditorViewModel by viewModels {
        EditorViewModel.factory(applicationContext, (application as PresetCamApp).container.diagnostics)
    }

    /** The screen on show, and where the editor's back button returns to. */
    private var screen by mutableStateOf(Screen.CAMERA)
    private var editorReturn = Screen.CAMERA

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        savedInstanceState?.let { saved ->
            screen = saved.getString(KEY_SCREEN)?.let { name -> Screen.entries.firstOrNull { it.name == name } } ?: Screen.CAMERA
            editorReturn = saved.getString(KEY_EDITOR_RETURN)?.let { name -> Screen.entries.firstOrNull { it.name == name } } ?: Screen.CAMERA
        }
        if (savedInstanceState == null) handleIncomingIntent(intent)
        publishEditShortcut()
        setContent {
            PresetCamTheme {
                // A photo shared or sent to "Edit with" opens the editor without the camera, so it
                // needs no camera permission.
                if (screen == Screen.EDITOR) {
                    EditorScreen(viewModel = editorViewModel, onBack = { screen = editorReturn })
                } else {
                    PermissionGate { audioGranted ->
                        when (screen) {
                            Screen.CAMERA -> CameraScreen(
                                viewModel = viewModel,
                                audioGranted = audioGranted,
                                onOpenSettings = { screen = Screen.SETTINGS },
                                onOpenEditor = { uri -> openEditor(uri, from = Screen.CAMERA) },
                            )
                            Screen.SETTINGS -> SettingsScreen(
                                viewModel = viewModel,
                                onBack = { screen = Screen.CAMERA },
                                onOpenLab = { screen = Screen.LAB },
                                onOpenEditor = { openEditor(null, from = Screen.SETTINGS) },
                            )
                            Screen.LAB -> {
                                BackHandler { screen = Screen.SETTINGS }
                                CameraLabScreen(viewModel = labViewModel, onBack = { screen = Screen.SETTINGS })
                            }
                            Screen.EDITOR -> Unit
                        }
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_SCREEN, screen.name)
        outState.putString(KEY_EDITOR_RETURN, editorReturn.name)
    }

    private fun openEditor(uri: Uri?, from: Screen) {
        if (uri != null) editorViewModel.open(uri)
        editorReturn = from
        screen = Screen.EDITOR
    }

    /** A long press on the app icon offers "Edit a photo". */
    private fun publishEditShortcut() {
        runCatching {
            val shortcut = ShortcutInfoCompat.Builder(this, "edit_photo")
                .setShortLabel("Edit a photo")
                .setLongLabel("Edit a photo")
                .setIcon(IconCompat.createWithResource(this, R.mipmap.ic_launcher))
                .setIntent(Intent(this, MainActivity::class.java).setAction(ACTION_EDIT_PHOTO))
                .build()
            ShortcutManagerCompat.pushDynamicShortcut(this, shortcut)
        }
    }

    /** Volume keys act as shutter or zoom while the viewfinder is on screen (Settings > Volume keys). */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val volume = keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        if (volume && viewModel.cameraOnScreen) {
            if (event.repeatCount > 0) return viewModel.volumeKeysCaptured()
            if (viewModel.onVolumeKey(up = keyCode == KeyEvent.KEYCODE_VOLUME_UP)) return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    /**
     * A photo opened, shared or sent to "Edit" with PresetCam goes to the editor; a .json file
     * imports its presets; the launcher's "Edit a photo" shortcut opens the editor's picker.
     */
    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == ACTION_EDIT_PHOTO) {
            openEditor(null, from = Screen.CAMERA)
            return
        }
        val uri: Uri? = when (intent.action) {
            Intent.ACTION_VIEW, Intent.ACTION_EDIT -> intent.data
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            else -> null
        } ?: return
        val type = intent.type ?: contentResolver.getType(uri)
        if (type?.startsWith("image/") == true) {
            openEditor(uri, from = Screen.CAMERA)
        } else {
            viewModel.importConfig(uri, applySettings = false)
        }
    }

    private companion object {
        const val ACTION_EDIT_PHOTO = "com.presetcam.action.EDIT_PHOTO"
        const val KEY_SCREEN = "screen"
        const val KEY_EDITOR_RETURN = "editor_return"
    }
}

/**
 * CAMERA is required. RECORD_AUDIO is optional: without it video records silently and the UI
 * says so, rather than failing.
 */
@Composable
private fun PermissionGate(content: @Composable (audioGranted: Boolean) -> Unit) {
    val context = LocalContext.current
    fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    var cameraGranted by remember { mutableStateOf(granted(Manifest.permission.CAMERA)) }
    var audioGranted by remember { mutableStateOf(granted(Manifest.permission.RECORD_AUDIO)) }
    var asked by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        cameraGranted = result[Manifest.permission.CAMERA] ?: granted(Manifest.permission.CAMERA)
        audioGranted = result[Manifest.permission.RECORD_AUDIO] ?: granted(Manifest.permission.RECORD_AUDIO)
        asked = true
    }

    LaunchedEffect(Unit) {
        if (!cameraGranted || !audioGranted) {
            launcher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        }
    }

    if (cameraGranted) {
        content(audioGranted)
    } else {
        PermissionScreen(
            askedBefore = asked,
            onRequest = { launcher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) },
        )
    }
}
