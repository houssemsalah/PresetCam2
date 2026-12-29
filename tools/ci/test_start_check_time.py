import unittest

from start_check_time import judge


class StartCheckTimeTest(unittest.TestCase):
    def test_fast_start_passes(self):
        ok, text = judge(["start_checks=6", "start_check_us_total=2400", "start_check_file_us_max=900", "start_check_asked_android=1", "start_check_asked_us_max=3100"])
        self.assertTrue(ok, text)
        self.assertIn("asked Android", text)

    def test_slow_file_path_fails(self):
        ok, _ = judge(["start_checks=3", "start_check_us_total=9000", "start_check_file_us_max=4100"])
        self.assertFalse(ok)

    def test_nothing_counted_fails(self):
        self.assertFalse(judge([])[0])
        self.assertFalse(judge(["start_checks=1", "start_check_us_total=10", "start_check_asked_android=1"])[0])


if __name__ == "__main__":
    unittest.main()
