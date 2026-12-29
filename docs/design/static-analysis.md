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
     The job summary names which of three it was (supervisor's review): "passed", "failed, new
     findings", or "tool error" (crash, invalid configuration, or compiler errors during analysis,
     which leave the type-based rules resolving nothing), so a broken tool is never read as code to
     fix, and a run where nothing was checked is never read as clean.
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
  too. The appendix sorts the baseline entries by rule, with the verdict for each: bug,
  intentional (to be suppressed in code with a reason) or false alarm.
- **As built.** All of it runs in the `lint` job, which `publish` needs: the baseline checker's tests,
  "Baselines present", "Baselines only shrink", `lintDebug` (findings printed in the log, SARIF and
  HTML in the artifact), then `:app:writeDetektClasspath` and `tools/static/run-detekt.sh`. The
  script downloads detekt and checks its pinned SHA-256. A wrong classpath does
  not crash detekt; it reports compiler errors and its type-based rules then pass everything, so
  compiler errors during the analysis fail the job too, with none allowed. The first full run had
  151, all from one cause: detekt cannot run the kotlinx.serialization compiler plugin, so the
  `serializer()` it adds to each @Serializable class did not exist, and every value read through it
  lost its type (78 calls, 2 of them bare `serializer()` inside the class, and the follow-on errors).
  `tools/static/serializer_shim.py` copies the sources to `app/build/detekt/shim` with
  `Type.serializer()` written as `serializer<Type>()` and a bare `serializer()` as
  `kotlinx.serialization.serializer()` (its type comes from where the value goes): the library's
  own lookup of the same serializer, with the same type, on the same line. detekt runs on the copy
  with its root as base path, so paths in reports and the baseline read as the real files. A call it
  rewrites wrongly or misses stays a compiler error and fails the job. `PropertyUsedBeforeDeclaration`
  is on (since Dec 28, supervisor's review): its 841 findings were all functions reading a constant
  declared lower in the same object, which runs correctly, so they go in the baseline rather than
  the rule being off; any new one fails. A baseline may only shrink, with one exception the check
  enforces: findings of a rule that was explicitly off in every earlier version may enter it when
  the rule is turned on. Each earlier baseline is read with the `detekt.yml` of its own commit
  (`check_baselines.py --config --paired-configs`), and a rule's entries are compared only with the
  versions that had the rule on: the commit that turns it on brings its findings in, every later
  commit may only shrink them, and turning the rule off and on again brings nothing more. (The first
  version compared with every earlier config without pairing them, so the commit after the one
  that turned the rule on failed: run 52415359195.)
  When detekt finds new findings, `run-detekt.sh` prints their baseline ids (`NEW-BASELINE-ID`) for
  that one case; any other new finding is fixed in the code.
  Maven Central refused CI downloads (HTTP 429), so the script falls back to Google's mirror of
  Central, checks the same SHA-256 and caches the jar between runs. LeakCanary 2.14 is a `debugImplementation`
  (the fast and release builds do not contain it); the 14 emulator tests that open the app have an
  outermost `DetectLeaksAfterTestSuccess` rule, and `LeakCheckCoversScreenTestsTest` (unit test)
  lists any test that opens the app without it.

## Measured before the gate (detekt, light analysis, 1.23.27 code)

182 findings with the chosen rules: 175 SwallowedException, 2 ExplicitGarbageCollectionCall,
2 EmptyElseBlock, 1 UnconditionalJumpStatementInLoop, 1 RethrowCaughtException, 1 ForEachOnRange.

## Appendix: what the baselines hold (full analysis on CI, Dec 28, code of 1.23.27)

The baselines are the to-do list of findings that were in the code before the gate. Nothing may
be added to them; each entry leaves when its code is fixed, or is suppressed in the code with a
reason. They are sorted here by rule, with the verdict for each; the per-file list went to the
build thread, which owns the app code.

**detekt, 253 entries, 0 analysis errors**

| Rule | Entries | Verdict |
|---|---|---|
| SwallowedException | 131 | Mostly intentional fallbacks (a camera call that may fail on some phones, a file that may be gone), but the exception is dropped without a log line, so a failure on a tester's phone leaves no trace. Fix: log it to `DiagnosticsLog`, or suppress with the reason where the fallback is the whole point |
| MissingUseCall | 57 | Mixed: output streams and image readers opened without `use` are real leaks when a write throws; camera device and session objects are closed in their own callbacks (false alarm, suppress with reason) |
| SuspendFunSwallowedCancellation | 32 | Bugs, 26 of them: `catch (IllegalStateException)` (10), `runCatching` (10) and `catch (Exception)` or `RuntimeException` (6) around suspend calls also catch `CancellationException` (a subclass of IllegalStateException), so a closed screen's work keeps running. The other 6 handle it correctly (rethrow, or `ensureActive()` first): false alarms |
| UnnecessaryNotNullOperator | 11 | Harmless; remove the `!!` |
| SuspendFunInFinallySection | 4 | Bugs: a suspend call in `finally` does not run when the coroutine was cancelled (CameraEngine `await` and `guarded`, RobustSettingsProbe `close`, VendorLabRunner `delay`); wrap in `withContext(NonCancellable)` |
| ForbiddenMethodCall | 3 | `System.gc()` twice (FullTestHub, StackProcessor) and `Thread.sleep` in ProAudioRecorder: blocks a thread and forces full collections |
| UnnecessarySafeCall | 3 | Harmless |
| ExplicitGarbageCollectionCall | 2 | Same two `gc()` calls as above |
| NullCheckOnMutableProperty | 2 | CameraEngine `highSpeedConfig` and `meteringOverride`: another thread may change them between the check and the use; read them once into a local |
| EmptyElseBlock | 2 | BeautyCases, GallerySearch: an `if` used as an expression with no else; harmless, unclear |
| UnconditionalJumpStatementInLoop | 1 | LineSegments: the inner loop always leaves at its first pass; check that merging only the first neighbour is meant |
| RethrowCaughtException | 1 | FullTestRunner: catches and rethrows unchanged; harmless |
| IgnoredReturnValue | 1 | CameraEngine `get()` on a future, result unused; harmless |
| ForEachOnRange | 1 | SuperResolution: a new thread pool per call is the real waste here |
| DoubleMutabilityForCollection | 1 | CurvePanel: `var` holding a mutable list; harmless |
| CastNullableToNonNullableType | 1 | MainActivity: a crash if the cast value is ever null; check |

`PropertyUsedBeforeDeclaration` (841 findings) was off when this was measured; it is now on, with
its findings in the baseline (above). The light
analysis measured earlier had 175 SwallowedException; full analysis resolves more catch types and
reports 131.

**lint, 81 entries**

| Issue | Entries | Verdict |
|---|---|---|
| UseKtx | 47 | Style: a Kotlin extension exists for the call |
| InlinedApi | 6 | Constants newer than minSdk 29, used behind version checks: false alarm |
| VisibleForTests | 5 | Production code calls a test-only function: check |
| UnusedResources | 5 | Dead resources: remove |
| AutoboxingStateCreation | 5 | `mutableStateOf` with a number: boxes on every change; use `mutableIntStateOf` and friends |
| ModifierParameter | 4 | Compose: `modifier` not the first optional parameter |
| ConfigurationScreenWidthHeight | 2 | Reads screen size from `Configuration` instead of the window: wrong in split screen |
| StaticFieldLeak (error) | 1 | `EditorViewModel(context)`: its factory passes the application context, so no leak today; typing the parameter as `Application` would make it impossible |
| UseOfNonLambdaOffsetOverload, ReportShortcutUsage, ObsoleteSdkInt, LocalContextResourcesRead, DiscouragedApi, ChromeOsAbiSupport | 1 each | Minor |

## How it is proven

Each proof is a `[hold]` commit on its own branch, cut from e7d578c (the first commit with the
baselines), never merged. Recorded Dec 28:

| Proof | Branch | Run, job | Result |
|---|---|---|---|
| An Activity kept in a static field | `claude/lumora-proof-lint-leak` | 52401781049, 162091803409 | lint failed: 2 StaticFieldLeak errors in `LintLeakProof.kt` (lines 5 and 7); detekt had no new findings |
| A suspend call in `catch (e: Exception)`, a `println`, a stream opened without `use` | `claude/lumora-proof-detekt` | 52401786053, 162091819519 | lint clean; detekt failed: SuspendFunSwallowedCancellation (13:11), SwallowedException (13:18), ForbiddenMethodCall `println` (14:13), MissingUseCall `FileInputStream` (19:38) |
| A line added to the detekt baseline | `claude/lumora-proof-baseline-growth` | 52401790540, 162091834744 | failed: "1 entry not in every earlier version ... a baseline may only shrink" |
| A screen test that keeps the activity in a static field | `claude/lumora-proof-leakcanary` | ui-tests 52401843065, 162096137470 | failed: NoLeakAssertionFailedError, `static LeakProofTest.kept` holding the destroyed MainActivity (41 kB), from DetectLeaksAfterTestSuccess |

The clean commit e7d578c passed lint, detekt (0 compiler errors, no new findings) and the baseline
check in run 52401692743. LeakCanary on the real screen tests: the first other-phones run
(52401692743, Android 10, Android 13 small screen, tablet) failed PhotoPresetCaptureTest on a real
leak, not a false alarm: the app-wide CameraEngine keeps the Preview use case, whose surface
provider holds the closed screen's PreviewView and with it the destroyed MainActivity (about
1.2 MB each time). The fix belongs to the camera code and was passed on with the chain.
