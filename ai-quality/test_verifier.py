"""Contract tests: independently constructed XML and structured claims."""
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

from verifier import verify

RUN = {"run_id": "9001", "attempt": 2, "sha": "a" * 40}
CLAIM = {**RUN, "check_id": "unit", "module": "core",
         "classname": "Example", "test_name": "a", "outcome": "PASS"}
XML = '''<testsuite tests="4" failures="1" errors="1" skipped="1">
    <testcase classname="Example" name="a"/>
    <testcase classname="Example" name="b"><failure/></testcase>
    <testcase classname="Example" name="c"><skipped/></testcase>
    <testcase classname="Example" name="d"><error/></testcase>
</testsuite>'''


class VerifierTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.xml = self.root / "raw.xml"
        self.xml.write_text(XML, encoding="utf-8")
        self.evidence = {**RUN, "reports": [
            {"check_id": "unit", "module": "core", "path": "raw.xml"}]}

    def result(self, claim=None, evidence=None, run=None):
        return verify(run if run is not None else RUN,
                      evidence if evidence is not None else self.evidence,
                      self.root, claim if claim is not None else CLAIM)

    def test_positive_outcomes_from_xml_not_summary(self):
        for name, outcome in [("a", "PASS"), ("b", "FAIL"), ("c", "SKIP"), ("d", "FAIL")]:
            with self.subTest(name=name):
                self.assertEqual("supported", self.result({**CLAIM, "test_name": name,
                                                           "outcome": outcome})["verdict"])

    def test_same_aggregate_counts_do_not_hide_swapped_test_ids(self):
        for name, outcome in [("a", "FAIL"), ("b", "PASS")]:
            with self.subTest(name=name):
                result = self.result({**CLAIM, "test_name": name, "outcome": outcome})
                self.assertEqual("contradicted", result["verdict"])

    def test_unknown_identity_is_not_a_failed_test(self):
        for change in [{"test_name": "absent"}, {"classname": "Other"},
                       {"check_id": "integration"}, {"module": "wrong"}]:
            with self.subTest(change=change):
                self.assertEqual("unsupported", self.result({**CLAIM, **change})["verdict"])

    def test_explicit_abstention(self):
        self.assertEqual("abstained", self.result({**CLAIM, "outcome": "ABSTAIN"})["verdict"])

    def test_stale_artifact_never_supports_claim(self):
        for change in [{"attempt": 1}, {"run_id": "9000"}, {"sha": "b" * 40}]:
            with self.subTest(change=change):
                self.assertEqual("unsupported", self.result(evidence={**self.evidence, **change})["verdict"])

    def test_claim_conflicts_with_trusted_run_identity(self):
        for change in [{"attempt": 1}, {"run_id": "9000"}, {"sha": "b" * 40}]:
            with self.subTest(change=change):
                self.assertEqual("contradicted", self.result({**CLAIM, **change})["verdict"])

    def test_malformed_claim_rejected(self):
        for change in [{"outcome": "UNKNOWN"}, {"attempt": True}, {"extra": "x"}, {"test_name": ""}]:
            with self.subTest(change=change):
                self.assertEqual("invalid", self.result({**CLAIM, **change})["verdict"])
        self.assertEqual("invalid", self.result({k: v for k, v in CLAIM.items() if k != "sha"})["verdict"])

    def test_malformed_or_missing_xml_is_unsupported(self):
        self.xml.write_text("<broken", encoding="utf-8")
        self.assertEqual("unsupported", self.result()["verdict"])
        self.xml.unlink()
        self.assertEqual("unsupported", self.result()["verdict"])

    def test_duplicate_test_ids_are_ambiguous(self):
        self.xml.write_text('<testsuite><testcase classname="Example" name="a"/>'
                            '<testcase classname="Example" name="a"><failure/></testcase></testsuite>')
        self.assertEqual("unsupported", self.result()["verdict"])

    def test_conflicting_terminal_status_is_unsupported(self):
        self.xml.write_text('<testsuite><testcase classname="Example" name="a">'
                            '<skipped/><failure/></testcase></testsuite>')
        self.assertEqual("unsupported", self.result()["verdict"])

    def test_suite_summary_is_not_an_outcome(self):
        self.xml.write_text('<testsuite tests="4" failures="0"/>')
        self.assertEqual("unsupported", self.result()["verdict"])

    def test_report_path_may_not_escape_evidence_root(self):
        evidence = {**RUN, "reports": [{"check_id": "unit", "module": "core", "path": "../raw.xml"}]}
        self.assertEqual("unsupported", self.result(evidence=evidence)["verdict"])

    def test_static_synthetic_dataset(self):
        root = Path(__file__).parent / "fixtures" / "synthetic"

        def read(name):
            return json.loads((root / name).read_text(encoding="utf-8"))

        for row in read("cases.json"):
            with self.subTest(case=row["case"]):
                result = verify(read("run.json"), read(row["evidence"]),
                                root, read(row["claim"]))
                self.assertEqual(row["expected_verdict"], result["verdict"])

    def test_cli_exit_code_nonzero_for_unsupported(self):
        for name, data in [("run", RUN), ("evidence", self.evidence), ("claim", {**CLAIM, "test_name": "absent"})]:
            (self.root / (name + ".json")).write_text(json.dumps(data))
        completed = subprocess.run([sys.executable, str(Path(__file__).with_name("verifier.py")),
                                    "--run", str(self.root / "run.json"),
                                    "--evidence", str(self.root / "evidence.json"),
                                    "--claim", str(self.root / "claim.json")],
                                   text=True, capture_output=True)
        self.assertEqual(1, completed.returncode, completed.stderr)
        self.assertEqual("unsupported", json.loads(completed.stdout)["verdict"])


if __name__ == "__main__":
    unittest.main()
