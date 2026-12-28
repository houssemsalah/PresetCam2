# Release gate

Copy the block below for each version, fill every line, and keep it here. A line that is not
ticked with proof blocks the release. Rules are in `docs/QUALITY_STANDARD.md`.

## Template

```
## <version> (versionCode <n>)
- [ ] versionName and versionCode bumped; tag apk-<version> is new
- [ ] CI green (unit tests, strict lint): run <id>
- [ ] Emulator UI run green: run <id>
- [ ] Every fix has a design note in docs/design/
- [ ] Every fix shown working: before/after on his golden photos (paths) and a measurement
- [ ] Every reported bug touched has a regression test (names)
- [ ] Self-test strict checks: no one-pixel passes, caught errors fail, time budgets met
- [ ] Budgets in QUALITY_STANDARD.md section 3 met or listed as open with numbers
- [ ] Reviewer session findings fixed (link)
- [ ] Requests ledger updated with status and proof for each item
- [ ] Release published (normal + debug APK)
```

## 1.23.26 (versionCode 68)

Filled in as the work lands; see the bottom of this section for open items.
