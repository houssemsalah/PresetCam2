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
            self.assertEqual(cb.main(["--phone", str(good)]), 0)
            bad_run = good_run()
            bad_run["results"][0] = case("CAM-01", total=5000)
            bad = Path(d) / "bad.json"
            bad.write_text(json.dumps(bad_run))
            self.assertEqual(cb.main(["--phone", str(bad)]), 1)


if __name__ == "__main__":
    unittest.main()
