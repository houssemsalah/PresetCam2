# Strict code checks that block the build (ledger item 16)

## Problem

The standard (section 2.6) says lint warnings that point to leaks, wrong threads or unsafe patterns
fail the build. Today lint runs with `warningsAsErrors = false`, so every such warning passes, and
nothing checks Kotlin-specific risks: a `catch (e: Exception)` around a suspend call that swallows
coroutine cancellation (work that keeps running after its screen is gone), streams and cursors
never closed, ignored results, unsafe casts. Memory leaks of screens and bitmaps are only found when
the phone runs out of memory (1.23.24: native memory grew 420 MB over one self-test).

## Options

1. Turn on `warningsAsErrors` for all lint checks. Rejected: hundreds of style and translation
   warnings would block every build for reasons that are not bugs, and people learn to ignore a
   gate that cries wolf.
2. detekt 1.23 (stable). Its type resolution runs on the Kotlin 2.0 compiler and cannot read the
   Kotlin 2.2 libraries this app uses, so the rules that matter most (cancellation swallowing,
   unclosed resources, ignored returns, unsafe casts) never run. Rejected as the main tool.
3. **Three layers, each limited to findings that are bugs** (chosen):
   - **Android lint, escalated**: the checks for leaks, threads and unsafe calls are raised to
     `error` in `app/lint.xml`: StaticFieldLeak, HandlerLeak, Recycle, Wakelock, WakelockTimeout,
     WrongThread, WorkerThread / MainThread /
     UiThread annotations, MissingPermission, CommitPrefEdits, ApplySharedPref, DrawAllocation,
     UnsafeOptInUsageError, the Compose checks for coroutines and state created during composition
     (CoroutineCreationDuringComposition, FlowOperatorInvokedInComposition, UnrememberedMutableState,
     RememberReturnType, StateFlowValueCalledInComposition). The full list is in `lint.xml`.
   - **detekt 2.0.0-alpha.8 in full analysis mode** (Kotlin Analysis API, reads Kotlin 2.2), pinned
     and checksum-verified, with `config/detekt/detekt.yml`: only potential-bug, coroutine, exception,
     resource, standard-library-misuse and forbidden-call rules (`Thread.sleep`, `runBlocking`,
     `System.gc`, `println` in app code). Style, naming and complexity rules are off. It runs from
     the CLI with the app's compiled classpath, which Gradle writes to a file, so the analysis sees
     the same types the compiler does. The alpha is safe as a gate because it fails closed: a
     crash or config error fails the build (exit codes 1 and 3), only findings (2) are judged.
   - **LeakCanary 2.14 in the debug build**, with `leakcanary-android-instrumentation` in the
     emulator tests: `DetectLeaksAfterTestSuccess` on the screen tests, so a screen, view model,
     bitmap or camera object kept alive after its screen closes fails that test with the reference
     path printed. The fast and release builds do not contain it.
- **Existing findings** are recorded in `app/lint-baseline.xml` and
  `config/detekt/detekt-baseline.xml`: a new finding fails the build at once, the old ones are
  listed for the owners to fix. `tools/static/check_baselines.py` fails the build when either
  baseline holds an entry that is not in every earlier version of it (history from
  `tools/ci/file-versions.sh`, as for the budgets), so an entry fixed once can never come back and
  nothing new can be added; entries are matched without line numbers. A missing baseline fails
  too. Each baseline entry is triaged in this note's appendix: bug, intentional (suppressed in code
  with a reason) or false alarm.
- **As built.** All of it runs in the `lint` job, which `publish` needs: the baseline checker's tests,
  "Baselines present", "Baselines only shrink", `lintDebug` (findings printed in the log, SARIF and
  HTML in the artifact), then `:app:writeDetektClasspath` and `tools/static/run-detekt.sh`. The
  script downloads detekt and checks its pinned SHA-256. A wrong classpath does
  not crash detekt; it reports compiler errors and its type-based rules then pass everything, so
  compiler errors during the analysis fail the job too, with none allowed. The first full run had
  151, all from one cause: detekt cannot run the kotlinx.serialization compiler plugin, so the
  `serializer()` it adds to each @Serializable class did not exist, and every value read through it
  lost its type (78 calls, 2 of them bare `serializer()` inside the class, and the follow-on errors).
  `tools/static/serializer_shim.py` copies the sources
  to `app/build/detekt/shim` with `Type.serializer()` written as `serializer<Type>()` and a bare
  `serializer()` as `kotlinx.serialization.serializer()` (its type comes from where the value goes),
  the library.s
  own lookup of the same serializer with the same type, on the same line; detekt runs on the copy
  with its root as base path, so paths in reports and the baseline read as the real files. A call it
  rewrites wrongly or misses stays a compiler error and fails the job. `PropertyUsedBeforeDeclaration`
  is off: its 841 findings were all functions reading a constant declared lower in the same object,
  which runs correctly; the real bug (an initializer reading a property declared after it) is
  already a compiler error ("variable 'b' must be initialized", checked with this detekt build).
  Maven Central refused CI downloads (HTTP 429), so the script falls back to Google's mirror of
  Central, checks the same SHA-256 and caches the jar between runs. LeakCanary 2.14 is a `debugImplementation`
  (the fast and release builds do not contain it); the 14 emulator tests that open the app have an
  outermost `DetectLeaksAfterTestSuccess` rule, and `LeakCheckCoversScreenTestsTest` (unit test)
  lists any test that opens the app without it.

## Measured before the gate (detekt, light analysis, 1.23.27 code)

182 findings with the chosen rules: 175 SwallowedException, 2 ExplicitGarbageCollectionCall,
2 EmptyElseBlock, 1 UnconditionalJumpStatementInLoop, 1 RethrowCaughtException, 1 ForEachOnRange.
The full analysis in CI adds the type-based rules; its counts go here once measured.

## How it is proven

- A `[hold]` commit that keeps an Activity in a static field must fail lint (StaticFieldLeak) and
  the LeakCanary test; a commit that wraps a suspend call in `catch (e: Exception)` must fail
  detekt (SuspendFunSwallowedCancellation); a commit that opens a stream without `use` must fail
  detekt (MissingUseCall). Each is reverted after the failing run is recorded.
- A commit that adds a line to a baseline must fail the baseline check.
