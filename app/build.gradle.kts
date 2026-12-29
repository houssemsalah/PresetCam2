import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/**
 * Release signing is read from environment variables (set from GitHub secrets in CI) or from
 * a local, git-ignored keystore.properties. When neither is present the release build is left
 * unsigned rather than silently signed with the debug key.
 */
val keystoreProps: Properties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun signingValue(envName: String, propName: String): String? =
    System.getenv(envName)?.takeIf { it.isNotBlank() } ?: keystoreProps.getProperty(propName)

val releaseStoreFile: String? = signingValue("PRESETCAM_KEYSTORE_PATH", "storeFile")
val releaseStorePassword: String? = signingValue("PRESETCAM_KEYSTORE_PASSWORD", "storePassword")
val releaseKeyAlias: String? = signingValue("PRESETCAM_KEY_ALIAS", "keyAlias")
val releaseKeyPassword: String? = signingValue("PRESETCAM_KEY_PASSWORD", "keyPassword")
val hasReleaseSigning: Boolean = listOf(releaseStoreFile, releaseStorePassword, releaseKeyAlias, releaseKeyPassword)
    .all { !it.isNullOrBlank() }

val sideBySide: Boolean = providers.gradleProperty("presetcam.sideBySide").map { it.toBoolean() }.getOrElse(false)

android {
    namespace = "com.presetcam"
    compileSdk = 36
    // CI's perf job tests the "fast" APK, the build the phone runs (-PtestBuildType=fast): a
    // debuggable build runs the image code several times slower and would time the wrong thing.
    testBuildType = providers.gradleProperty("testBuildType").getOrElse("debug")

    defaultConfig {
        applicationId = "com.presetcam"
        minSdk = 29
        targetSdk = 36
        versionCode = 69
        versionName = "1.23.27"
        // The crash recorder's check (.github/workflows/recorder.yml) builds the same debug app under
        // two versions and installs one over the other, to see each crash filed under the version
        // that had it. Never set for a build that goes to a phone.
        when (providers.gradleProperty("recorderCheck").orNull) {
            null -> Unit
            "a" -> { versionCode = 9001; versionName = "0.0.1-recorder-check-a" }
            "b" -> { versionCode = 9002; versionName = "0.0.2-recorder-check-b" }
            else -> error("recorderCheck must be a or b")
        }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["appLabel"] = "@string/app_name"
        // The app is used on an S25 Ultra (arm64). The x86, x86_64 and armeabi-v7a copies of
        // LiteRT and ML Kit only grow the APK. The emulator UI tests pass -PallAbis=true.
        if (!providers.gradleProperty("allAbis").map { it.toBoolean() }.getOrElse(false)) {
            ndk { abiFilters += "arm64-v8a" }
        }
        // Which source a build came from, written into every extract (spec B-02).
        buildConfigField("String", "GIT_COMMIT", "\"${System.getenv("GITHUB_SHA") ?: "local"}\"")
    }

    signingConfigs {
        // One fixed debug key, kept in the repo on purpose: every debug APK (local or CI) then
        // installs over the previous one. It signs only com.presetcam.debug, never a release.
        getByName("debug") {
            storeFile = file("presetcam-debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(requireNotNull(releaseStoreFile))
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            // presetcam.sideBySide (gradle.properties) gives a test build of a redesign its own
            // package and name, so it installs next to the usual debug app instead of over it.
            applicationIdSuffix = if (sideBySide) ".v2plus" else ".debug"
            manifestPlaceholders["appLabel"] = if (sideBySide) "Lumora V2+" else "@string/app_name"
            signingConfig = signingConfigs.getByName("debug")
        }
        // The APK to use on the phone: the debug app (same package, same key, so it installs over
        // it and keeps its settings and presets) with debugging off. Android compiles a debuggable
        // app with fewer optimisations: on the S25 Ultra a Smart photo's super-resolution took
        // 20 to 25 s in the debug build, where the same code runs in about 2 s on a desktop JVM.
        create("fast") {
            initWith(getByName("debug"))
            isDebuggable = false
            isJniDebuggable = false
            matchingFallbacks += listOf("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        jniLibs {
            // The NPU's DSP side (skel) is loaded by the Hexagon processor from a real folder, so
            // native libraries are extracted on install instead of read from inside the APK.
            useLegacyPackaging = true
            // Keep the Hexagon builds for Snapdragon 8 Gen 3 (V75), 8 Elite (V79, Galaxy S25)
            // and 8 Elite Gen 5 (V81); older chips use the GPU. The QNN GPU and DSP backends
            // are not used: LiteRT's own GPU delegate covers the GPU.
            listOf("V66", "V68", "V69", "V73", "V85").forEach { v ->
                excludes += "**/libQnnHtp${v}Skel.so"
                excludes += "**/libQnnHtp${v}Stub.so"
                excludes += "**/libQnnDsp${v}Skel.so"
                excludes += "**/libQnnDsp${v}Stub.so"
            }
            excludes += "**/libQnnDsp.so"
            excludes += "**/libQnnGpu.so"
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    lint {
        warningsAsErrors = false
        abortOnError = true
        checkReleaseBuilds = true
        // app/lint.xml raises the leak, thread and unsafe-call checks to errors. Findings that were in
        // the code before that are listed in lint-baseline.xml, which may only shrink (CI checks it
        // with tools/static/check_baselines.py); a missing baseline fails lint instead of hiding them.
        lintConfig = file("lint.xml")
        baseline = file("lint-baseline.xml")
        textReport = true
        xmlReport = true
        sarifReport = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = false
        unitTests.all { test ->
            // The portrait and retouch tests hold several full-size float images at once.
            test.maxHeapSize = "2g"
            // ConfigSchemaTest rewrites docs/presetcam-config.schema.json when asked to.
            test.systemProperty("presetcam.writeSchema", providers.gradleProperty("writeSchema").getOrElse("false"))
            test.inputs.file(rootProject.file("docs/presetcam-config.schema.json"))
            // The speed benchmarks (docs/design/ci-benchmarks.md) run only in CI's perf job, on their
            // own, never from the build cache, and write their results under build/perf.
            val benchmarks = providers.gradleProperty("benchmarks").map { it.toBoolean() }.getOrElse(false)
            if (benchmarks) {
                test.filter.includeTestsMatching("com.presetcam.perf.*")
                test.systemProperty("presetcam.perfOut", project.layout.buildDirectory.dir("perf").get().asFile.absolutePath)
                test.outputs.upToDateWhen { false }
                test.outputs.cacheIf { false }
                test.maxParallelForks = 1
                // A fixed heap with a young generation larger than any timed run allocates: Bench.settle()
                // empties it before each run, so no collection lands inside the timing. Gradle's default
                // 512 MB test heap collected a different number of times in each retouch run.
                test.minHeapSize = "3g"
                test.maxHeapSize = "3g"
                test.jvmArgs("-Xmn2g", "-XX:+UseParallelGC", "-XX:-UseAdaptiveSizePolicy", "-XX:+AlwaysPreTouch")
            } else {
                test.filter.excludeTestsMatching("com.presetcam.perf.*")
            }
        }
    }

    sourceSets {
        // Real Camera Lab exports double as regression fixtures for the feature matrix.
        getByName("test") {
            resources.srcDir(rootProject.file("device-profiles"))
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        allWarningsAsErrors.set(false)
        freeCompilerArgs.add("-Xjsr305=strict")
    }
}

// detekt's full analysis (docs/design/static-analysis.md) runs from its CLI, so it is given the classes
// the compiler sees: android.jar, the debug compile classpath as plain jars, the R classes and
// BuildConfig. Without them its type-based rules (cancellation, resources, ignored results) would
// resolve nothing and pass everything.
val writeDetektClasspath by tasks.registering {
    description = "Writes the debug compile classpath for detekt's full analysis to build/detekt/classpath.txt."
    val jars = configurations.named("debugCompileClasspath").map { cfg ->
        cfg.incoming.artifactView {
            attributes { attribute(Attribute.of("artifactType", String::class.java), "android-classes-jar") }
        }.files
    }
    val boot = androidComponents.sdkComponents.bootClasspath
    val javaClasses = tasks.named<JavaCompile>("compileDebugJavaWithJavac").flatMap { it.destinationDirectory }
    val rJar = layout.buildDirectory.file(
        "intermediates/compile_and_runtime_not_namespaced_r_class_jar/debug/processDebugResources/R.jar",
    )
    val out = layout.buildDirectory.file("detekt/classpath.txt")
    dependsOn("compileDebugJavaWithJavac", "processDebugResources")
    inputs.files(jars)
    outputs.file(out)
    doLast {
        val r = rJar.get().asFile
        check(r.isFile) { "R classes not found at $r; the AGP layout changed, update writeDetektClasspath" }
        val entries = boot.get().map { it.asFile } + jars.get().files + javaClasses.get().asFile + r
        out.get().asFile.apply { parentFile.mkdirs() }.writeText(entries.joinToString(File.pathSeparator))
        logger.lifecycle("detekt classpath: ${entries.size} entries")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.video)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.camera.extensions)
    implementation(libs.androidx.concurrent.futures.ktx)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.exifinterface)
    // Bundled on-device face contours for Retouch Studio (no network, no Play Services download).
    implementation(libs.mlkit.face.detection)
    implementation(libs.mlkit.image.labeling)
    implementation(libs.mlkit.objects)
    implementation(libs.mlkit.pose.detection)
    implementation(libs.mlkit.document.scanner)
    implementation(libs.media3.transformer)
    implementation(libs.media3.effect)
    implementation(libs.media3.common)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)
    // On-device AI editing. Runtime only: models are downloaded on demand, none are bundled.
    implementation(libs.tflite)
    implementation(libs.tflite.gpu)
    implementation(libs.tflite.gpu.api)
    // The phone's NPU (Snapdragon Hexagon) for the AI models, through Qualcomm's QNN delegate.
    implementation(libs.qnn.delegate)
    implementation(libs.qnn.runtime)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.zxing.core)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    // Screen tour and processing gallery on an emulator (.github/workflows/ui-tests.yml).
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.uiautomator)
    androidTestImplementation(libs.androidx.test.espresso.core)
    // Compose layout checks (viewfinder overlays in right-to-left languages).
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    // Leak checks (docs/design/static-analysis.md): LeakCanary watches the debug build only, so the
    // fast and release builds the phone runs carry none of it; the screen tests fail on a leak.
    debugImplementation(libs.leakcanary.android)
    androidTestImplementation(libs.leakcanary.android.instrumentation)
}
