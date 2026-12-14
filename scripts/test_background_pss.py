import unittest
from unittest.mock import Mock

from background_pss import PACKAGE, read_pss, snapshot


class BackgroundPssTest(unittest.TestCase):
    def test_counts_each_package_pid_once_and_excludes_other_builds(self):
        listing = f"PID NAME\n11 {PACKAGE}\n12 {PACKAGE}:playback\n13 {PACKAGE}.debug\n"
        shell = Mock(side_effect=[
            listing,
            f"** MEMINFO in pid 11 [{PACKAGE}] **\nTOTAL PSS: 150,000 TOTAL RSS: 200000",
            f"** MEMINFO in pid 12 [{PACKAGE}:playback] **\nTOTAL PSS: 54800",
            listing,
        ])
        self.assertEqual(snapshot(shell, PACKAGE)["total_pss_kib"], 204800)

    def test_unknown_is_never_zero(self):
        for data in ("", "TOTAL RSS: 9", "TOTAL PSS: 0", "TOTAL PSS: 1\nTOTAL PSS: 2"):
            with self.subTest(data=data), self.assertRaises(ValueError):
                read_pss(data)
        with self.assertRaises(ValueError):
            snapshot(Mock(return_value="PID NAME"), PACKAGE)

    def test_restart_and_reused_pid_discard_partial_sum(self):
        listing = "11 " + PACKAGE
        info = f"** MEMINFO in pid 11 [{PACKAGE}] **\nTOTAL PSS: 88"
        for responses in ([listing, info, "22 " + PACKAGE],
                          [listing, info.replace(PACKAGE, "another.app")]):
            with self.assertRaises(ValueError):
                snapshot(Mock(side_effect=responses), PACKAGE)


if __name__ == "__main__":
    unittest.main()
