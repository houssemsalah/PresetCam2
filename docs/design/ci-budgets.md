# Hard budgets that fail the build (ledger item 9)

## Problem

`docs/QUALITY_STANDARD.md` section 3 lists seven hard budgets, but nothing enforces them: a build
that breaks every one still goes green in CI and can be published. The phone's last full self-test
(1.23.24 fast build, SM-S938B, run 20261225_202200) shows how far off the builds are today:

| Budget | Phone, 1.23.24 | Verdict |
|---|---|---|
| Plain photo, shutter to saved, 1.0 s | median 2.55 s, all 11 plain shots over, worst 3.9 s | fails |
| SMART / multi-frame, 2.5 s | median 6.8 s, all 44 over; tripod night RAW 20.2 s | fails |
| Slider preview, 30 fps, no frame over 66 ms | ENG-05 slider render 82 ms average | fails |
| App start to live preview, 1.5 s | not measured by the self-test | unknown |
| Java heap under 400 MB | peak 472 MB | fails |
| Native growth over a run, 150 MB | 272 MB at the first case, 568 MB at the last: +297 MB (peak 691 MB) | fails |
| No caught error or crash in a case | per case, already a case failure | enforced by the self-test |

So the gate is not a formality: from the day it is on, release builds stop until these are fixed.

## Options

1. Put the phone budgets straight into CI on the emulator. Rejected: the emulator (x86_64,
   SwiftShader GPU, 640x480 virtual camera, shared runner CPU) is neither faster nor slower than the
   phone by a fixed factor, so a phone time budget there either never fires or always fires.
2. Only check budgets on the phone, by hand, at release. Rejected: a regression is found days late
   and depends on someone reading a zip.
3. **Two enforcement points from one source of truth** (chosen):
   - **Phone gate** (the real budgets): a checker reads the phone self-test export (`run.json`) and
     fails on any budget broken in any case. It is a box of the release gate; the hub runs it on
     Houssem's zip before the reviewer and the reviewer reruns it.
   - **CI gate** (every push): device-independent budgets are enforced exactly (no crash, no caught
     error, Java heap under 400 MB, native growth under 150 MB over the benchmark run). Time budgets
     get an emulator ceiling of their own, set from measured CI runs, plus the slowdown check of
     item 14 (`ci-benchmarks.md`). The build fails on either.

## Design

- `tools/perf/budgets.json` is the single source. Each entry has the phone budget, the CI ceiling
  (null until measured) and how a case is classified:
  - plain photo: a capture with no merge stage;
  - multi-frame: a merge stage with up to 8 frames;
  - long exposure (NIGHT, tripod): budget on the work after the last frame arrives
    (shutter-to-saved minus shutter-to-frames) of 2.5 s, because the exposure time itself is the
    scene's, not the app's. This row is added to the standard (it adds a budget, loosens none).
- `tools/perf/check_budgets.py`:
  - `--phone run.json`: every case against the phone budgets; prints a table (case, measure, value,
    budget) and exits 1 on any breach. Missing measures fail too (a budget that cannot be checked
    is not met), except where the standard says "not measured yet" with an owner.
  - `--ci perf.json`: the CI benchmark output against the CI ceilings and the exact budgets.
  - `--doc`: the table in `QUALITY_STANDARD.md` and `budgets.json` must agree; the unit tests run
    this, so the two never drift.
  - **Never loosened, enforced:** the `budgets` job compares `budgets.json` with every earlier version
    of it, on this branch's history and on the branches in `tools/perf/baseline-branches.txt`
    (`tools/ci/file-versions.sh`): no value may be above the strictest it ever was, and no budget or
    value may be removed. Comparing with the parent commit only was not enough: the first proof
    showed that a loosened budget then passes on the next commit. Tightening is free, and a CI
    ceiling may go from unset to a value, never back.
- The checker has its own tests (`tools/perf/test_check_budgets.py`, on frozen copies of the
  budgets and the standard in `tools/perf/testdata/`): passing and failing samples, the
  classification rules, missing data, the loosening check (also two commits back), run in the
  `budgets` job, which `publish` needs.
- Start-up on the phone needs one measure the app does not yet log: process start to first preview
  frame. Request to the hub: log `Start to live preview N ms` once per cold launch, from
  `Process.getStartElapsedRealtime()` to the existing first-frame event, and export it in the
  self-test. Until then the phone row reads "not measured" and the release gate box stays open.

## Added Dec 28 (supervisor's review, L7)

- **Beauty, tool by tool.** `beauty_tool_preview`: each portrait case (`POR-..`) on its own, the
  engine's render for the slider preview (`render_ms`) at most 66 ms, the slider's frame budget,
  since a Beauty slider drags like any other. One slow tool cannot hide in an average: on 1.23.24
  every tool was 2 to 53 ms except Relight, 305 ms.
- **AI tools.** `ai_tool_result`: denoise, eraser, heal, remove and lens blur, tap to result
  (`timingsMs.render`) at most 1.5 s (1.23.24: 127 to 1302 ms). The upscales have their own rows,
  `ai_upscale_2x` 3.0 s and `ai_upscale_4x` 10 s (1.23.24: 2.4 s and 9.0 s), set at the measured
  time with about 10 % room so that they hold today's speed and tighten as the models get faster.
- **AI model load.** `ai_model_load`: at most 1.0 s on first use. The self-test does not record it
  yet (`metrics.model_load_ms` on the AI case that loads a model): it reads "not measured" and is
  debt until the hub logs it.
- **Native peak.** `native_peak_over_start`: the highest native heap of the run over its level at
  the first case, at most 300 MB, beside first-to-last growth. Growth misses memory a capture takes
  and gives back; the peak is what the system kills a camera app for. 300 MB holds an 8-frame
  12 MP YUV burst (about 145 MB), the merged 12 MP output (48 MB), the JPEG encode and about 100 MB
  of room; the tiled merge needs no full-size accumulators. 1.23.24: 272 MB at the first case,
  691 MB at PRE-SHOT-41, so +420 MB. On CI the device benchmark measures it too
  (`device.native_peak_over_start_mb`); its CI ceiling stays unset until its first numbers are in.
- **Budget debt.** A budget the app breaks today cannot be left failing every phone check (a gate
  that is always red is read past) or loosened (a budget that moves to the build is no budget).
  `budgets.json` lists the debt case by case: budget, case, the value measured (rounded up), the
  date and the ledger line that owns the fix (BD1 to BD10, one per budget). On the phone a break
  inside its recorded debt is shown as **debt**, with its ledger line, and does not fail the run; a
  break in a case with no debt, or worse than its debt, fails. The table was seeded once, from the
  1.23.24 phone run (63 entries); from then on the `budgets` job fails a commit that adds an entry
  for an existing budget, raises one, re-adds one that was paid off, or removes the table. A new
  budget may come with its own debt in the commit that adds it. The standard's section 3 shows a
  summary row per budget in debt (cases, worst, ledger lines), checked against `budgets.json`.

## How it is proven

- The checker run on the 1.23.24 export must fail with the breaches in the table above (before the
  debt table); with it, it shows 63 breaks as debt and fails on any case made slower than its debt
  (unit tests `Debt`, `DebtShrinks`, `StandardDebt`, `ToolBudgets`).
- A deliberate `[hold]` commit that adds a 2 s sleep before the plain save path must fail the CI
  ceiling and the slowdown check; a commit that keeps a 200 MB array alive in the app must fail
  the heap budget. Both are reverted after the failing runs are recorded here.
- A commit that raises one value in `budgets.json` must fail the loosening check, also on the
  commit after it. Done: branch `claude/lumora-ci-proof-budgets`, run 52390208075, the plain photo
  budget raised to 1.5 s and then an ordinary follow-up commit: the `budgets` job failed with
  "phone.max_ms is 1500, above its strictest earlier value 1000".
- A commit that raises one recorded debt must fail the debt check. Done: branch
  `claude/lumora-proof-debt` (70bc236, never merged), run 52413286168: the `budgets` job failed with
  "debt for 'java_heap' at peak is 520, above its lowest earlier 472".
