# Frozen copy of the standard's budget section, for the checker's own tests

## 3. Hard budgets (fail the case or the build)

| Measure | Budget | Where it is checked |
|---|---|---|
| Plain photo, shutter to saved | 1.0 s | self-test capture cases |
| SMART / multi-frame photo, shutter to saved | 2.5 s | self-test capture cases |
| Long-exposure photo (night, tripod, astro, brackets), work after the last frame | 2.5 s | self-test capture cases |
| Preview while a slider moves | 30 fps, no frame over 66 ms | self-test editor cases |
| App start to live preview | 1.5 s | self-test and CI benchmark |
| Java heap | under 400 MB | diagnostics |
| Native memory | must not grow over a run by more than 150 MB | diagnostics |
| Caught error or crash during a case | none | the case fails |

Budgets are tightened as builds get faster, never loosened to make a build pass.

The numbers live in `tools/perf/budgets.json`, which must match this table (a unit test checks).
`tools/perf/check_budgets.py --phone run.json` checks a phone self-test export against them and is a
box of the release gate; CI checks its own ceilings on every push and fails any commit that raises a
budget (`docs/design/ci-budgets.md`).
