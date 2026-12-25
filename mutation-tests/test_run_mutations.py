import json
import tempfile
import unittest
from pathlib import Path
from xml.etree import ElementTree as ET

from run_mutations import MUTANTS, classify, mutate, read_results


class MutationHarnessTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.path = Path(self.temp.name)
        self.mutant = MUTANTS[0]

    def results(self, failure=None, *, skipped=False, named=True):
        suite = ET.Element('testsuite', tests='1')
        case = ET.SubElement(suite, 'testcase', name=self.mutant.scenario.removesuffix('.yaml') + ': description' if named else 'quote follows the documented rule(ScenarioFile)[1]', classname='dev.qaportfolio.microservice.PricingScenariosTest')
        if failure:
            ET.SubElement(case, 'failure', type=failure[0], message=failure[1]).text = failure[1]
        if skipped:
            ET.SubElement(case, 'skipped')
        ET.ElementTree(suite).write(self.path / 'TEST-pricing.xml')
        return read_results(self.path, self.mutant.scenario)

    def test_passing_fresh_result_survives(self):
        self.assertEqual(classify(0, self.results(), self.mutant, baseline_passed=True), 'survived')

    def test_specific_money_assertion_kills(self):
        evidence = ('org.assertj.core.error.AssertJMultipleFailuresError', '[tax] expected: 0.53 but was: 0.52')
        self.assertEqual(classify(1, self.results(evidence), self.mutant, baseline_passed=True), 'killed')

    def test_infrastructure_failure_cannot_kill(self):
        evidence = ('java.lang.IllegalStateException', 'Docker environment unavailable')
        self.assertEqual(classify(1, self.results(evidence), self.mutant, baseline_passed=True), 'inconclusive')

    def test_unrelated_assertion_cannot_kill(self):
        evidence = ('java.lang.AssertionError', '[HTTP status] expected: 200 but was: 500')
        self.assertEqual(classify(1, self.results(evidence), self.mutant, baseline_passed=True), 'inconclusive')

    def test_missing_or_wrong_result_is_inconclusive(self):
        self.assertEqual(classify(1, read_results(self.path, self.mutant.scenario), self.mutant, baseline_passed=True), 'inconclusive')
        self.assertEqual(classify(0, self.results(named=False), self.mutant, baseline_passed=True), 'inconclusive')

    def test_gradle_method_name_can_be_bound_by_exact_allure_scenario_attachment(self):
        self.results(named=False)
        allure = self.path / 'allure'
        allure.mkdir()
        (allure / 'test-result.json').write_text(json.dumps({
            'fullName': 'dev.qaportfolio.microservice.PricingScenariosTest.quote follows the documented rule',
            'attachments': [{'name': 'Scenario file ' + self.mutant.scenario}],
        }))
        self.assertEqual(read_results(self.path, self.mutant.scenario, allure)['status'], 'passed')

    def test_skipped_or_failed_baseline_is_inconclusive(self):
        self.assertEqual(classify(0, self.results(skipped=True), self.mutant, baseline_passed=True), 'inconclusive')
        self.assertEqual(classify(0, self.results(), self.mutant, baseline_passed=False), 'inconclusive')

    def test_mutation_requires_exactly_one_match(self):
        self.assertEqual(mutate('prefix ' + self.mutant.original + ' suffix', self.mutant), 'prefix ' + self.mutant.replacement + ' suffix')
        for source in ('wrong', self.mutant.original * 2):
            with self.assertRaises(ValueError):
                mutate(source, self.mutant)


if __name__ == '__main__':
    unittest.main()
