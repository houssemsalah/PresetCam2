# Crash and freeze reports from phones (ledger item 15)

## Problem

When Lumora crashes or freezes on a phone, we learn of it only if Houssem runs a self-test and
sends the zip: `DiagnosticsLog` saves Java crashes to `crashes.txt` on the phone, but nothing is
sent, freezes (ANRs) are not recorded at all, and native crashes in the AI and camera libraries
(LiteRT, QNN, the Hexagon NPU code) end the process before the Java handler runs. Testers on other
phones (item 17) would crash silently.

## What a report must cover

Java/Kotlin crashes, native crashes (NDK), freezes of 5 s or more (ANR), with the version, phone
model, Android version, the app's own last log lines and the screen; never photos, picture
contents, location, file names of photos or anything that names the person. Off switch in
Settings; the debug build sends nothing.

## Options (prices and terms read on the vendors' sites on Dec 28, 2026)

| Service | Cost for us | Crashes / native / freezes | Where data lives | Setup |
|---|---|---|---|---|
| **Sentry** | Free plan: 5,000 errors a month, 1 user, 30 days kept. Team plan $26 a month (yearly) or $29 monthly | yes / yes (NDK package) / yes | US or EU (Frankfurt), chosen once when the account is made | He makes the account; the app gets a key (DSN) as a CI secret |
| **Firebase Crashlytics** | Free, no limit | yes / yes (separate NDK setup) / yes | Google, US | He makes a Firebase project; a `google-services.json` file and two Gradle plugins go in the build; Google Analytics is advised alongside |
| **BugSnag** (SmartBear) | Free: 7,500 events a month, 1 user, 7 days kept; paid prices not listed | yes / yes / yes | not checked | Account and key |
| **GlitchTip** | Free hosted: 1,000 events a month, 30 days; $15 a month for more; or free on his own server | yes / partly (native crash symbols are limited) / yes | US or Germany, or his server | Account and key; uses Sentry's app library |
| **ACRA** (open source) | Free, no account | Java crashes only; no native crashes, no freezes | Wherever it sends: an email he taps to send, or his own server | No account; reports by email need a tap per crash |

## Recommendation

**Sentry, EU region, free plan.** It is the only option that covers all three failure kinds out
of the box, keeps data in the EU, needs no Google project file in the public repository, and its
Android library also measures app start and slow or frozen frames on real phones, which feeds the
phone budgets of item 9 from every tester, not only from his S25 Ultra. 5,000 errors a month is far
more than a test group sends. Crashlytics is the strong alternative if he prefers free with no
limit and does not mind Google, US hosting and Firebase files in the repo.

## How it will be built once he chooses

- A small `CrashReporting` wrapper started from `PresetCamApp.onCreate`, before the existing
  `DiagnosticsLog` handler (which keeps working offline and in the self-test zip).
- The key comes from a CI secret into the fast and release builds only; with no key the library is
  not started, so a fork or a local build sends nothing.
- Privacy: no screenshots, no view hierarchy, no user id, no IP kept (server setting), photo paths
  and content addresses removed from every message before sending; Settings > About > "Send crash
  reports" (on by default for his test builds, with a line saying what is sent).
- R8 mapping files uploaded from CI for the release build, so stack traces are readable.

### Added Dec 28 (supervisor's review)

- **Sentry settings, fixed in code:** `sendDefaultPii = false` (no IP, no user, no device name);
  `attachScreenshot` and `attachViewHierarchy` off; breadcrumbs kept only for the app's own log
  lines, lifecycle and camera state, each passed through the same scrubber as messages (file
  paths, `content://` addresses, coordinates and anything that looks like a name or address are
  removed before the event leaves the phone), with network and user-interaction breadcrumbs off
  (a tap breadcrumb can carry a button's text, a network one a URL with a file name). A unit test
  feeds the scrubber photo paths, content addresses and EXIF GPS lines and checks none survive.
- **The key and upload token are CI secrets**, never in the repository: the DSN goes into the fast
  and release builds from a secret; the auth token for mapping uploads is used only by the release
  job. The repository is public, so a key in it would let anyone send into his account.
- **The account is his:** he chooses the service and region, makes the account and adds the two
  secrets in GitHub's settings; nothing is set up for him.
- **Errors that never crash are reported too**, because they are what testers meet: a failed
  capture, a failed save, a camera that would not open or closed with an error, and an AI model
  that failed to load, each sent once per session as a handled error with its stage and the
  camera's error code. A `CancellationException` is never reported or swallowed: it is rethrown
  (the static analysis found 26 catches that swallowed it; see `docs/design/static-analysis.md`),
  so a closed screen never shows up as an error or keeps work running.

## How it is proven

- An emulator test starts the library with a dummy key, triggers a test crash, a native crash and
  a 6 s main-thread freeze in a test build, and checks that three reports are written to the
  library's outbox on disk with no photo path in them (no network needed).
- Then one real test crash from his phone must appear in his account, which he confirms.
