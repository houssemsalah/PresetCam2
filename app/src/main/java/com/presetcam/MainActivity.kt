package com.presetcam

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.pm.PackageManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.lifecycleScope
import com.presetcam.camera.LensFacing
import com.presetcam.domain.ShootingMode
import com.presetcam.domain.StopTimings
import com.presetcam.domain.permission.MicRequest
import com.presetcam.ui.CameraScreen
import com.presetcam.ui.CameraViewModel
import com.presetcam.ui.PermissionScreen
import com.presetcam.ui.editor.EditorScreen
import com.presetcam.ui.editor.EditorViewModel
import com.presetcam.ui.lab.CameraLabScreen
import com.presetcam.ui.lab.CameraLabViewModel
import com.presetcam.ui.settings.SettingsScreen
import com.presetcam.ui.gallery.GalleryScreen
import com.presetcam.ui.gallery.GalleryViewModel
import com.presetcam.ui.importing.ImportScreen
import com.presetcam.ui.onboarding.FirstRun
import com.presetcam.ui.onboarding.FirstRunStore
import com.presetcam.ui.onboarding.FirstRunTour
import com.presetcam.domain.CameraPreset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color
import com.presetcam.ui.editor.crop.CropScreen
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.presetcam.ui.theme.PresetCamTheme
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import kotlinx.coroutines.flow.combine
import com.presetcam.domain.selftest.FullTestPlan
import com.presetcam.ui.selftest.FullTestPill
import com.presetcam.ui.selftest.FullTestScreen
import com.presetcam.ui.selftest.ScreenReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Screen { CAMERA, SETTINGS, LAB, EDITOR, GALLERY, IMPORT, SELFTEST }

class MainActivity : ComponentActivity() {
    /**
     * Android's "Bold font" setting makes every weight one step heavier, which turned the design's
     * regular and semibold text bold and wide on Samsung phones (cut labels, crowded rows). The
     * app keeps the weights of its design; text size still follows the phone's font size.
     */
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(newBase)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            applyOverrideConfiguration(android.content.res.Configuration().apply { fontWeightAdjustment = 0 })
        }
    }


    private val viewModel: CameraViewModel by viewModels {
        CameraViewModel.factory((application as PresetCamApp).container)
    }

    private val labViewModel: CameraLabViewModel by viewModels { CameraLabViewModel.factory(applicationContext) }

    private val editorViewModel: EditorViewModel by viewModels {
        EditorViewModel.factory(applicationContext, (application as PresetCamApp).container.diagnostics)
    }

    private val galleryViewModel: GalleryViewModel by viewModels {
        GalleryViewModel.factory(applicationContext, (application as PresetCamApp).container.diagnostics)
    }

    /** The screen on show, and where the editor's and import screen's back buttons return to. */
    private var screen by mutableStateOf(Screen.CAMERA)
    private var editorReturn = Screen.CAMERA
    private var importReturn = Screen.CAMERA

    /** The photo the gallery viewer opens on (null: the grid). */
    private var galleryStart: Uri? = null

    /** Preset files shared or opened with PresetCam, handed to the import screen once. */
    private var importUris by mutableStateOf<List<Uri>>(emptyList())

    /** A Selfie or Video shortcut waiting for the camera to be ready. */
    private var pendingShortcut: Job? = null

    private val firstRunStore by lazy { FirstRunStore(applicationContext) }

    /** The full self-test: lives in the app, so a run carries on (and resumes) across screens. */
    private val fullTest by lazy { (application as PresetCamApp).container.fullTest }

    /** The tour version already seen; null until read, so the tour never flashes up on a returning user. */
    private var firstRunSeen by mutableStateOf<Int?>(null)

    /**
     * Debug builds skip the tour when `adb shell settings put global presetcam_skip_first_run 1` is
     * set, so UI tests on a fresh install start on the camera. Release builds always show it.
     */
    private fun skipFirstRunForTests(): Boolean = BuildConfig.DEBUG &&
        android.provider.Settings.Global.getString(contentResolver, "presetcam_skip_first_run") == "1"

    /**
     * Times each stop of this screen from inside the app (L10): pre-stopped runs before the window
     * is told to stop and waits for its last frame, post-stopped after onStop. The camera stop test
     * reads [StopTimings]; the diagnostics log keeps each one for the self-test zip.
     */
    private val stopWatch = object : Application.ActivityLifecycleCallbacks {
        private var stopping = 0L

        override fun onActivityPreStopped(activity: Activity) {
            stopping = SystemClock.elapsedRealtime()
        }

        override fun onActivityPostStopped(activity: Activity) {
            if (stopping == 0L) return
            val ms = SystemClock.elapsedRealtime() - stopping
            stopping = 0L
            StopTimings.record(ms)
            (application as PresetCamApp).container.diagnostics.event(STOP_TAG, "Window stop $ms ms")
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        registerActivityLifecycleCallbacks(stopWatch)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        savedInstanceState?.let { saved ->
            screen = saved.getString(KEY_SCREEN)?.let { name -> Screen.entries.firstOrNull { it.name == name } } ?: Screen.CAMERA
            editorReturn = saved.getString(KEY_EDITOR_RETURN)?.let { name -> Screen.entries.firstOrNull { it.name == name } } ?: Screen.CAMERA
            importReturn = saved.getString(KEY_IMPORT_RETURN)?.let { name -> Screen.entries.firstOrNull { it.name == name } } ?: Screen.CAMERA
            galleryStart = saved.getString(KEY_GALLERY_START)?.let(Uri::parse)
        }
        if (savedInstanceState == null) handleIncomingIntent(intent)
        wireFullTest()
        // A call to the system's shortcut service: off the main thread, so it doesn't hold up the first frame.
        lifecycleScope.launch(Dispatchers.Default) { publishShortcuts() }
        lifecycleScope.launch {
            firstRunSeen = if (skipFirstRunForTests()) FirstRun.CURRENT_VERSION else firstRunStore.seenVersionNow()
        }
        val recorder = (application as PresetCamApp).container.crashRecorder
        setContent {
            val crashLoop by recorder.crashLoop.collectAsState()
            // The camera stays portrait (its icons turn instead, and captures follow the phone);
            // the gallery follows the phone so a landscape photo fills the screen sideways.
            LaunchedEffect(screen) {
                recorder.screen(screen.name.lowercase())
                requestedOrientation = if (screen == Screen.GALLERY) {
                    android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                } else {
                    android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
            }
            PresetCamTheme {
              Box(Modifier.fillMaxSize()) {
                // A photo shared or sent to "Edit with" opens the editor without the camera, so it
                // needs no camera permission. The gallery shows only PresetCam's own photos and the
                // system picker, and importing reads only the files picked, so neither needs any.
                if (crashLoop) {
                    com.presetcam.ui.diagnostics.CrashLoopScreen(recorder) {}
                } else if (screen == Screen.EDITOR) {
                    // Crop opens over the editor (whose own state stays as it was) on the whole,
                    // uncropped picture; Apply adds one history step.
                    var cropOpen by rememberSaveable { mutableStateOf(false) }
                    Box(Modifier.fillMaxSize()) {
                        EditorScreen(
                            viewModel = editorViewModel,
                            onBack = { screen = editorReturn },
                            onOpenCrop = { if (editorViewModel.cropSource != null) cropOpen = true },
                            hooks = editorViewModel,
                        )
                        val source = editorViewModel.cropSource
                        if (cropOpen && source != null) {
                            CropScreen(
                                bitmap = source,
                                geometry = editorViewModel.state.collectAsState().value.document.current.geometry,
                                onApply = { g -> editorViewModel.setGeometry(g); cropOpen = false },
                                onCancel = { cropOpen = false },
                                modifier = Modifier.fillMaxSize().background(Color.Black),
                            )
                        }
                    }
                } else if (screen == Screen.GALLERY) {
                    GalleryScreen(
                        viewModel = galleryViewModel,
                        onOpenEditor = { uri -> galleryStart = uri; openEditor(uri, from = Screen.GALLERY) },
                        onClose = { screen = Screen.CAMERA },
                        startUri = galleryStart,
                        presets = viewModel.presets.collectAsState().value,
                        onUsePreset = { id ->
                            viewModel.selectPreset(id)
                            screen = Screen.CAMERA
                        },
                    )
                } else if (screen == Screen.SELFTEST) {
                    FullTestScreen(hub = fullTest, onBack = { screen = Screen.SETTINGS })
                } else if (screen == Screen.IMPORT) {
                    BackHandler { screen = importReturn }
                    ImportScreen(
                        onDone = { importUris = emptyList(); screen = importReturn },
                        initialUris = importUris,
                    )
                } else {
                    PermissionGate { audioGranted, requestAudio ->
                        when (screen) {
                            Screen.CAMERA -> Box(Modifier.fillMaxSize()) {
                                CameraScreen(
                                    viewModel = viewModel,
                                    audioGranted = audioGranted,
                                    onRequestAudio = requestAudio,
                                    onOpenSettings = { screen = Screen.SETTINGS },
                                    onOpenGallery = { uri -> openGallery(uri) },
                                )
                                // First launch (camera already allowed, since this is inside the
                                // permission gate): a short tour over the camera, once per version.
                                val seen = firstRunSeen
                                if (seen != null && FirstRun.shouldShow(seen, cameraGranted = true)) {
                                    val presets by viewModel.presets.collectAsStateWithLifecycle()
                                    FirstRunTour(
                                        seenVersion = seen,
                                        presets = presets,
                                        onFavourites = { chosen -> applyTourFavourites(presets, chosen) },
                                        onFinish = {
                                            firstRunSeen = FirstRun.CURRENT_VERSION
                                            lifecycleScope.launch { firstRunStore.markSeen() }
                                        },
                                    )
                                }
                            }
                            Screen.SETTINGS -> SettingsScreen(
                                viewModel = viewModel,
                                onBack = { screen = Screen.CAMERA },
                                onOpenLab = { screen = Screen.LAB },
                                onOpenEditor = { openEditor(null, from = Screen.SETTINGS) },
                                onOpenImport = { openImport(from = Screen.SETTINGS) },
                                onOpenFullTest = { screen = Screen.SELFTEST },
                            )
                            Screen.LAB -> {
                                BackHandler { screen = Screen.SETTINGS }
                                CameraLabScreen(viewModel = labViewModel, onBack = { screen = Screen.SETTINGS })
                            }
                            Screen.EDITOR, Screen.GALLERY, Screen.IMPORT, Screen.SELFTEST -> Unit
                        }
                    }
                }
                // While a run drives the screens, stray taps and Back reach nothing under it, so
                // no mode or setting changes mid-run; the pill above keeps Pause in reach.
                val testSnap by fullTest.runner.snapshot.collectAsState()
                val testRunning = testSnap?.phase == com.presetcam.domain.selftest.RunPhase.RUNNING
                if (testRunning && screen != Screen.SELFTEST) {
                    Box(
                        Modifier.fillMaxSize()
                            .clearAndSetSemantics { }
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                                }
                            },
                    )
                    BackHandler { }
                }
                // While a run goes on over the other screens, its progress and Pause stay in reach.
                if (screen != Screen.SELFTEST) {
                    FullTestPill(fullTest, onOpen = { screen = Screen.SELFTEST }, modifier = Modifier.align(Alignment.TopCenter))
                }
              }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_SCREEN, screen.name)
        outState.putString(KEY_EDITOR_RETURN, editorReturn.name)
        outState.putString(KEY_IMPORT_RETURN, importReturn.name)
        galleryStart?.let { outState.putString(KEY_GALLERY_START, it.toString()) }
    }

    /**
     * The tour's favourites step offers the first [FirstRun.MAX_FAVOURITES] favourites ticked:
     * stars the presets ticked and unstars only those offered and then unticked, so favourites
     * beyond the ones shown are left alone.
     */
    private fun applyTourFavourites(presets: List<CameraPreset>, chosen: List<String>) {
        // Only the welcome's own tiles change: a favourite that is not one of them stays as it is.
        val offered = FirstRun.INTERESTS.map { it.presetId }.toSet()
        presets.forEach { p ->
            val want = p.id in chosen
            if (want && !p.favourite) viewModel.toggleFavourite(p.id)
            if (!want && p.favourite && p.id in offered) viewModel.toggleFavourite(p.id)
        }
    }

    /**
     * Connects the full self-test to this screen: the camera cases drive the real camera through
     * the view model, the screen cases open each screen and read what is on it, and while a run
     * goes on the app follows the screen its next case needs.
     */
    private fun wireFullTest() {
        val hub = fullTest
        hub.camera = viewModel.fullTestHost { uris, name -> hub.copyPhoto(uris, name) }
        hub.screens = ScreenReader(this) { s -> showForTest(s) }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Back on screen: a run paused because the app went away (or closed) carries on,
                // starting again at the case that was cut off.
                hub.runner.resumeAfterAway()
                // Keeps the screen the running case needs: when something else opens (a stray tap,
                // a notification), the app goes back to it. Opening the self-test list pauses the run.
                var last = screen
                combine(hub.runner.screen, snapshotFlow { screen }, hub.runner.snapshot) { need, now, snap -> Triple(need, now, snap?.phase) }
                    .collect { (need, now, phase) ->
                        val moved = now != last
                        last = now
                        if (phase != com.presetcam.domain.selftest.RunPhase.RUNNING || !hub.runner.running) return@collect
                        if (shows(now, need)) return@collect
                        if (moved && now == Screen.SELFTEST) hub.runner.pause() else showForTest(need)
                    }
            }
        }
    }

    /** True when [now] is the screen a case that needs [need] runs on. */
    private fun shows(now: Screen, need: FullTestPlan.Screen): Boolean = when (need) {
        FullTestPlan.Screen.CAMERA -> now == Screen.CAMERA
        FullTestPlan.Screen.SETTINGS -> now == Screen.SETTINGS
        FullTestPlan.Screen.SELFTEST -> now == Screen.SELFTEST
        FullTestPlan.Screen.GALLERY -> now == Screen.GALLERY
        FullTestPlan.Screen.EDITOR -> now == Screen.EDITOR
    }

    override fun onStop() {
        // Leaving the app (home, another app, the phone locked) closes the camera: pause so no case
        // fails for that, and carry on when the app is back (see wireFullTest).
        if (fullTest.runner.running) fullTest.runner.pauseForAway()
        super.onStop()
    }

    /** Opens the screen a self-test case needs. The editor opens on a sample photo, never one of the user's. */
    private suspend fun showForTest(s: FullTestPlan.Screen) {
        when (s) {
            FullTestPlan.Screen.CAMERA -> screen = Screen.CAMERA
            FullTestPlan.Screen.SETTINGS -> screen = Screen.SETTINGS
            FullTestPlan.Screen.SELFTEST -> screen = Screen.SELFTEST
            FullTestPlan.Screen.GALLERY -> openGallery(null)
            FullTestPlan.Screen.EDITOR -> {
                val uri = withContext(Dispatchers.IO) { testSampleUri() }
                if (uri != null) openEditor(uri, from = Screen.SELFTEST) else openEditor(null, from = Screen.SELFTEST)
            }
        }
    }

    /** The editor's test photo: a sample from the app's own files, shared from the cache. */
    private fun testSampleUri(): Uri? = runCatching {
        val dir = java.io.File(cacheDir, "share").also { it.mkdirs() }
        val file = java.io.File(dir, "selftest-editor.png")
        if (!file.exists()) assets.open("selftest/astronaut.png").use { input -> file.outputStream().use { input.copyTo(it) } }
        androidx.core.content.FileProvider.getUriForFile(this, "$packageName.probe", file)
    }.getOrNull()

    override fun onDestroy() {
        val hub = fullTest
        if (hub.screens is ScreenReader && (hub.screens as ScreenReader).activity === this) hub.screens = null
        if (isFinishing) hub.camera = null
        super.onDestroy()
    }

    /** Opens the in-app gallery, in the viewer on [uri] or on the grid when null. */
    private fun openGallery(uri: Uri?) {
        galleryStart = uri
        screen = Screen.GALLERY
    }

    /** Opens the import screen, optionally with files already chosen (shared or opened with PresetCam). */
    private fun openImport(from: Screen, uris: List<Uri> = emptyList()) {
        importUris = uris
        importReturn = from
        screen = Screen.IMPORT
    }

    private fun openEditor(uri: Uri?, from: Screen) {
        if (uri != null) editorViewModel.open(uri)
        editorReturn = from
        screen = Screen.EDITOR
    }

    /**
     * A long press on the app icon offers Selfie, Video, Gallery and Edit a photo. The list is
     * replaced as a whole so old shortcuts never linger, and is cut to what the launcher allows
     * (usually 4 or 5).
     */
    private fun publishShortcuts() {
        runCatching {
            fun shortcut(id: String, label: String, longLabel: String, icon: Int, action: String, rank: Int) =
                ShortcutInfoCompat.Builder(this, id)
                    .setShortLabel(label)
                    .setLongLabel(longLabel)
                    .setIcon(IconCompat.createWithResource(this, icon))
                    .setIntent(Intent(this, MainActivity::class.java).setAction(action))
                    .setRank(rank)
                    .build()
            val all = listOf(
                shortcut("selfie", "Selfie", "Take a selfie", R.drawable.ic_launcher_shortcut_selfie, ACTION_SELFIE, 0),
                shortcut("video", "Video", "Record a video", R.drawable.ic_launcher_shortcut_video, ACTION_VIDEO, 1),
                shortcut("gallery", "Gallery", "Open a photo", R.drawable.ic_launcher_shortcut_gallery, ACTION_GALLERY, 2),
                shortcut("edit_photo", "Edit a photo", "Edit a photo", R.drawable.ic_launcher_shortcut_edit, ACTION_EDIT_PHOTO, 3),
            )
            val limit = ShortcutManagerCompat.getMaxShortcutCountPerActivity(this).coerceAtLeast(1)
            ShortcutManagerCompat.setDynamicShortcuts(this, all.take(limit))
        }
    }

    /**
     * Applies a Selfie or Video shortcut once the camera is up: switching lens or mode before the
     * device is known would be ignored (no front camera yet) or undone by the first bind. A newer
     * shortcut replaces one still waiting.
     */
    private fun applyCameraShortcut(action: String) {
        pendingShortcut?.cancel()
        pendingShortcut = lifecycleScope.launch {
            val state = viewModel.uiState.first { it.cameraReady }
            when (action) {
                ACTION_SELFIE -> if (state.facing == LensFacing.BACK && state.hasFrontCamera) viewModel.switchFacing()
                ACTION_VIDEO -> if (!state.mode.isVideo && ShootingMode.VIDEO in state.availableModes) {
                    viewModel.setShootingMode(ShootingMode.VIDEO)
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
        handleIncomingIntent(intent)
    }

    /**
     * A photo opened, shared or sent to "Edit" with PresetCam goes to the editor; a .json file
     * imports its presets. Launcher shortcuts: "Edit a photo" and "Gallery" open the editor's
     * picker; "Selfie" and "Video" open the camera on the front lens or in video mode.
     */
    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            ACTION_EDIT_PHOTO -> {
                openEditor(null, from = Screen.CAMERA)
                return
            }
            ACTION_GALLERY -> {
                openGallery(null)
                return
            }
            ACTION_SELFIE, ACTION_VIDEO -> {
                screen = Screen.CAMERA
                applyCameraShortcut(intent.action ?: return)
                return
            }
        }
        if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            // Several preset files at once: all go to the import screen, which reviews each.
            val uris = IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            if (uris.isNotEmpty()) openImport(from = Screen.CAMERA, uris = uris)
            return
        }
        val uri: Uri = when (intent.action) {
            Intent.ACTION_VIEW, Intent.ACTION_EDIT -> intent.data
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            else -> null
        } ?: return
        val type = intent.type ?: contentResolver.getType(uri)
        val name = displayName(uri)?.lowercase().orEmpty()
        when {
            type?.startsWith("image/") == true && !name.endsWith(".xmp") -> openEditor(uri, from = Screen.CAMERA)
            // A PresetCam config or preset file keeps its own importer (it can carry settings too).
            type == "application/json" || name.endsWith(".json") -> viewModel.importConfig(uri, applySettings = false)
            else -> openImport(from = Screen.CAMERA, uris = listOf(uri))
        }
    }

    /** The file name a content URI shows (for its extension), or null when the provider gives none. */
    private fun displayName(uri: Uri): String? = runCatching {
        contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment

    private companion object {
        const val STOP_TAG = "Lifecycle"
        const val ACTION_EDIT_PHOTO = "com.presetcam.action.EDIT_PHOTO"
        const val ACTION_SELFIE = "com.presetcam.action.SELFIE"
        const val ACTION_VIDEO = "com.presetcam.action.VIDEO"
        const val ACTION_GALLERY = "com.presetcam.action.GALLERY"
        const val KEY_SCREEN = "screen"
        const val KEY_EDITOR_RETURN = "editor_return"
        const val KEY_IMPORT_RETURN = "import_return"
        const val KEY_GALLERY_START = "gallery_start"
    }
}

/**
 * CAMERA is required. RECORD_AUDIO is optional: without it video records silently and the UI
 * says so, rather than failing. The microphone is asked for once (R-045), not again on every
 * launch after a no; the "Mic off" note asks again, or opens the app's settings once Android
 * stops showing the request. Both are read again whenever the app comes back to the front, so a
 * permission given in Settings counts at once.
 */
@Composable
private fun PermissionGate(content: @Composable (audioGranted: Boolean, requestAudio: () -> Unit) -> Unit) {
    val context = LocalContext.current
    fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    // Opened off the main thread: the first open reads the file and makes its folder, two disk
    // reads and two writes on the main thread at every launch (MainThreadStrictModeTest).
    val prefs by produceState<android.content.SharedPreferences?>(null, context) {
        value = withContext(Dispatchers.IO) {
            context.getSharedPreferences(PERMISSION_PREFS, android.content.Context.MODE_PRIVATE).also { it.getBoolean(KEY_MIC_ASKED, false) }
        }
    }
    var cameraGranted by remember { mutableStateOf(granted(Manifest.permission.CAMERA)) }
    var audioGranted by remember { mutableStateOf(granted(Manifest.permission.RECORD_AUDIO)) }
    var asked by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        cameraGranted = result[Manifest.permission.CAMERA] ?: granted(Manifest.permission.CAMERA)
        audioGranted = result[Manifest.permission.RECORD_AUDIO] ?: granted(Manifest.permission.RECORD_AUDIO)
        asked = true
    }
    fun request(camera: Boolean) {
        val micFirstTime = MicRequest.askAtLaunch(audioGranted, prefs?.getBoolean(KEY_MIC_ASKED, false) ?: false)
        val wanted = buildList {
            if (camera) add(Manifest.permission.CAMERA)
            if (micFirstTime) add(Manifest.permission.RECORD_AUDIO)
        }
        if (micFirstTime) prefs?.edit()?.putBoolean(KEY_MIC_ASKED, true)?.apply()
        if (wanted.isNotEmpty()) launcher.launch(wanted.toTypedArray())
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                cameraGranted = granted(Manifest.permission.CAMERA)
                audioGranted = granted(Manifest.permission.RECORD_AUDIO)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Waits for the preferences, which say whether the microphone was asked for before.
    LaunchedEffect(prefs != null) {
        if (prefs == null) return@LaunchedEffect
        if (!cameraGranted) request(camera = true) else if (!audioGranted) request(camera = false)
    }

    if (cameraGranted) {
        content(audioGranted) {
            val activity = context as? android.app.Activity
            val rationale = activity?.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) == true
            if (MicRequest.onTap(prefs?.getBoolean(KEY_MIC_ASKED, false) ?: false, rationale) == MicRequest.Action.ASK) {
                prefs?.edit()?.putBoolean(KEY_MIC_ASKED, true)?.apply()
                launcher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
            } else {
                // Android no longer shows the request after a second no: the app's settings page can.
                context.startActivity(
                    android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(android.net.Uri.fromParts("package", context.packageName, null)),
                )
            }
        }
    } else {
        PermissionScreen(
            askedBefore = asked,
            onRequest = { request(camera = true) },
        )
    }
}

private const val PERMISSION_PREFS = "permissions"
private const val KEY_MIC_ASKED = "mic_asked"
