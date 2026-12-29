import os
import subprocess
import sys
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))


def stat(pid, name, ticks):
    return f"{pid} ({name}) S 1 1 0 0 -1 0 0 0 0 0 {ticks} 0 0 0 20 0 1 0 100 0 0\n"


class RecorderCpuTest(unittest.TestCase):
    def run_it(self, before, after):
        with tempfile.TemporaryDirectory() as d:
            a, b = os.path.join(d, "a"), os.path.join(d, "b")
            open(a, "w").write(before)
            open(b, "w").write(after)
            return subprocess.run([sys.executable, "-I", os.path.join(HERE, "recorder_cpu.py"), a, b, "600"], capture_output=True, text=True)

    def test_cheap_recorder_passes(self):
        r = self.run_it(
            stat(100, "com.presetcam.debug", 1000) + stat(101, "LumoraRecorder", 5) + stat(102, "LumoraRecFrames", 1),
            stat(100, "com.presetcam.debug", 9000) + stat(101, "LumoraRecorder", 30) + stat(102, "LumoraRecFrames", 10),
        )
        self.assertEqual(r.returncode, 0, r.stdout)
        self.assertIn("0.057 %", r.stdout)

    def test_costly_recorder_fails(self):
        r = self.run_it(stat(100, "app", 0) + stat(101, "LumoraRecorder", 0), stat(100, "app", 9000) + stat(101, "LumoraRecorder", 61))
        self.assertEqual(r.returncode, 1, r.stdout)

    def test_missing_thread_fails(self):
        r = self.run_it(stat(100, "app", 0) + stat(103, "main", 0), stat(100, "app", 10) + stat(103, "main", 5))
        self.assertEqual(r.returncode, 1, r.stdout)


if __name__ == "__main__":
    unittest.main()
