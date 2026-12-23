package com.presetcam.ui.lab

import android.content.Context
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraManager
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.presetcam.camera.DeviceProbe
import com.presetcam.camera.LensConsistencyRunner
import com.presetcam.camera.NrBenchmarkRunner
import com.presetcam.camera.VendorLabRunner
import com.presetcam.domain.probe.LensConsistency
import com.presetcam.domain.probe.LensConsistencyReport
import com.presetcam.domain.probe.NrBenchmark
import com.presetcam.domain.probe.NrBenchmarkReport
import com.presetcam.domain.quality.ComparisonReport
import com.presetcam.domain.stack.MergeReport
import com.presetcam.processing.MergeLog
import com.presetcam.processing.PhotoComparer
import com.presetcam.domain.probe.DeviceProfile
import com.presetcam.domain.probe.FeatureMatrix
import com.presetcam.domain.probe.FeatureRow
import com.presetcam.domain.probe.VendorLabReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

sealed interface LabState {
    data object Idle : LabState
    data object Running : LabState
    data class Done(
        val profile: DeviceProfile,
        val rows: List<FeatureRow>,
        val jsonFile: File,
        val matrixFile: File,
    ) : LabState
    data class Failed(val message: String) : LabState
}

sealed interface VendorLabState {
    data object Idle : VendorLabState
    data class Running(val step: String) : VendorLabState
    data class Done(val report: VendorLabReport, val file: File) : VendorLabState
    data class Failed(val message: String) : VendorLabState
}

/** State of one Camera Lab bench: [Done] carries its result and the files Share sends. */
sealed interface BenchState<out T> {
    data object Idle : BenchState<Nothing>
    data class Running(val step: String) : BenchState<Nothing>
    data class Done<T>(val result: T, val files: List<File>) : BenchState<T>
    data class Failed(val message: String) : BenchState<Nothing>
}

class CameraLabViewModel(private val appContext: Context) : ViewModel() {

    private val probeDir: File get() = File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, PROBE_DIR)

    private val _nrBench = MutableStateFlow<BenchState<NrBenchmarkReport>>(BenchState.Idle)
    val nrBench: StateFlow<BenchState<NrBenchmarkReport>> = _nrBench.asStateFlow()

    private val _merges = MutableStateFlow<List<MergeReport>>(emptyList())
    val merges: StateFlow<List<MergeReport>> = _merges.asStateFlow()

    private val _comparison = MutableStateFlow<BenchState<ComparisonReport>>(BenchState.Idle)
    val comparison: StateFlow<BenchState<ComparisonReport>> = _comparison.asStateFlow()

    private val _lensBench = MutableStateFlow<BenchState<LensConsistencyReport>>(BenchState.Idle)
    val lensBench: StateFlow<BenchState<LensConsistencyReport>> = _lensBench.asStateFlow()

    private val mergeLog = MergeLog(appContext)

    /** Measures brightness and colour of every rear lens on the same scene; see [LensConsistency]. */
    fun runLensBench() {
        if (_lensBench.value is BenchState.Running) return
        _lensBench.value = BenchState.Running("Opening cameras")
        viewModelScope.launch {
            _lensBench.value = try {
                val manager = appContext.getSystemService(CameraManager::class.java)
                val report = withContext(Dispatchers.Default) {
                    LensConsistencyRunner(manager).run { step -> _lensBench.value = BenchState.Running(step) }
                }
                val files = withContext(Dispatchers.IO) {
                    probeDir.mkdirs()
                    listOf(
                        File(probeDir, "lens_consistency.json").apply { writeText(JSON.encodeToString(LensConsistencyReport.serializer(), report)) },
                        File(probeDir, "LENS_CONSISTENCY.md").apply { writeText(LensConsistency.toMarkdown(report)) },
                    )
                }
                BenchState.Done(report, files)
            } catch (e: IOException) {
                BenchState.Failed("Could not save the report: ${e.message.orEmpty()}")
            } catch (e: CameraAccessException) {
                BenchState.Failed("Camera refused: ${e.message.orEmpty()}")
            } catch (e: SecurityException) {
                BenchState.Failed("Camera permission is required: ${e.message.orEmpty()}")
            } catch (e: IllegalStateException) {
                BenchState.Failed(e.message.orEmpty())
            }
        }
    }

    /** Compares the noise reduction modes against the Adaptive choice on the main rear camera; see [NrBenchmark]. */
    fun runNrBenchmark() {
        if (_nrBench.value is BenchState.Running) return
        _nrBench.value = BenchState.Running("Opening camera")
        viewModelScope.launch {
            _nrBench.value = try {
                val manager = appContext.getSystemService(CameraManager::class.java)
                val report = withContext(Dispatchers.Default) {
                    NrBenchmarkRunner(manager).run(REAR_CAMERA_ID) { step -> _nrBench.value = BenchState.Running(step) }
                }
                val files = withContext(Dispatchers.IO) {
                    probeDir.mkdirs()
                    listOf(
                        File(probeDir, "nr_benchmark.json").apply { writeText(JSON.encodeToString(NrBenchmarkReport.serializer(), report)) },
                        File(probeDir, "NR_BENCHMARK.md").apply { writeText(NrBenchmark.toMarkdown(report)) },
                    )
                }
                BenchState.Done(report, files)
            } catch (e: IOException) {
                BenchState.Failed("Could not save the report: ${e.message.orEmpty()}")
            } catch (e: CameraAccessException) {
                BenchState.Failed("Camera refused: ${e.message.orEmpty()}")
            } catch (e: SecurityException) {
                BenchState.Failed("Camera permission is required: ${e.message.orEmpty()}")
            } catch (e: IllegalStateException) {
                BenchState.Failed(e.message.orEmpty())
            }
        }
    }

    private val _burstBench = MutableStateFlow<BenchState<com.presetcam.domain.probe.BurstFormatReport>>(BenchState.Idle)
    val burstBench: StateFlow<BenchState<com.presetcam.domain.probe.BurstFormatReport>> = _burstBench.asStateFlow()

    /** Spec B-06: can the main camera deliver full-size P010, YUV and RAW bursts, and how fast? */
    fun runBurstBench() {
        if (_burstBench.value is BenchState.Running) return
        _burstBench.value = BenchState.Running("Opening camera")
        viewModelScope.launch {
            _burstBench.value = try {
                val manager = appContext.getSystemService(CameraManager::class.java)
                val report = withContext(Dispatchers.Default) {
                    com.presetcam.camera.BurstFormatRunner(manager).run(REAR_CAMERA_ID) { step -> _burstBench.value = BenchState.Running(step) }
                }
                val files = withContext(Dispatchers.IO) {
                    probeDir.mkdirs()
                    listOf(
                        File(probeDir, "burst_formats.json").apply {
                            writeText(JSON.encodeToString(com.presetcam.domain.probe.BurstFormatReport.serializer(), report))
                        },
                        File(probeDir, "BURST_FORMATS.md").apply { writeText(com.presetcam.domain.probe.BurstFormats.toMarkdown(report)) },
                    )
                }
                BenchState.Done(report, files)
            } catch (e: IOException) {
                BenchState.Failed("Could not save the report: ${e.message.orEmpty()}")
            } catch (e: CameraAccessException) {
                BenchState.Failed("Camera refused: ${e.message.orEmpty()}")
            } catch (e: SecurityException) {
                BenchState.Failed("Camera permission is required: ${e.message.orEmpty()}")
            } catch (e: IllegalStateException) {
                BenchState.Failed(e.message.orEmpty())
            }
        }
    }

    private val _remerge = MutableStateFlow<BenchState<String>>(BenchState.Idle)
    val remerge: StateFlow<BenchState<String>> = _remerge.asStateFlow()

    /**
     * Spec B-36: merges the DNGs of a kept burst again (the first picked is the reference) and
     * saves the result as a new DNG in Pictures/PresetCam.
     */
    fun remergeBurst(uris: List<Uri>) {
        if (_remerge.value is BenchState.Running) return
        // One frame is nothing to merge: say so instead of returning silently (N15).
        if (uris.size < 2) {
            _remerge.value = BenchState.Failed("Pick at least two frames (${uris.size} picked): the first is the reference, the others merge into it")
            return
        }
        _remerge.value = BenchState.Running("Merging ${uris.size} frames")
        viewModelScope.launch {
            _remerge.value = try {
                val resolver = appContext.contentResolver
                val note = withContext(Dispatchers.Default) {
                    val reference = resolver.openInputStream(uris.first())?.use { it.readBytes() } ?: error("The first DNG could not be read")
                    val result = com.presetcam.domain.raw.RawMerge.merge(reference, uris.drop(1).map { uri -> { resolver.openInputStream(uri)?.use { it.readBytes() } } })
                        ?: error("These files are not plain Bayer DNGs of the same size")
                    val name = "PC_REMERGE_" + java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US).format(java.util.Date())
                    val values = android.content.ContentValues().apply {
                        put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, "$name.dng")
                        put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "image/x-adobe-dng")
                        put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/PresetCam")
                        put(android.provider.MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    val out = resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: throw IOException("The gallery refused the file")
                    try {
                        resolver.openOutputStream(out)?.use { it.write(result.bytes) } ?: throw IOException("Could not write the file")
                    } catch (e: IOException) {
                        resolver.delete(out, null, null)
                        throw e
                    }
                    resolver.update(out, android.content.ContentValues().apply { put(android.provider.MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                    "Merged ${result.frames} frames (mean agreement ${(result.meanWeight * 100).toInt()}%) into $name.dng"
                }
                BenchState.Done(note, emptyList())
            } catch (e: IOException) {
                BenchState.Failed("Could not merge: ${e.message.orEmpty()}")
            } catch (e: SecurityException) {
                BenchState.Failed("No access to those files: ${e.message.orEmpty()}")
            } catch (e: IllegalStateException) {
                BenchState.Failed(e.message.orEmpty())
            } catch (e: OutOfMemoryError) {
                BenchState.Failed("Not enough memory for this many frames")
            }
        }
    }

    /** Reloads the reports of the last Smart, Night and HDR merges. */
    fun loadMerges() {
        viewModelScope.launch {
            _merges.value = withContext(Dispatchers.IO) { mergeLog.recent() }
        }
    }

    fun mergeFiles(): List<File> = mergeLog.files()

    /** Compares a PresetCam photo ([ours]) with the same scene from another camera app ([theirs]). */
    fun compare(ours: Uri, theirs: Uri) {
        if (_comparison.value is BenchState.Running) return
        _comparison.value = BenchState.Running("Measuring both photos")
        viewModelScope.launch {
            _comparison.value = try {
                val out = PhotoComparer(appContext).compare(ours, theirs, File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, PhotoComparer.DIR))
                BenchState.Done(out.report, listOf(out.markdown, out.json, out.crops))
            } catch (e: IOException) {
                BenchState.Failed("Could not read or save the photos: ${e.message.orEmpty()}")
            } catch (e: SecurityException) {
                BenchState.Failed("The photo picker did not grant access: ${e.message.orEmpty()}")
            } catch (e: IllegalArgumentException) {
                BenchState.Failed(e.message.orEmpty())
            } catch (e: OutOfMemoryError) {
                BenchState.Failed("Not enough memory to compare these photos")
            }
        }
    }

    fun resetComparison() {
        _comparison.value = BenchState.Idle
    }

    private val _vendor = MutableStateFlow<VendorLabState>(VendorLabState.Idle)
    val vendor: StateFlow<VendorLabState> = _vendor.asStateFlow()

    /** Tests the vendor session keys on the main rear camera; see [VendorLab]. */
    fun runVendorLab() {
        if (_vendor.value is VendorLabState.Running) return
        _vendor.value = VendorLabState.Running("Opening camera")
        viewModelScope.launch {
            _vendor.value = try {
                val manager = appContext.getSystemService(CameraManager::class.java)
                val report = withContext(Dispatchers.Default) {
                    VendorLabRunner(manager).run(REAR_CAMERA_ID) { step -> _vendor.value = VendorLabState.Running(step) }
                }
                val file = withContext(Dispatchers.IO) {
                    val dir = File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, PROBE_DIR).apply { mkdirs() }
                    File(dir, "vendor_lab.json").apply { writeText(JSON.encodeToString(VendorLabReport.serializer(), report)) }
                }
                VendorLabState.Done(report, file)
            } catch (e: IOException) {
                VendorLabState.Failed("Could not save the report: ${e.message.orEmpty()}")
            } catch (e: CameraAccessException) {
                VendorLabState.Failed("Camera refused: ${e.message.orEmpty()}")
            } catch (e: SecurityException) {
                VendorLabState.Failed("Camera permission is required: ${e.message.orEmpty()}")
            } catch (e: IllegalStateException) {
                VendorLabState.Failed(e.message.orEmpty())
            }
        }
    }

    private val _state = MutableStateFlow<LabState>(LabState.Idle)
    val state: StateFlow<LabState> = _state.asStateFlow()

    fun runProbe() {
        if (_state.value == LabState.Running) return
        _state.value = LabState.Running
        viewModelScope.launch {
            _state.value = try {
                // CameraX/extension queries start on the main thread; file I/O moves to IO.
                val profile = DeviceProbe(appContext).run()
                val rows = FeatureMatrix.build(profile)
                val (json, matrix) = withContext(Dispatchers.IO) { write(profile, rows) }
                LabState.Done(profile, rows, json, matrix)
            } catch (e: IOException) {
                LabState.Failed("Could not save the probe files: ${e.message.orEmpty()}")
            } catch (e: SecurityException) {
                LabState.Failed("Camera permission is required: ${e.message.orEmpty()}")
            } catch (e: IllegalStateException) {
                LabState.Failed("Probe failed: ${e.message.orEmpty()}")
            }
        }
    }

    private fun write(profile: DeviceProfile, rows: List<FeatureRow>): Pair<File, File> {
        val dir = File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, PROBE_DIR).apply { mkdirs() }
        val json = File(dir, "device_profile.json")
        json.writeText(JSON.encodeToString(DeviceProfile.serializer(), profile))
        val matrix = File(dir, "FEATURE_MATRIX.md")
        matrix.writeText(FeatureMatrix.toMarkdown(profile, rows))
        return json to matrix
    }

    companion object {
        const val PROBE_DIR: String = "probe"
        private const val REAR_CAMERA_ID: String = "0"
        private val JSON: Json = Json {
            prettyPrint = true
            encodeDefaults = true
        }

        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer { CameraLabViewModel(context.applicationContext) }
        }
    }
}
