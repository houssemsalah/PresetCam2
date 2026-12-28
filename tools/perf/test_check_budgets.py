"""Tests for check_budgets.py: python3 -m unittest discover -s tools/perf -p 'test_*.py'."""
from __future__ import annotations

import copy
import contextlib
import io
import json
import tempfile
import unittest
from pathlib import Path

import check_budgets as cb

# The tests judge frozen copies, so they test the checker, not today's numbers: the CI budgets job
# checks the live standard and budgets.json with --doc and --no-loosen.
FIXTURE_BUDGETS = Path(__file__).resolve().parent / "testdata" / "budgets.json"
FIXTURE_STANDARD = Path(__file__).resolve().parent / "testdata" / "standard.md"


def case(cid: str, total: int | None = None, frames: int | None = None, merge: bool = False,
         remarks: list[str] | None = None, java: float = 200, native: float = 300, **metrics) -> dict:
    timings = {}
    if total is not None:
        timings["shutter_to_saved"] = total
    if frames is not None:
        timings["shutter_to_frames"] = frames
    if merge:
        timings["merge"] = 100
    m = {"memory_java_mb": java, "memory_native_mb": native}
    m.update(metrics)
    return {"id": cid, "status": "PASS", "actual": "", "timingsMs": timings,
            "metrics": m, "remarks": remarks or [], "problems": []}


def good_run() -> dict:
    slider = case("ENG-05", average_ms=20.0, slowest_ms=40.0)
    slider["actual"] = "Slider preview render: 20 ms (target 120 ms)"
    return {
        "info": {"appVersion": "9.9.9", "device": "test", "runId": "r1"},
        "results": [
            case("CAM-01", total=800),
            case("CAM-02", total=2000, merge=True, remarks=["SMART 4 frames"]),
            case("CAM-03", total=9000, frames=8000, merge=True, remarks=["Merged: NIGHT 16 frames"]),
            slider,
            case("UX-01", start_to_preview_ms=1200.0, native=400),
        ],
    }


def broken(report: cb.Report) -> set[str]:
    return {f.budget for f in report.findings if not f.ok}



class Quiet(unittest.TestCase):
    """Keeps the code's ::error lines out of the CI log, where GitHub would show them as annotations."""

    def setUp(self) -> None:
        super().setUp()
        self._quiet = contextlib.ExitStack()
        self._quiet.enter_context(contextlib.redirect_stdout(io.StringIO()))
        self._quiet.enter_context(contextlib.redirect_stderr(io.StringIO()))

    def tearDown(self) -> None:
        self._quiet.close()
        super().tearDown()

class PhoneBudgets(unittest.TestCase):
    def setUp(self) -> None:
        self.budgets = cb.load_budgets(FIXTURE_BUDGETS)

    def test_a_run_within_every_budget_passes(self) -> None:
        report = cb.check_phone(good_run(), self.budgets)
        self.assertFalse(report.failed, report.render())

    def test_classifies_plain_multi_frame_and_long_exposure(self) -> None:
        run = good_run()["results"]
        self.assertEqual(cb.capture_kind(run[0]), "plain")
        self.assertEqual(cb.capture_kind(run[1]), "multi")
        self.assertEqual(cb.capture_kind(run[2]), "long")
        self.assertIsNone(cb.capture_kind(run[3]))

    def test_a_merge_of_an_unknown_kind_is_judged_as_multi_frame(self) -> None:
        self.assertEqual(cb.capture_kind(case("X", total=10, merge=True, remarks=["NEWKIND 6 frames"])), "multi")

    def test_slow_saves_break_their_budgets(self) -> None:
        run = good_run()
        run["results"][0] = case("CAM-01", total=1001)
        run["results"][1] = case("CAM-02", total=2501, merge=True, remarks=["SMART 4 frames"])
        self.assertEqual(broken(cb.check_phone(run, self.budgets)), {"plain_photo_save", "multi_frame_save"})

    def test_long_exposure_counts_only_the_work_after_the_last_frame(self) -> None:
        run = good_run()
        run["results"][2] = case("CAM-03", total=30000, frames=27600, merge=True, remarks=["ASTRO 64 frames"])
        self.assertFalse(cb.check_phone(run, self.budgets).failed)
        run["results"][2] = case("CAM-03", total=30000, frames=27000, merge=True, remarks=["ASTRO 64 frames"])
        self.assertEqual(broken(cb.check_phone(run, self.budgets)), {"long_exposure_processing"})

    def test_long_exposure_without_a_frames_time_fails(self) -> None:
        run = good_run()
        run["results"][2] = case("CAM-03", total=3000, merge=True, remarks=["NIGHT 8 frames"])
        self.assertEqual(broken(cb.check_phone(run, self.budgets)), {"long_exposure_processing"})

    def test_slider_needs_30_fps_and_no_frame_over_66_ms(self) -> None:
        for average, slowest in ((34.0, 40.0), (20.0, 67.0)):
            run = good_run()
            run["results"][3]["metrics"].update(average_ms=average, slowest_ms=slowest)
            self.assertEqual(broken(cb.check_phone(run, self.budgets)), {"slider_preview"}, (average, slowest))

    def test_a_budget_that_cannot_be_measured_is_not_met(self) -> None:
        run = good_run()
        run["results"] = [r for r in run["results"] if r["id"] != "UX-01"]
        self.assertIn("start_to_preview", broken(cb.check_phone(run, self.budgets)))
        run = good_run()
        run["results"] = [r for r in run["results"] if r["id"] != "ENG-05"]
        self.assertTrue(cb.check_phone(run, self.budgets).problems)

    def test_heap_at_the_budget_breaks_it(self) -> None:
        run = good_run()
        run["results"][1]["metrics"]["memory_java_mb"] = 400
        self.assertEqual(broken(cb.check_phone(run, self.budgets)), {"java_heap"})

    def test_native_growth_is_first_to_last_case(self) -> None:
        run = good_run()
        run["results"][-1]["metrics"]["memory_native_mb"] = 451  # first case is 300
        self.assertEqual(broken(cb.check_phone(run, self.budgets)), {"native_growth"})

    def test_an_error_in_the_app_log_breaks_the_no_error_budget(self) -> None:
        run = good_run()
        run["results"][0]["remarks"] = ["App log, error: [Stack] merge failed"]
        self.assertEqual(broken(cb.check_phone(run, self.budgets)), {"errors"})
        run = good_run()
        run["results"][0]["problems"] = ["The app crashed during the case"]
        self.assertEqual(broken(cb.check_phone(run, self.budgets)), {"errors"})

    def test_a_warning_in_the_app_log_is_not_an_error(self) -> None:
        run = good_run()
        run["results"][0]["remarks"] = ["App log, warn: [CameraEngine] Use case combination rejected"]
        self.assertFalse(cb.check_phone(run, self.budgets).failed)

    def test_skipped_cases_are_not_judged(self) -> None:
        run = good_run()
        slow = case("CAM-09", total=9999)
        slow["status"] = "SKIP"
        run["results"].append(slow)
        self.assertFalse(cb.check_phone(run, self.budgets).failed)


class CiBudgets(unittest.TestCase):
    def setUp(self) -> None:
        self.budgets = cb.load_budgets(FIXTURE_BUDGETS)

    def perf(self, **values: float) -> dict:
        base = {"device.java_heap_peak_mb": 300, "device.native_growth_mb": 50, "device.errors_and_crashes": 0}
        base.update(values)
        return {"commit": "abc", "run_id": "1", "measures": {k: {"median": v} for k, v in base.items()}}

    def test_within_the_ceilings_passes(self) -> None:
        self.assertFalse(cb.check_ci(self.perf(), self.budgets).failed)

    def test_over_a_ceiling_fails(self) -> None:
        self.assertEqual(broken(cb.check_ci(self.perf(**{"device.java_heap_peak_mb": 401}), self.budgets)), {"java_heap"})
        self.assertEqual(broken(cb.check_ci(self.perf(**{"device.errors_and_crashes": 1}), self.budgets)), {"errors"})

    def test_a_missing_measure_fails(self) -> None:
        perf = self.perf()
        del perf["measures"]["device.native_growth_mb"]
        self.assertEqual(broken(cb.check_ci(perf, self.budgets)), {"native_growth"})


class Standard(unittest.TestCase):
    def test_the_frozen_standard_and_budgets_agree(self) -> None:
        text = FIXTURE_STANDARD.read_text(encoding="utf-8")
        report = cb.check_doc(text, cb.load_budgets(FIXTURE_BUDGETS))
        self.assertFalse(report.failed, report.render())

    def test_a_changed_number_in_the_standard_is_caught(self) -> None:
        text = FIXTURE_STANDARD.read_text(encoding="utf-8")
        changed = text.replace("| Plain photo, shutter to saved | 1.0 s |", "| Plain photo, shutter to saved | 1.2 s |")
        self.assertNotEqual(text, changed)
        self.assertTrue(cb.check_doc(changed, cb.load_budgets(FIXTURE_BUDGETS)).failed)

    def test_a_row_only_in_the_standard_is_caught(self) -> None:
        text = FIXTURE_STANDARD.read_text(encoding="utf-8")
        changed = text.replace("| Java heap |", "| Video start |  1 s | x |\n| Java heap |")
        self.assertTrue(cb.check_doc(changed, cb.load_budgets(FIXTURE_BUDGETS)).failed)


class NeverLoosened(unittest.TestCase):
    def setUp(self) -> None:
        self.old = cb.load_budgets(FIXTURE_BUDGETS)

    def test_unchanged_and_tightened_pass(self) -> None:
        new = copy.deepcopy(self.old)
        new["plain_photo_save"]["phone"]["max_ms"] = 900
        self.assertFalse(cb.check_no_loosen(self.old, new).failed)

    def test_a_raised_budget_fails(self) -> None:
        new = copy.deepcopy(self.old)
        new["plain_photo_save"]["phone"]["max_ms"] = 1100
        self.assertTrue(cb.check_no_loosen(self.old, new).failed)

    def test_a_raised_or_cleared_ci_ceiling_fails(self) -> None:
        new = copy.deepcopy(self.old)
        new["java_heap"]["ci"]["max"] = 500
        self.assertTrue(cb.check_no_loosen(self.old, new).failed)
        new = copy.deepcopy(self.old)
        new["java_heap"]["ci"]["max"] = None
        self.assertTrue(cb.check_no_loosen(self.old, new).failed)

    def test_a_removed_budget_fails(self) -> None:
        new = copy.deepcopy(self.old)
        del new["errors"]
        self.assertTrue(cb.check_no_loosen(self.old, new).failed)

    def test_a_first_ci_ceiling_may_be_set(self) -> None:
        new = copy.deepcopy(self.old)
        new["plain_photo_save"]["ci"]["max"] = 4000
        self.assertFalse(cb.check_no_loosen(self.old, new).failed)

    def test_a_budget_loosened_two_commits_ago_still_fails(self) -> None:
        # Commit A raised the budget (and failed); commit B on top must not pass by comparing with A.
        loosened = copy.deepcopy(self.old)
        loosened["plain_photo_save"]["phone"]["max_ms"] = 1500
        self.assertTrue(cb.check_no_loosen([self.old, loosened], copy.deepcopy(loosened)).failed)

    def test_tightened_then_raised_back_fails(self) -> None:
        tight = copy.deepcopy(self.old)
        tight["plain_photo_save"]["phone"]["max_ms"] = 800
        self.assertTrue(cb.check_no_loosen([self.old, tight], copy.deepcopy(self.old)).failed)


class CommandLine(Quiet):
    def test_exit_code_is_1_on_a_broken_budget_and_0_otherwise(self) -> None:
        with tempfile.TemporaryDirectory() as d:
            good = Path(d) / "good.json"
            good.write_text(json.dumps(good_run()))
            self.assertEqual(cb.main(["--budgets", str(FIXTURE_BUDGETS), "--phone", str(good)]), 0)
            bad_run = good_run()
            bad_run["results"][0] = case("CAM-01", total=5000)
            bad = Path(d) / "bad.json"
            bad.write_text(json.dumps(bad_run))
            self.assertEqual(cb.main(["--budgets", str(FIXTURE_BUDGETS), "--phone", str(bad)]), 1)


# ---------------------------------------------------------------------------------------------
# L7: Beauty and AI tools, model load, native peak, and the budget debt

TOOL_BUDGETS = [
    {"id": "beauty_tool_preview", "doc_measure": "Beauty tool preview, each tool on a portrait",
     "doc_budget": "66 ms per render", "phone": {"max_ms": 66}, "ci": None},
    {"id": "ai_tool_result", "doc_measure": "AI tool, tap to result", "doc_budget": "1.5 s",
     "phone": {"max_ms": 1500}, "ci": None},
    {"id": "ai_upscale_2x", "doc_measure": "AI 2x upscale", "doc_budget": "3.0 s", "phone": {"max_ms": 3000}, "ci": None},
    {"id": "ai_upscale_4x", "doc_measure": "AI 4x upscale", "doc_budget": "10 s", "phone": {"max_ms": 10000}, "ci": None},
    {"id": "ai_model_load", "doc_measure": "AI model load", "doc_budget": "1.0 s", "phone": {"max_ms": 1000}, "ci": None},
    {"id": "native_peak_over_start", "doc_measure": "Native memory peak", "doc_budget": "300 MB",
     "phone": {"max_mb": 300}, "ci": {"measure": "device.native_peak_over_start_mb", "max": None}},
]


def tool_budgets() -> dict:
    budgets = cb.load_budgets(FIXTURE_BUDGETS)
    for b in copy.deepcopy(TOOL_BUDGETS):
        budgets[b["id"]] = b
    return budgets


def tool_case(cid: str, actual: str, render: float | None = None, render_ms: float | None = None, **metrics) -> dict:
    c = case(cid, **metrics)
    c["actual"] = actual
    if render is not None:
        c["timingsMs"]["render"] = render
    if render_ms is not None:
        c["metrics"]["render_ms"] = render_ms
    return c


def tool_run() -> dict:
    run = good_run()
    run["results"] += [
        tool_case("POR-01", "Smooth at 55 on 1 face(s): change 2.8", render=80, render_ms=27),
        tool_case("POR-30", "Relight at 50 on 1 face(s): change 8.6", render=120, render_ms=60),
        tool_case("AI-01", "AI denoise ran in 432 ms, change 4.2", render=1300, render_ms=432, model_load_ms=400),
        tool_case("AI-02", "AI 2x detail ran in 2085 ms, change 4.9", render=2400),
        tool_case("AI-03", "AI 4x detail ran in 8593 ms, change 6.5", render=9000),
        tool_case("AI-05", "Heal painted at 100: change 72.7 inside", render=130),
    ]
    return run


def debt_entry(budget: str, where: str, value: float | None, ledger: str = "BD1") -> dict:
    return {"budget": budget, "where": where, "value": value, "unit": "ms", "since": "2026-12-25", "ledger": ledger}


def as_debt(*entries: dict) -> dict:
    return {(e["budget"], e["where"]): e for e in entries}


class ToolBudgets(unittest.TestCase):
    def setUp(self) -> None:
        self.budgets = tool_budgets()

    def test_a_run_within_the_tool_budgets_passes(self) -> None:
        report = cb.check_phone(tool_run(), self.budgets)
        self.assertFalse(report.failed, report.render())

    def test_each_beauty_tool_is_judged_on_its_own_render(self) -> None:
        run = tool_run()
        run["results"][-5]["metrics"]["render_ms"] = 305
        report = cb.check_phone(run, self.budgets)
        self.assertEqual({("beauty_tool_preview", "POR-30")}, {(f.budget, f.where) for f in report.findings if not f.ok})

    def test_a_beauty_case_without_a_render_time_is_not_met(self) -> None:
        run = tool_run()
        del run["results"][-6]["metrics"]["render_ms"]
        self.assertIn("beauty_tool_preview", broken(cb.check_phone(run, self.budgets)))

    def test_the_upscales_have_their_own_budgets(self) -> None:
        run = tool_run()
        run["results"][-3]["timingsMs"]["render"] = 3100  # 2x over 3 s
        run["results"][-2]["timingsMs"]["render"] = 9900  # 4x under 10 s
        self.assertEqual({"ai_upscale_2x"}, broken(cb.check_phone(run, self.budgets)))

    def test_an_ai_tool_over_its_budget_breaks_it(self) -> None:
        run = tool_run()
        run["results"][-1]["timingsMs"]["render"] = 1600
        self.assertEqual({"ai_tool_result"}, broken(cb.check_phone(run, self.budgets)))

    def test_a_model_load_that_is_not_recorded_is_not_met(self) -> None:
        run = tool_run()
        del run["results"][-4]["metrics"]["model_load_ms"]
        self.assertEqual({"ai_model_load"}, broken(cb.check_phone(run, self.budgets)))

    def test_native_peak_is_the_highest_level_over_the_first_case(self) -> None:
        run = tool_run()
        run["results"][1]["metrics"]["memory_native_mb"] = 300 + 301  # first case is at 300
        report = cb.check_phone(run, self.budgets)
        self.assertEqual({"native_peak_over_start"}, broken(report))
        run["results"][1]["metrics"]["memory_native_mb"] = 300 + 300
        self.assertFalse(cb.check_phone(run, self.budgets).failed)

    def test_no_ai_case_is_a_problem(self) -> None:
        run = tool_run()
        run["results"] = [r for r in run["results"] if not r["id"].startswith("AI-")]
        self.assertTrue(cb.check_phone(run, self.budgets).failed)


class Debt(unittest.TestCase):
    def setUp(self) -> None:
        self.budgets = tool_budgets()

    def slow_run(self) -> dict:
        run = tool_run()
        run["results"][0] = case("CAM-01", total=1400)
        run["results"][-5]["metrics"]["render_ms"] = 305
        return run

    def test_a_break_inside_its_debt_does_not_fail_but_shows(self) -> None:
        debt = as_debt(debt_entry("plain_photo_save", "CAM-01", 1400), debt_entry("beauty_tool_preview", "POR-30", 305, "BD8"))
        report = cb.check_phone(self.slow_run(), self.budgets, debt)
        self.assertFalse(report.failed, report.render())
        self.assertIn("| debt |", report.render())
        self.assertIn("BD8", report.render())

    def test_a_break_worse_than_its_debt_fails(self) -> None:
        debt = as_debt(debt_entry("plain_photo_save", "CAM-01", 1300), debt_entry("beauty_tool_preview", "POR-30", 305))
        report = cb.check_phone(self.slow_run(), self.budgets, debt)
        self.assertEqual({"plain_photo_save"}, broken(report))
        self.assertIn("worse than its recorded debt", report.render())

    def test_a_new_break_in_another_case_fails(self) -> None:
        debt = as_debt(debt_entry("plain_photo_save", "CAM-09", 5000), debt_entry("beauty_tool_preview", "POR-30", 305))
        self.assertEqual({"plain_photo_save"}, broken(cb.check_phone(self.slow_run(), self.budgets, debt)))

    def test_not_measured_debt_fails_once_measured_over_the_budget(self) -> None:
        debt = as_debt(debt_entry("ai_model_load", "run", None, "BD9"))
        run = tool_run()
        del run["results"][-4]["metrics"]["model_load_ms"]
        self.assertFalse(cb.check_phone(run, self.budgets, debt).failed)
        run = tool_run()
        run["results"][-4]["metrics"]["model_load_ms"] = 1400
        report = cb.check_phone(run, self.budgets, debt)
        self.assertEqual({"ai_model_load"}, broken(report))

    def test_paid_and_shrunk_debt_is_pointed_out(self) -> None:
        debt = as_debt(debt_entry("plain_photo_save", "CAM-01", 2000), debt_entry("beauty_tool_preview", "POR-30", 305),
                       debt_entry("plain_photo_save", "CAM-02", 1500))
        text = cb.check_phone(self.slow_run(), self.budgets, debt).render()
        self.assertIn("can go down to it", text)

    def test_the_live_debt_has_a_date_and_a_ledger_line_for_every_entry(self) -> None:
        debt = cb.load_debt()
        self.assertIsNotNone(debt)
        for key, e in debt.items():
            self.assertTrue(str(e["ledger"]).startswith("BD"), key)
            self.assertTrue(e["since"].startswith("2026-"), key)

    def test_an_entry_without_a_ledger_line_is_refused(self) -> None:
        with tempfile.TemporaryDirectory() as d:
            data = json.loads(FIXTURE_BUDGETS.read_text())
            data["debt"] = [{"budget": "java_heap", "where": "peak", "value": 450, "since": "2026-12-25", "ledger": ""}]
            p = Path(d, "b.json")
            p.write_text(json.dumps(data))
            with self.assertRaises(ValueError):
                cb.load_debt(p)


class DebtShrinks(unittest.TestCase):
    def setUp(self) -> None:
        self.old = cb.load_budgets(FIXTURE_BUDGETS)
        self.debt = as_debt(debt_entry("plain_photo_save", "CAM-01", 1400), debt_entry("java_heap", "peak", 470))

    def test_the_first_table_seeds_the_debt(self) -> None:
        self.assertFalse(cb.check_debt_shrinks([(self.old, None)], self.old, self.debt).failed)

    def test_unchanged_lower_and_removed_entries_pass(self) -> None:
        lower = copy.deepcopy(self.debt)
        lower[("plain_photo_save", "CAM-01")]["value"] = 1200
        del lower[("java_heap", "peak")]
        self.assertFalse(cb.check_debt_shrinks([(self.old, self.debt)], self.old, lower).failed)

    def test_a_raised_entry_fails(self) -> None:
        raised = copy.deepcopy(self.debt)
        raised[("java_heap", "peak")]["value"] = 480
        self.assertTrue(cb.check_debt_shrinks([(self.old, self.debt)], self.old, raised).failed)

    def test_a_new_entry_for_an_existing_budget_fails(self) -> None:
        more = copy.deepcopy(self.debt)
        more[("plain_photo_save", "CAM-02")] = debt_entry("plain_photo_save", "CAM-02", 1100)
        self.assertTrue(cb.check_debt_shrinks([(self.old, self.debt)], self.old, more).failed)

    def test_paid_off_debt_cannot_come_back(self) -> None:
        paid = copy.deepcopy(self.debt)
        del paid[("java_heap", "peak")]
        history = [(self.old, self.debt), (self.old, paid)]
        self.assertTrue(cb.check_debt_shrinks(history, self.old, self.debt).failed)

    def test_a_new_budget_comes_with_its_debt(self) -> None:
        new = tool_budgets()
        more = copy.deepcopy(self.debt)
        more[("beauty_tool_preview", "POR-30")] = debt_entry("beauty_tool_preview", "POR-30", 305, "BD8")
        self.assertFalse(cb.check_debt_shrinks([(self.old, self.debt)], new, more).failed)

    def test_removing_the_table_fails(self) -> None:
        self.assertTrue(cb.check_debt_shrinks([(self.old, self.debt)], self.old, None).failed)


class StandardDebt(unittest.TestCase):
    def doc(self, rows: str) -> str:
        text = FIXTURE_STANDARD.read_text(encoding="utf-8")
        table = ("\n### Budget debt\n\n| Measure | Cases in debt | Worst | Ledger |\n|---|---|---|---|\n" + rows + "\n")
        anchor = "\nBudgets are tightened"
        self.assertIn(anchor, text)
        return text.replace(anchor, table + anchor, 1)

    def setUp(self) -> None:
        self.budgets = cb.load_budgets(FIXTURE_BUDGETS)
        self.debt = as_debt(debt_entry("plain_photo_save", "CAM-01", 1400), debt_entry("plain_photo_save", "CAM-02", 1200),
                            debt_entry("java_heap", "peak", 470, "BD6"))

    def test_a_matching_debt_table_passes(self) -> None:
        text = self.doc("| Plain photo, shutter to saved | 2 | 1400 ms (CAM-01) | BD1 |\n| Java heap | 1 | 470 MB (peak) | BD6 |")
        report = cb.check_doc(text, self.budgets, self.debt)
        self.assertFalse(report.failed, report.render())

    def test_a_wrong_count_or_missing_row_is_caught(self) -> None:
        text = self.doc("| Plain photo, shutter to saved | 1 | 1400 ms (CAM-01) | BD1 |\n| Java heap | 1 | 470 MB (peak) | BD6 |")
        self.assertTrue(cb.check_doc(text, self.budgets, self.debt).failed)
        text = self.doc("| Plain photo, shutter to saved | 2 | 1400 ms (CAM-01) | BD1 |")
        self.assertTrue(cb.check_doc(text, self.budgets, self.debt).failed)

    def test_no_debt_table_with_debt_is_caught(self) -> None:
        text = FIXTURE_STANDARD.read_text(encoding="utf-8")
        self.assertTrue(cb.check_doc(text, self.budgets, self.debt).failed)


if __name__ == "__main__":
    unittest.main()
