"""Tests for compare_perf.py. Run: python3 -m unittest discover -s tools/perf -p 'test_*.py'"""
from __future__ import annotations

import contextlib
import io
import json
import statistics
import tempfile
import unittest
from pathlib import Path

import compare_perf as cp


def perf(measures: dict[str, tuple[float, float] | tuple[float, float, float]], passed: bool = True) -> dict:
    """measures: name -> (median, spread[, median_ms])."""
    out = {}
    for name, values in measures.items():
        median, spread = values[0], values[1]
        m = {"name": name, "median": median, "spread": spread, "version": "c2.v1", "machine": "cpu A, 4 cores"}
        if name.startswith("jvm."):
            m["unit"] = "ratio"
            m["median_ms"] = values[2] if len(values) > 2 else median * 100.0
        else:
            m["unit"] = "MB" if name.endswith("_mb") else "ms"
        out[name] = m
    return {"schema": cp.SCHEMA, "commit": "c", "branch": "b", "passed": passed, "measures": out}


def verdicts(current: dict, baselines: list[dict], confirm: dict | None = None, accepted=None) -> dict[str, cp.Verdict]:
    return {v.name: v for v in cp.judge(current, baselines, confirm, accepted or {})}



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

class Judge(unittest.TestCase):
    base = [perf({"jvm.merge": (2.0, 0.01, 200.0), "device.cold_start_to_preview_ms": (900.0, 0.02)}) for _ in range(3)]

    def test_same_speed_passes(self) -> None:
        v = verdicts(perf({"jvm.merge": (2.02, 0.01, 202.0), "device.cold_start_to_preview_ms": (910.0, 0.02)}), self.base)
        self.assertEqual({"ok"}, {x.status for x in v.values()})

    def test_a_merge_slower_by_more_than_eight_percent_fails(self) -> None:
        v = verdicts(perf({"jvm.merge": (2.3, 0.01, 230.0), "device.cold_start_to_preview_ms": (900.0, 0.02)}), self.base)
        self.assertEqual("slower", v["jvm.merge"].status)
        self.assertAlmostEqual(0.15, v["jvm.merge"].change, places=3)

    def test_a_second_more_app_start_fails(self) -> None:
        v = verdicts(perf({"jvm.merge": (2.0, 0.01, 200.0), "device.cold_start_to_preview_ms": (1900.0, 0.02)}), self.base)
        self.assertEqual("slower", v["device.cold_start_to_preview_ms"].status)

    def test_half_the_tolerance_warns(self) -> None:
        v = verdicts(perf({"jvm.merge": (2.1, 0.01, 210.0), "device.cold_start_to_preview_ms": (900.0, 0.02)}), self.base)
        self.assertEqual("warn", v["jvm.merge"].status)

    def test_a_large_change_below_the_absolute_floor_passes(self) -> None:
        # 20 % slower but only 2 ms: below what a runner can tell apart.
        base = [perf({"jvm.tiny": (0.10, 0.01, 10.0)})]
        v = verdicts(perf({"jvm.tiny": (0.12, 0.01, 12.0)}), base)
        self.assertEqual("ok", v["jvm.tiny"].status)

    def test_a_noisy_measure_gets_a_wider_tolerance_up_to_twice_its_start(self) -> None:
        base = [perf({"jvm.noisy": (2.0, 0.035, 200.0)}) for _ in range(3)]
        v = verdicts(perf({"jvm.noisy": (2.26, 0.035, 226.0)}), base)
        self.assertAlmostEqual(0.14, v["jvm.noisy"].tolerance)
        self.assertEqual("warn", v["jvm.noisy"].status)  # +13 %: inside 14 %, past half of it

    def test_a_measure_noisier_than_twice_its_start_fails_as_too_noisy(self) -> None:
        # 4 x 5 % = 20 % is over twice the JVM start of 8 %: not judged on a 20 % tolerance (L6).
        base = [perf({"jvm.noisy": (2.0, 0.05, 200.0)}) for _ in range(3)]
        v = verdicts(perf({"jvm.noisy": (2.0, 0.05, 200.0)}), base)
        self.assertEqual("noisy", v["jvm.noisy"].status)
        self.assertIn("too noisy", v["jvm.noisy"].note)

    def test_a_count_with_no_tolerance_is_never_too_noisy(self) -> None:
        base = [perf({"device.errors_and_crashes": (0.0, 0.5)})]
        v = verdicts(perf({"device.errors_and_crashes": (0.0, 0.5)}), base)
        self.assertEqual("ok", v["device.errors_and_crashes"].status)

    def test_a_rerun_that_is_not_slower_clears_a_one_off(self) -> None:
        current = perf({"jvm.merge": (2.3, 0.01, 230.0), "device.cold_start_to_preview_ms": (900.0, 0.02)})
        confirm = perf({"jvm.merge": (2.02, 0.01, 202.0), "device.cold_start_to_preview_ms": (900.0, 0.02)})
        v = verdicts(current, self.base, confirm)["jvm.merge"]
        self.assertEqual("warn", v.status)  # flagged, not failed
        self.assertIn("not confirmed", v.note)

    def test_a_rerun_that_is_slower_too_confirms_the_failure(self) -> None:
        current = perf({"jvm.merge": (2.3, 0.01, 230.0), "device.cold_start_to_preview_ms": (900.0, 0.02)})
        confirm = perf({"jvm.merge": (2.28, 0.01, 228.0), "device.cold_start_to_preview_ms": (900.0, 0.02)})
        self.assertEqual("slower", verdicts(current, self.base, confirm)["jvm.merge"].status)

    def test_baseline_is_the_median_of_earlier_builds(self) -> None:
        base = [perf({"jvm.merge": (m, 0.01, m * 100)}) for m in (2.0, 2.1, 5.0)]
        v = verdicts(perf({"jvm.merge": (2.1, 0.01, 210.0)}), base)
        self.assertAlmostEqual(2.1, v["jvm.merge"].baseline)

    def test_first_build_has_nothing_to_compare(self) -> None:
        v = verdicts(perf({"jvm.merge": (2.0, 0.01, 200.0)}), [])
        self.assertEqual("new", v["jvm.merge"].status)

    def test_a_measure_that_disappeared_fails(self) -> None:
        v = verdicts(perf({"jvm.merge": (2.0, 0.01, 200.0)}), self.base)
        self.assertEqual("gone", v["device.cold_start_to_preview_ms"].status)

    def test_an_accepted_slowdown_passes_up_to_its_limit(self) -> None:
        accepted = {"jvm.merge": {"id": "A1", "measure": "jvm.merge", "max_change": 0.30, "reason": "better alignment"}}
        current = perf({"jvm.merge": (2.4, 0.01, 240.0), "device.cold_start_to_preview_ms": (900.0, 0.02)})
        self.assertEqual("accepted", verdicts(current, self.base, None, accepted)["jvm.merge"].status)
        current = perf({"jvm.merge": (2.8, 0.01, 280.0), "device.cold_start_to_preview_ms": (900.0, 0.02)})
        self.assertEqual("slower", verdicts(current, self.base, None, accepted)["jvm.merge"].status)

    def test_a_measure_taken_another_way_is_not_compared(self) -> None:
        current = perf({"jvm.merge": (9.0, 0.01, 900.0), "device.cold_start_to_preview_ms": (900.0, 0.02)})
        current["measures"]["jvm.merge"]["version"] = "c3.v1"
        self.assertEqual("new", verdicts(current, self.base)["jvm.merge"].status)

    def test_memory_uses_a_megabyte_floor(self) -> None:
        base = [perf({"device.java_heap_peak_mb": (200.0, 0.01)})]
        self.assertEqual("ok", verdicts(perf({"device.java_heap_peak_mb": (208.0, 0.01)}), base)["device.java_heap_peak_mb"].status)
        self.assertEqual("slower", verdicts(perf({"device.java_heap_peak_mb": (260.0, 0.01)}), base)["device.java_heap_peak_mb"].status)


class SameMachine(unittest.TestCase):
    """The base build run on the same machine decides, whatever the earlier builds on other machines say."""

    fast_machine_history = [perf({"jvm.merge": (2.0, 0.01, 200.0)}) for _ in range(3)]

    @staticmethod
    def run_ab(head1: float, head2: float, base1: float, base2: float, history=None, accepted=None) -> cp.Verdict:
        def one(v: float) -> dict:
            return perf({"jvm.merge": (v, 0.01, v * 100.0)})
        base = one(base1)
        base["commit"] = "a" * 40
        out = cp.judge(one(head1), history or [], one(head2), accepted or {}, base, one(base2))
        return {v.name: v for v in out}["jvm.merge"]

    def test_a_slower_machine_does_not_fail_unchanged_code(self) -> None:
        # Earlier builds ran on a faster machine (2.0); this machine runs both builds at 3.1.
        v = self.run_ab(3.1, 3.12, 3.1, 3.08, history=self.fast_machine_history)
        self.assertEqual("ok", v.status)
        self.assertIn("same machine as build aaaaaaa", v.note)

    def test_a_faster_machine_does_not_hide_a_slowdown(self) -> None:
        # This machine is fast (1.4 for the base), and the new build is 20 % slower on it.
        v = self.run_ab(1.68, 1.70, 1.4, 1.41, history=self.fast_machine_history)
        self.assertEqual("slower", v.status)
        self.assertIn("confirmed", v.note)

    def test_both_rounds_must_be_slower(self) -> None:
        v = self.run_ab(2.4, 2.02, 2.0, 2.0)
        self.assertNotEqual("slower", v.status)
        self.assertIn("not confirmed", v.note)

    def test_an_accepted_slowdown_passes_on_the_same_machine(self) -> None:
        accepted = {"jvm.merge": {"id": "a1", "measure": "jvm.merge", "max_change": 0.3, "reason": "better quality"}}
        self.assertEqual("accepted", self.run_ab(2.4, 2.42, 2.0, 2.0, accepted=accepted).status)

    def test_a_base_without_the_measure_falls_back_to_earlier_builds(self) -> None:
        base = perf({"jvm.other": (1.0, 0.01, 100.0)})
        cur = perf({"jvm.merge": (2.3, 0.01, 230.0), "jvm.other": (1.0, 0.01, 100.0)})
        out = {v.name: v for v in cp.judge(cur, self.fast_machine_history, cur, {}, base, base)}
        self.assertEqual("slower", out["jvm.merge"].status)
        self.assertIn("compared with earlier builds", out["jvm.merge"].note)

    def test_a_base_measured_another_way_is_not_compared(self) -> None:
        base = perf({"jvm.merge": (1.0, 0.01, 100.0)})
        base["measures"]["jvm.merge"]["version"] = "c1.v1"
        cur = perf({"jvm.merge": (2.02, 0.01, 202.0)})
        out = {v.name: v for v in cp.judge(cur, self.fast_machine_history, cur, {}, base, base)}
        self.assertEqual("ok", out["jvm.merge"].status)


class SameMachineUsesMilliseconds(Quiet):
    """On one machine a JVM measure is judged on its milliseconds, not on the calibration ratio."""

    @staticmethod
    def sample(ratio: float, ms: list[float]) -> dict:
        p = perf({"jvm.develop": (ratio, 0.01, statistics.median(ms))})
        p["measures"]["jvm.develop"]["ms"] = ms
        return p

    STEADY = [1435.0, 1440.0, 1432.0, 1438.0, 1441.0, 1436.0, 1439.0, 1434.0, 1437.0]

    def judge(self, heads: list[dict], bases: list[dict]) -> cp.Verdict:
        bases[0]["commit"] = "e" * 40
        return {v.name: v for v in cp.judge(heads[0], [], heads[1], {}, bases[0], bases[1])}["jvm.develop"]

    def test_a_calibration_that_moved_does_not_fail_unchanged_code(self) -> None:
        # Dec 29: same 1435 ms in every round, but one round's calibration ran 23 % slower.
        v = self.judge([self.sample(13.0, self.STEADY), self.sample(13.0, self.STEADY)],
                       [self.sample(13.0, self.STEADY), self.sample(10.6, self.STEADY)])
        self.assertEqual("ok", v.status)
        self.assertAlmostEqual(0.0, v.change, places=3)

    def test_a_real_slowdown_in_milliseconds_still_fails(self) -> None:
        slow = [x * 1.12 for x in self.STEADY]
        v = self.judge([self.sample(13.0, slow), self.sample(13.0, slow)],
                       [self.sample(13.0, self.STEADY), self.sample(13.0, self.STEADY)])
        self.assertEqual("slower", v.status)
        self.assertGreater(v.change, 0.11)

    def test_the_spread_is_the_milliseconds_spread(self) -> None:
        v = self.judge([self.sample(13.0, self.STEADY), self.sample(13.0, self.STEADY)],
                       [self.sample(13.0, self.STEADY), self.sample(13.0, self.STEADY)])
        self.assertEqual(0.08, v.tolerance)  # steady: the start tolerance, not widened


class NoiseOfTheMedians(Quiet):
    """On one machine the tolerance follows the uncertainty of the compared medians (spread and number
    of samples) and the gap between the base's own rounds, not the spread of single samples."""

    # Dec 29, run 52415359195, cold start to preview: unchanged app, 5 cold starts per round.
    BASE1 = [3307.0, 3741.0, 3823.0, 3477.0, 3398.0]
    THIS1 = [3531.0, 3355.0, 3643.0, 3657.0, 3249.0]
    THIS2 = [3215.0, 3487.0, 3681.0, 3549.0, 3797.0]
    BASE2 = [3452.0, 3390.0, 3707.0, 3882.0, 3690.0]

    @staticmethod
    def round(samples: list[float], commit: str = "c") -> dict:
        s = sorted(samples)
        med = statistics.median(s)
        m = {"name": "device.cold_start_to_preview_ms", "version": "d2", "unit": "ms", "median": med,
             "spread": (s[(len(s) * 3) // 4] - s[len(s) // 4]) / med, "samples": samples, "machine": "cpu A, 4 cores"}
        return {"schema": cp.SCHEMA, "commit": commit, "branch": "b", "passed": True,
                "measures": {"device.cold_start_to_preview_ms": m}}

    def judge(self, this1: list[float], this2: list[float], base1: list[float], base2: list[float]) -> cp.Verdict:
        out = cp.judge(self.round(this1), [], self.round(this2), {}, self.round(base1, "e" * 40), self.round(base2))
        return {v.name: v for v in out}["device.cold_start_to_preview_ms"]

    def test_the_real_unchanged_run_is_judged_not_too_noisy(self) -> None:
        v = self.judge(self.THIS1, self.THIS2, self.BASE1, self.BASE2)
        self.assertEqual("ok", v.status)  # 4x the single-sample spread (30 %) called it too noisy
        self.assertLessEqual(v.tolerance, 0.30)
        self.assertIn("noise of the medians", v.note)

    def test_one_second_more_at_start_is_caught(self) -> None:
        slow1, slow2 = [x + 1000 for x in self.THIS1], [x + 1000 for x in self.THIS2]
        self.assertEqual("slower", self.judge(slow1, slow2, self.BASE1, self.BASE2).status)

    def test_more_samples_narrow_the_tolerance(self) -> None:
        few = self.judge(self.THIS1, self.THIS2, self.BASE1, self.BASE2).tolerance
        many = self.judge(self.THIS1 * 2, self.THIS2 * 2, self.BASE1 * 2, self.BASE2 * 2).tolerance
        self.assertLess(many, few)

    def test_few_scattered_samples_are_too_noisy(self) -> None:
        wild = [2000.0, 3500.0, 5000.0]
        self.assertEqual("noisy", self.judge(wild, wild, wild, wild).status)

    def test_base_rounds_that_disagree_widen_it(self) -> None:
        steady = [3500.0, 3510.0, 3490.0, 3505.0, 3495.0]
        v = self.judge(steady, steady, steady, [x * 1.06 for x in steady])
        self.assertGreaterEqual(v.tolerance, 0.11)  # twice the 6 % gap between the base's rounds


class NoisyButBounded(Quiet):
    """L12 (supervisor, Dec 29): too noisy fails only when the upper bound of the slowdown passes the
    start tolerance. Hub run 52479815859 (1c790f5 against afe83d4) failed two measures as too noisy that
    were faster in both rounds; these are its own samples, from the perf-jvm and perf-device logs."""

    SR = {  # jvm.super_resolution_2x, ms of the 9 timed runs: a busy machine gives a 160 and a 180-200 mode
        "base1": [202.29319, 162.0058, 161.60504, 162.38421, 161.83156, 161.32472, 161.29257, 161.53253, 161.16345],
        "this1": [160.18065, 159.60517, 167.43288, 159.61041, 160.65407, 167.8018, 159.80416, 159.93585, 165.66791],
        "this2": [208.86401, 161.97167, 161.86474, 191.67605, 161.68823, 162.43896, 181.21381, 163.129, 160.68234],
        "base2": [191.83518, 191.79241, 180.43238, 159.70757, 159.65068, 184.25099, 159.70744, 160.69892, 180.51198],
    }
    SLIDER = {  # device.slider_render_ms, 15 steps a round: the base's first round ran 4x slower than its second
        "base1": [1572.31, 1570.86, 1579.58, 1622.57, 1589.50, 1596.09, 2064.92, 1621.19, 1587.33, 1612.26, 1595.23,
                  1628.34, 1605.13, 1632.16, 1585.78],
        "this1": [357.15, 356.10, 335.64, 350.79, 345.51, 343.54, 341.52, 399.73, 392.51, 355.06, 375.57, 386.50,
                  379.81, 383.46, 363.22],
        "this2": [374.51, 355.95, 351.03, 348.76, 360.65, 351.40, 341.97, 379.01, 359.18, 346.07, 406.91, 409.47,
                  363.80, 374.99, 363.76],
        "base2": [361.02, 391.96, 375.29, 365.14, 353.16, 346.83, 372.48, 359.58, 380.28, 377.73, 391.07, 351.95,
                  382.93, 411.26, 358.08],
    }

    @staticmethod
    def round(name: str, values: list[float], commit: str = "c") -> dict:
        s = sorted(values)
        med = statistics.median(s)
        spread = (s[(len(s) * 3) // 4] - s[len(s) // 4]) / med
        if name.startswith("jvm."):
            m = {"name": name, "version": "c2.v1", "unit": "ratio", "median": med / 100.0, "median_ms": med,
                 "spread": spread, "ms": values, "machine": "cpu A, 4 cores"}
        else:
            m = {"name": name, "version": "d2", "unit": "ms", "median": med, "spread": spread, "samples": values,
                 "machine": "cpu A, 4 cores"}
        return {"schema": cp.SCHEMA, "commit": commit, "branch": "b", "passed": True, "measures": {name: m}}

    def rounds(self, name: str, data: dict[str, list[float]], slower: float = 1.0) -> list[dict]:
        return [self.round(name, [x * slower for x in data["this1"]]), self.round(name, [x * slower for x in data["this2"]]),
                self.round(name, data["base1"], "e" * 40), self.round(name, data["base2"])]

    def judge(self, name: str, data: dict[str, list[float]], slower: float = 1.0) -> cp.Verdict:
        this1, this2, base1, base2 = self.rounds(name, data, slower)
        return {v.name: v for v in cp.judge(this1, [], this2, {}, base1, base2)}[name]

    def test_the_two_faster_measures_of_run_52479815859_pass(self) -> None:
        for name, data in (("jvm.super_resolution_2x", self.SR), ("device.slider_render_ms", self.SLIDER)):
            v = self.judge(name, data)
            self.assertEqual("ok", v.status, f"{name}: {v.note}")
            self.assertIn("over twice its start tolerance", v.note)  # still named noisy in the report
            self.assertIn("slower by at most", v.note)

    def test_their_bounds_are_the_ones_measured(self) -> None:
        # Super resolution: worst pair +6.2 % (the second, against a base round in its slow mode), under 8 %.
        sr = cp.shift_upper(self.SR["this2"], self.SR["base2"]) / statistics.median(self.SR["base2"])
        self.assertAlmostEqual(0.062, sr, places=3)
        # Slider: worst pair +1.5 %, under 15 %; the pair against the slow base round is -77 % and cannot clear it.
        sl = cp.shift_upper(self.SLIDER["this2"], self.SLIDER["base2"]) / statistics.median(self.SLIDER["base2"])
        self.assertAlmostEqual(0.015, sl, places=3)

    def test_a_real_slowdown_on_the_same_noisy_runs_still_fails(self) -> None:
        # 10 % slower than the run's own samples: past super resolution's 8 %, so it may not clear.
        v = self.judge("jvm.super_resolution_2x", self.SR, slower=1.10)
        self.assertIn(v.status, ("slower", "noisy"), v.note)
        # The slider's start tolerance is 15 %: 20 % slower than its real runs fails too.
        v = self.judge("device.slider_render_ms", self.SLIDER, slower=1.20)
        self.assertIn(v.status, ("slower", "noisy"), v.note)

    def test_a_slow_round_of_this_build_is_never_cleared_by_a_slow_base_round(self) -> None:
        # The base's slow first round must not hide this build's slow second round: each pair is bounded.
        data = dict(self.SLIDER, this2=[x * 1.4 for x in self.SLIDER["this2"]])
        self.assertIn(self.judge("device.slider_render_ms", data).status, ("slower", "noisy"))

    def test_a_base_whose_rounds_disagree_is_flagged(self) -> None:
        sr, sl = self.judge("jvm.super_resolution_2x", self.SR), self.judge("device.slider_render_ms", self.SLIDER)
        self.assertGreater(sl.base_gap, 1.2)  # 1596 against 372 ms
        self.assertGreater(sr.base_gap, 0.08)  # 161.6 against 180.4 ms, over its 8 %
        self.assertIsNone(NoiseOfTheMedians().judge(*([NoiseOfTheMedians.THIS1] * 4)).base_gap)
        with tempfile.TemporaryDirectory() as d:
            paths = []
            for i, data in enumerate(self.rounds("device.slider_render_ms", self.SLIDER)):
                f = Path(d, f"{i}.json")
                f.write_text(json.dumps(data))
                paths.append(f)
            out = io.StringIO()
            with contextlib.redirect_stdout(out):
                code = cp.compare(paths[0], None, paths[1], None, None, None, False, base_path=paths[2],
                                  base_confirm_path=paths[3])
            self.assertEqual(0, code)
            self.assertIn("::warning title=Benchmark base unsteady::device.slider_render_ms", out.getvalue())
            self.assertNotIn("::error", out.getvalue())

    def test_too_few_runs_give_no_bound(self) -> None:
        self.assertEqual(float("inf"), cp.shift_upper([1.0, 2.0, 3.0], [1.0, 2.0, 3.0]))
        self.assertIsNone(cp.shift_upper([1.0, 2.0], [1.0, 2.0, 3.0]))

    def test_the_rank_law_is_exact(self) -> None:
        import itertools
        for m, n in ((3, 4), (5, 5), (4, 6)):
            brute = [0] * (m * n + 1)
            for first in itertools.combinations(range(m + n), m):
                taken = set(first)
                brute[sum(sum(1 for b in range(a) if b not in taken) for a in first)] += 1
            self.assertEqual(brute, cp._mann_whitney_counts(m, n))
        self.assertEqual(2, cp._upper_rank_cut(5, 5, 0.025))  # P(U <= 2) = 4/252, P(U <= 3) = 7/252

    def test_the_fallback_is_one_sided_too(self) -> None:
        # Earlier builds only (no base): noisy, but 30 % faster with 4 x 5 % noise is at most -10 %.
        base = [perf({"jvm.noisy": (2.0, 0.05, 200.0)}) for _ in range(3)]
        v = verdicts(perf({"jvm.noisy": (1.4, 0.05, 140.0)}), base)
        self.assertEqual("ok", v["jvm.noisy"].status, v["jvm.noisy"].note)


class NoisyAsksForAThirdPair(Quiet):
    """L12 follow-up: run 52555312182 (4a0af40 against 41f7794) failed plain_shutter_to_saved as too
    noisy, bound +23.4 %, from one fast base round: base 4219 and 3381 ms, this build 3940 and 3953 ms.
    Two pairs that are not cleared now ask for a third; with three, two must clear. These are the
    run's own samples, from its perf-device log."""

    SHUTTER = {
        "this1": [4288.0, 3930.0, 4022.0, 3795.0, 3940.0],
        "this2": [4171.0, 3953.0, 3851.0, 4027.0, 3820.0],
        "base1": [4060.0, 3761.0, 4219.0, 4765.0, 4255.0],
        "base2": [3934.0, 3823.0, 3356.0, 3323.0, 3381.0],
    }
    NAME = "device.plain_shutter_to_saved_ms"

    def judge(self, data: dict[str, list[float]], third: tuple[list[float], list[float]] | None = None) -> cp.Verdict:
        r = NoisyButBounded.round
        args = [r(self.NAME, data["this1"]), [], r(self.NAME, data["this2"]), {},
                r(self.NAME, data["base1"], "e" * 40), r(self.NAME, data["base2"])]
        if third is not None:
            args += [r(self.NAME, third[0]), r(self.NAME, third[1])]
        return {v.name: v for v in cp.judge(*args)}[self.NAME]

    def test_two_pairs_not_cleared_ask_for_a_third(self) -> None:
        v = self.judge(self.SHUTTER)
        self.assertEqual("noisy", v.status, v.note)
        self.assertTrue(v.undecided)
        self.assertIn("a third pair decides", v.note)

    def test_needs_third_lists_it(self) -> None:
        with tempfile.TemporaryDirectory() as d:
            paths = []
            for key in ("this1", "this2", "base1", "base2"):
                f = Path(d, key + ".json")
                f.write_text(json.dumps(NoisyButBounded.round(self.NAME, self.SHUTTER[key])))
                paths.append(f)
            out = io.StringIO()
            with contextlib.redirect_stdout(out):
                cp.needs_third(paths, release=False)
            self.assertEqual(self.NAME, out.getvalue().strip())

    def test_a_third_pair_at_the_usual_level_clears_it(self) -> None:
        # The base back near its first round, this build as steady as in its own two rounds.
        third = ([3990.0, 3870.0, 4105.0, 3925.0, 3960.0], [4110.0, 3980.0, 4240.0, 4020.0, 4150.0])
        v = self.judge(self.SHUTTER, third)
        self.assertNotIn(v.status, ("slower", "noisy"), v.note)
        self.assertFalse(v.undecided)
        self.assertIn("in 2 of 3 pairs", v.note)

    def test_two_slow_pairs_of_three_still_fail(self) -> None:
        # This build 25 % slower in its second and third rounds: the middle bound is over 15 %.
        slow = dict(self.SHUTTER, this2=[x * 1.25 for x in self.SHUTTER["this2"]])
        third = ([x * 1.25 for x in self.SHUTTER["this1"]], self.SHUTTER["base1"])
        v = self.judge(slow, third)
        self.assertIn(v.status, ("slower", "noisy"), v.note)
        self.assertFalse(v.undecided)

    def test_one_slow_round_of_three_is_not_a_slowdown_but_two_pairs_never_clear_it(self) -> None:
        # Two pairs: a slow round of this build is never cleared by them alone (the L12 guard holds).
        slow = dict(self.SHUTTER, this2=[x * 1.4 for x in self.SHUTTER["this2"]])
        self.assertEqual("noisy", self.judge(slow).status)


class ThirdPairAndRelease(Quiet):
    """L9: a third pair decides when the first two disagree; the last release has a fixed limit."""

    @staticmethod
    def one(v: float) -> dict:
        return perf({"jvm.merge": (v, 0.01, v * 100.0)})

    def run3(self, heads: list[float], bases: list[float], release: bool = False) -> cp.Verdict:
        h, b = [self.one(v) for v in heads], [self.one(v) for v in bases]
        b[0]["commit"] = "e" * 40
        third = (h[2], b[2]) if len(heads) > 2 else (None, None)
        out = cp.judge(h[0], [], h[1], {}, b[0], b[1], third[0], third[1], release)
        return {v.name: v for v in out}["jvm.merge"]

    def test_two_pairs_that_disagree_are_undecided(self) -> None:
        v = self.run3([2.4, 2.02], [2.0, 2.0])
        self.assertTrue(v.undecided)
        self.assertNotEqual("slower", v.status)

    def test_the_third_pair_confirms_a_slowdown(self) -> None:
        v = self.run3([2.4, 2.02, 2.4], [2.0, 2.0, 2.0])
        self.assertEqual("slower", v.status)
        self.assertIn("2 of 3 pairs over", v.note)
        self.assertFalse(v.undecided)

    def test_the_third_pair_clears_a_noisy_round(self) -> None:
        v = self.run3([2.4, 2.02, 2.01], [2.0, 2.0, 2.0])
        self.assertNotEqual("slower", v.status)

    def test_the_release_limit_does_not_widen_with_spread(self) -> None:
        def noisy(v: float) -> dict:
            return perf({"jvm.merge": (v, 0.03, v * 100.0)})  # 4 x 3 % = 12 %: under twice 8 %
        h, b = [noisy(2.2), noisy(2.2)], [noisy(2.0), noisy(2.0)]
        step = {v.name: v for v in cp.judge(h[0], [], h[1], {}, b[0], b[1])}["jvm.merge"]
        rel = {v.name: v for v in cp.judge(h[0], [], h[1], {}, b[0], b[1], release=True)}["jvm.merge"]
        self.assertNotEqual("slower", step.status)  # +10 % inside the widened 12 %
        self.assertEqual("slower", rel.status)  # but over the cumulative 8 % against the release
        self.assertIn("the last release", rel.note)

    def test_needs_third_names_only_the_undecided_measures(self) -> None:
        with tempfile.TemporaryDirectory() as d:
            files = []
            for i, data in enumerate([perf({"jvm.a": (2.4, 0.01), "jvm.b": (2.4, 0.01)}),
                                      perf({"jvm.a": (2.02, 0.01), "jvm.b": (2.4, 0.01)}),
                                      perf({"jvm.a": (2.0, 0.01), "jvm.b": (2.0, 0.01)}),
                                      perf({"jvm.a": (2.0, 0.01), "jvm.b": (2.0, 0.01)})]):
                f = Path(d, f"{i}.json")
                f.write_text(json.dumps(data))
                files.append(str(f))
            out = io.StringIO()
            with contextlib.redirect_stdout(out):
                self.assertEqual(0, cp.main(["needs-third", *files]))
            self.assertEqual(["jvm.a"], out.getvalue().split())

    def test_a_build_to_publish_fails_without_the_base(self) -> None:
        with tempfile.TemporaryDirectory() as d:
            cur = Path(d, "perf.json")
            cur.write_text(json.dumps(perf({"jvm.merge": (2.0, 0.01)}, passed=False)))
            with contextlib.redirect_stdout(io.StringIO()):
                self.assertEqual(0, cp.compare(cur, None, None, None, None, None, False))
                self.assertEqual(1, cp.compare(cur, None, None, None, None, None, False, require_base=True))

    def test_a_noisy_measure_fails_the_build(self) -> None:
        with tempfile.TemporaryDirectory() as d:
            cur, hist = Path(d, "perf.json"), Path(d, "hist")
            hist.mkdir()
            cur.write_text(json.dumps(perf({"jvm.merge": (2.0, 0.06)}, passed=False)))
            Path(hist, "00-x.json").write_text(json.dumps(perf({"jvm.merge": (2.0, 0.06)})))
            out = io.StringIO()
            with contextlib.redirect_stdout(out):
                self.assertEqual(1, cp.compare(cur, hist, None, None, None, None, False))
            self.assertIn("too noisy", out.getvalue())


class OtherMachines(unittest.TestCase):
    """Without the base, only earlier builds on the same kind of machine count."""

    def test_history_from_another_machine_is_not_compared(self) -> None:
        history = [perf({"jvm.develop": (13.1, 0.01)}) for _ in range(3)]
        for h in history:
            h["measures"]["jvm.develop"]["machine"] = "cpu B, 4 cores"
        out = {v.name: v for v in cp.judge(perf({"jvm.develop": (20.1, 0.01)}), history, None, {})}
        self.assertEqual("unmatched", out["jvm.develop"].status)
        self.assertIn("only the CI ceilings apply", out["jvm.develop"].note)

    def test_only_the_same_machine_counts(self) -> None:
        other = perf({"jvm.develop": (13.1, 0.01)})
        other["measures"]["jvm.develop"]["machine"] = "cpu B, 4 cores"
        same = [perf({"jvm.develop": (20.0, 0.01)}) for _ in range(2)]
        cur = perf({"jvm.develop": (20.1, 0.01)})
        out = {v.name: v for v in cp.judge(cur, [other, *same], cur, {})}
        self.assertEqual("ok", out["jvm.develop"].status)
        self.assertAlmostEqual(20.0, out["jvm.develop"].baseline)

    def test_history_without_a_machine_is_not_compared(self) -> None:
        old = perf({"jvm.develop": (20.0, 0.01)})
        del old["measures"]["jvm.develop"]["machine"]
        out = {v.name: v for v in cp.judge(perf({"jvm.develop": (20.1, 0.01)}), [old], None, {})}
        self.assertEqual("unmatched", out["jvm.develop"].status)

    def test_unmatched_does_not_fail_the_build(self) -> None:
        with tempfile.TemporaryDirectory() as d:
            cur, hist = Path(d, "perf.json"), Path(d, "hist")
            hist.mkdir()
            cur.write_text(json.dumps(perf({"jvm.develop": (20.1, 0.01)}, passed=False)))
            old = perf({"jvm.develop": (13.1, 0.01)})
            old["measures"]["jvm.develop"]["machine"] = "cpu B, 4 cores"
            Path(hist, "00-x.json").write_text(json.dumps(old))
            with contextlib.redirect_stdout(io.StringIO()):
                self.assertEqual(0, cp.compare(cur, hist, None, None, None, None, False))


class Files(Quiet):
    def setUp(self) -> None:
        super().setUp()
        self.tmp = tempfile.TemporaryDirectory()
        self.dir = Path(self.tmp.name)

    def tearDown(self) -> None:
        self.tmp.cleanup()
        super().tearDown()

    def write(self, name: str, data: dict) -> Path:
        p = self.dir / name
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(json.dumps(data))
        return p

    def test_only_accepted_entries_added_in_this_push_count(self) -> None:
        old = self.write("old.json", {"accepted": [{"id": "A1", "measure": "jvm.merge", "max_change": 0.3, "reason": "x"}]})
        new = self.write("new.json", {"accepted": [{"id": "A1", "measure": "jvm.merge", "max_change": 0.3, "reason": "x"},
                                                   {"id": "A2", "measure": "jvm.develop", "max_change": 0.2, "reason": "y"}]})
        self.assertEqual({"jvm.develop"}, set(cp._accepted(new, old)))

    def test_builds_that_failed_are_never_a_baseline(self) -> None:
        self.write("b/1.json", perf({"jvm.merge": (9.0, 0.01, 900.0)}, passed=False))
        self.write("b/2.json", perf({"jvm.merge": (2.0, 0.01, 200.0)}))
        self.assertEqual(1, len(cp._load_baselines(self.dir / "b")))

    def test_compare_marks_a_passing_build_and_not_a_failing_one(self) -> None:
        self.write("b/1.json", perf({"jvm.merge": (2.0, 0.01, 200.0)}))
        good = self.write("good.json", perf({"jvm.merge": (2.0, 0.01, 200.0)}, passed=False))
        bad = self.write("bad.json", perf({"jvm.merge": (3.0, 0.01, 300.0)}, passed=False))
        self.assertEqual(0, cp.compare(good, self.dir / "b", None, None, None, None, True))
        self.assertTrue(json.loads(good.read_text())["passed"])
        self.assertEqual(1, cp.compare(bad, self.dir / "b", None, None, None, None, True))
        self.assertFalse(json.loads(bad.read_text())["passed"])

    def test_collect_merges_and_refuses_duplicates(self) -> None:
        self.write("r/jvm.a.json", {"name": "jvm.a", "median": 1.0, "spread": 0.0})
        self.write("r/device.b.json", {"name": "device.b", "median": 900.0, "spread": 0.0})
        out = self.dir / "perf.json"
        self.assertEqual(0, cp.collect([self.dir / "r"], out, "c", "b"))
        self.assertEqual({"jvm.a", "device.b"}, set(json.loads(out.read_text())["measures"]))
        self.assertFalse(json.loads(out.read_text())["passed"])
        self.write("r2/jvm.a.json", {"name": "jvm.a", "median": 1.0, "spread": 0.0})
        self.assertEqual(1, cp.collect([self.dir / "r", self.dir / "r2"], out, "c", "b"))

    def test_collect_with_no_results_fails(self) -> None:
        self.assertEqual(1, cp.collect([self.dir / "nothing"], self.dir / "perf.json", "c", "b"))




class Machine(Quiet):
    def test_collect_records_the_machine_of_each_half(self) -> None:
        with tempfile.TemporaryDirectory() as d:
            jvm, dev = Path(d, "jvm", "round1"), Path(d, "device", "round1")
            jvm.mkdir(parents=True)
            dev.mkdir(parents=True)
            Path(d, "jvm", "machine.txt").write_text("Machine: AMD EPYC 7763, 4 cores\n")
            (jvm / "jvm.merge.json").write_text(json.dumps({"name": "jvm.merge", "median": 2.0, "version": "c3.v1"}))
            (dev / "device.x_ms.json").write_text(json.dumps({"name": "device.x_ms", "median": 9.0, "version": "d2"}))
            out = Path(d, "perf.json")
            self.assertEqual(0, cp.collect([jvm, dev], out, "c", "b"))
            m = json.loads(out.read_text())["measures"]
            self.assertEqual("AMD EPYC 7763, 4 cores", m["jvm.merge"]["machine"])
            self.assertNotIn("machine", m["device.x_ms"])


class Newest(Quiet):
    def test_prints_the_newest_passed_commit(self) -> None:
        with tempfile.TemporaryDirectory() as d:
            for i, (commit, passed) in enumerate([("b" * 40, False), ("c" * 40, True), ("d" * 40, True)]):
                data = perf({"jvm.merge": (2.0, 0.01)}, passed=passed)
                data["commit"] = commit
                Path(d, f"{i:02d}-x.json").write_text(json.dumps(data))
            out = io.StringIO()
            with contextlib.redirect_stdout(out):
                self.assertEqual(0, cp.main(["newest", d]))
            self.assertEqual("c" * 40, out.getvalue().strip())

    def test_prints_nothing_without_a_usable_result(self) -> None:
        with tempfile.TemporaryDirectory() as d:
            data = perf({"jvm.merge": (2.0, 0.01)})
            data["commit"] = "local"
            Path(d, "00-x.json").write_text(json.dumps(data))
            out = io.StringIO()
            with contextlib.redirect_stdout(out):
                self.assertEqual(0, cp.main(["newest", d]))
            self.assertEqual("", out.getvalue())


if __name__ == "__main__":
    unittest.main()
