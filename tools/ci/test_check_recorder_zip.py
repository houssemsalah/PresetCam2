"""The recorder zip checker passes a good export and fails each kind of wrong one."""
import io
import json
import os
import sys
import tempfile
import unittest
import zipfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import check_recorder_zip as checker  # noqa: E402

A = "0.0.1-recorder-check-a (9001)"
B = "0.0.2-recorder-check-b (9002)"
JAVA = ("# Crash (Java/Kotlin) on thread \"main\"\nScreen: debug-faults\njava.lang.RuntimeException: Unable to start activity\n"
        "Caused by: java.lang.IllegalStateException: Recorder check: forced crash while saving [path] at [place]\n"
        "\tat com.presetcam.diagnostics.recorder.DebugFaultsActivity.onCreate(DebugFaultsActivity.kt:31)\n"
        "## Last 12 actions (oldest first; uptime in s)\n")
NATIVE = "# Native crash\nSignal: SIGSEGV (11)\n## Tombstone\nsignal 11 (SIGSEGV)\n## Last 9 actions (oldest first; uptime in s)\n"
FREEZE = ("# Freeze\nMain thread blocked for 4.0 s (8 stack samples, every 0.5 s)\n"
          "\tat com.presetcam.diagnostics.recorder.DebugFaultsActivity.onCreate(DebugFaultsActivity.kt:36)\n")


def good():
    files = {
        "index.md": "# Lumora diagnostics",
        "index.json": json.dumps({"versions": [{"folder": B}, {"folder": A}]}),
        "device.txt": "Google sdk_gphone64_x86_64",
        f"{A}/crashes/20261229-010000_java_pid100_.txt": JAVA,
        f"{A}/native/20261229-010100_crash_native_pid200_.txt": NATIVE,
        f"{A}/freezes/20261229-010200_freeze_pid300_1_4.0s.txt": FREEZE,
        f"{A}/exits.csv": "pid,when\n",
        f"{A}/log.txt": "=== App start: Lumora 0.0.1-recorder-check-a (9001, debug) ===\n",
        f"{B}/crashes/20261229-010400_java_pid400_.txt": JAVA,
        f"{B}/exits.csv": "pid,when\n",
        f"{B}/log.txt": "=== App start: Lumora 0.0.2-recorder-check-b (9002, debug) ===\n",
    }
    return files


def write(files):
    fd, path = tempfile.mkstemp(suffix=".zip")
    os.close(fd)
    with zipfile.ZipFile(path, "w") as z:
        for name, text in files.items():
            z.writestr(name, text)
    return path


class CheckRecorderZip(unittest.TestCase):
    def problems(self, files, **pids):
        return self.result(files, **pids)[0]

    def result(self, files, **pids):
        path = write(files)
        try:
            return checker.check(path, A, B, **pids)
        finally:
            os.remove(path)

    def test_a_good_export_passes(self):
        self.assertEqual([], self.problems(good()))

    def test_a_crash_under_the_wrong_version_fails(self):
        f = good()
        f[f"{B}/crashes/20261229-010000_java_pid100_.txt"] = f.pop(f"{A}/crashes/20261229-010000_java_pid100_.txt")
        self.assertTrue(any(A in p and "Java crash" in p for p in self.problems(f)))

    def test_a_native_crash_filed_under_the_newer_version_fails(self):
        f = good()
        f[f"{B}/native/x.txt"] = f.pop(f"{A}/native/20261229-010100_crash_native_pid200_.txt")
        p = self.problems(f)
        self.assertTrue(any("native" in x for x in p), p)

    def test_a_freeze_still_marked_ongoing_does_not_count(self):
        f = good()
        f[f"{A}/freezes/20261229-010200_freeze_pid300_1_ongoing.txt"] = f.pop(f"{A}/freezes/20261229-010200_freeze_pid300_1_4.0s.txt")
        self.assertTrue(any("ended freeze" in x for x in self.problems(f)))

    def test_a_photo_path_anywhere_fails_even_inside_a_selftest_zip(self):
        f = good()
        inner = io.BytesIO()
        with zipfile.ZipFile(inner, "w") as z:
            z.writestr("diagnostics.txt", "saved /storage/emulated/0/DCIM/Camera/PRIVATE_0001.jpg")
        path = write(f)
        with zipfile.ZipFile(path, "a") as z:
            z.writestr(f"{A}/selftests/run1.zip", inner.getvalue())
        try:
            p = checker.check(path, A, B)[0]
        finally:
            os.remove(path)
        self.assertTrue(any("private text" in x and "selftests/run1.zip!/" in x for x in p), p)

    def test_versions_out_of_order_fail(self):
        f = good()
        f["index.json"] = json.dumps({"versions": [{"folder": A}, {"folder": B}]})
        self.assertTrue(any("newest first" in x for x in self.problems(f)))

    def test_a_crash_record_without_its_actions_fails(self):
        f = good()
        f[f"{A}/crashes/20261229-010000_java_pid100_.txt"] = JAVA.replace("actions (oldest first", "nothing")
        self.assertTrue(any("actions" in x for x in self.problems(f)))

    def test_a_real_start_freeze_and_native_crash_pass_as_notes_when_the_pids_are_known(self):
        f = good()
        f[f"{A}/freezes/20261229-005900_freeze_pid90_1_3.1s.txt"] = "# Freeze\nMain thread blocked for 3.1 s\n\tat com.presetcam.MainActivity.onCreate(MainActivity.kt:150)\n"
        f[f"{A}/native/20261229-005800_crash_native_pid91_.txt"] = NATIVE.replace("SIGSEGV", "SIGABRT")
        f[f"{B}/freezes/20261229-010500_freeze_pid400_1_2.2s.txt"] = "# Freeze\nMain thread blocked for 2.2 s\n"
        problems, _, notes = self.result(f, native_pid=200, freeze_pid=300)
        self.assertEqual([], problems)
        self.assertEqual(3, len(notes), notes)
        self.assertTrue(any("MainActivity.onCreate" in n for n in notes), notes)

    def test_without_the_pids_an_extra_freeze_still_fails(self):
        f = good()
        f[f"{A}/freezes/20261229-005900_freeze_pid90_1_3.1s.txt"] = "# Freeze\nMain thread blocked for 3.1 s\n"
        self.assertTrue(any("ended freeze" in x for x in self.problems(f)))

    def test_the_forced_native_crash_filed_twice_fails(self):
        f = good()
        f[f"{A}/native/20261229-010101_crash_native_pid200_.txt"] = NATIVE
        p = self.problems(f, native_pid=200, freeze_pid=300)
        self.assertTrue(any("more than once" in x for x in p), p)

    def test_the_forced_freeze_missing_fails_even_with_other_freezes(self):
        f = good()
        f[f"{A}/freezes/20261229-005900_freeze_pid90_1_4.0s.txt"] = FREEZE
        f.pop(f"{A}/freezes/20261229-010200_freeze_pid300_1_4.0s.txt")
        p = self.problems(f, native_pid=200, freeze_pid=300)
        self.assertTrue(any("ended freeze" in x for x in p), p)

    def test_the_forced_native_crash_under_the_newer_version_fails(self):
        f = good()
        f[f"{B}/native/20261229-010100_crash_native_pid200_.txt"] = f.pop(f"{A}/native/20261229-010100_crash_native_pid200_.txt")
        p = self.problems(f, native_pid=200, freeze_pid=300)
        self.assertTrue(any("filed under" in x for x in p), p)


if __name__ == "__main__":
    unittest.main()
