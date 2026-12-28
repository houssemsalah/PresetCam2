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
- **Existing findings** are recorded in `lint-baseline.xml` and `detekt-baseline.xml`: a new
  finding fails the build at once, the old ones are listed for the owners to fix. A check in CI
  fails the build if either baseline gains an entry (it may only shrink), so the baseline can never
  be used to wave a new problem through. Each baseline entry is triaged in this note's appendix:
  bug, intentional (suppressed in code with a reason) or false alarm.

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
