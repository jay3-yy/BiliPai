import unittest

from check_dex_method_size import check_method_limits


class DexMethodSizeTest(unittest.TestCase):
    def check_sizes(self, sizes, baseline):
        return check_method_limits(sizes, baseline, max_insns=10_000, warn_insns=8_000, tolerance=250)

    def test_new_methods_warn_before_the_hard_ceiling(self):
        failures, warnings = self.check_sizes({'small': 7_999, 'near': 8_000, 'over': 10_000}, {})
        self.assertEqual(len(warnings), 1)
        self.assertIn('near', warnings[0])
        self.assertEqual(len(failures), 1)
        self.assertIn('over', failures[0])

    def test_baseline_allows_jitter_but_not_growth_beyond_it(self):
        failures, warnings = self.check_sizes(
            {'stable': 8_750, 'regressed': 8_751}, {'stable': 8_500, 'regressed': 8_500}
        )
        self.assertEqual(warnings, [])
        self.assertEqual(len(failures), 1)
        self.assertIn('regressed', failures[0])

    def test_tolerance_never_overrides_the_hard_ceiling(self):
        failures, _ = self.check_sizes(
            {'below': 9_999, 'atLimit': 10_000}, {'below': 9_900, 'atLimit': 9_900}
        )
        self.assertEqual(len(failures), 1)
        self.assertIn('atLimit', failures[0])

    def test_invalid_baseline_fails_even_when_method_is_absent(self):
        failures, _ = self.check_sizes({}, {'removed': 10_000})
        self.assertEqual(len(failures), 1)
        self.assertIn('removed', failures[0])
