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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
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

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (savedInstanceState == null) handleConfigIntent(intent)
        setContent {
            PresetCamTheme {
                PermissionGate { audioGranted ->
                    var screen by rememberSaveable { mutableStateOf(Screen.CAMERA) }
                    when (screen) {
                        Screen.CAMERA -> CameraScreen(
                            viewModel = viewModel,
                            audioGranted = audioGranted,
                            onOpenSettings = { screen = Screen.SETTINGS },
                        )
                        Screen.SETTINGS -> SettingsScreen(
                            viewModel = viewModel,
                            onBack = { screen = Screen.CAMERA },
                            onOpenLab = { screen = Screen.LAB },
                            onOpenEditor = { screen = Screen.EDITOR },
                        )
                        Screen.LAB -> {
                            BackHandler { screen = Screen.SETTINGS }
                            CameraLabScreen(viewModel = labViewModel, onBack = { screen = Screen.SETTINGS })
                        }
                        Screen.EDITOR -> EditorScreen(viewModel = editorViewModel, onBack = { screen = Screen.SETTINGS })
                    }
                }
            }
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
        handleConfigIntent(intent)
    }

    /** "Open with PresetCam" / "Share to PresetCam" on a .json file imports its presets. */
    private fun handleConfigIntent(intent: Intent?) {
        val uri: Uri? = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            else -> null
        }
        if (uri != null) viewModel.importConfig(uri, applySettings = false)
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
