import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import gate


class GateTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.base = Path(temp.name)
        self.identity = {"run_id": "32", "attempt": "2", "sha": "a" * 40}
        self.files = {}
        self.modules = {"core": (1, 0), "api-tests": (1, 1)}
        self.override = patch.dict(gate.MODULES, self.modules, clear=True)
        self.override.start()
        self.addCleanup(self.override.stop)
        for module in self.modules:
            root = self.base / module
            junit = root / "test-results/test"
            junit.mkdir(parents=True)
            (junit / "TEST-one.xml").write_text('<testsuite tests="1"><testcase classname="Suite" name="example"/></testsuite>')
            raw = root / "allure-results"
            raw.mkdir()
            (raw / "r-result.json").write_text(json.dumps(dict(uuid=module, name="example", status="passed")))
            gate.stamp(root, module, self.identity, False)
            self.files[module] = raw / "r-result.json"

    def test_complete(self):
        self.assertEqual(gate.collect(self.base, self.identity, False)["counts"]["passed"], 2)

    def test_each_provenance_field_is_checked(self):
        for k in self.identity:
            with self.subTest(k=k), self.assertRaises(ValueError):
                gate.collect(self.base, {**self.identity, k:"other"}, False)

    def test_missing_module_rejected(self):
        (self.base / "core/manifest.json").unlink()
        with self.assertRaises((OSError, ValueError)):
            gate.collect(self.base, self.identity, False)

    def test_tampering_rejected(self):
        self.files["core"].write_text("{}")
        with self.assertRaises(ValueError):
            gate.collect(self.base, self.identity, False)

    def test_even_resealed_status_mismatch_rejected(self):
        f = self.files["core"]
        f.write_text(f.read_text().replace("passed","skipped"))
        gate.stamp(self.base/"core", "core", self.identity, False)
        with self.assertRaises(ValueError):
            gate.collect(self.base,self.identity,False)

    def test_demo_evidence_never_passes_as_normal(self):
        gate.stamp(self.base/"core","core",self.identity,True)
        with self.assertRaises(ValueError):
            gate.collect(self.base,self.identity,False)

    def test_duplicate_uuids_rejected(self):
        self.files["api-tests"].write_text(self.files["core"].read_text())
        gate.stamp(self.base/"api-tests","api-tests",self.identity,False)
        with self.assertRaises(ValueError):
            gate.collect(self.base,self.identity,False)

    def test_final_report_counts_reconciled(self):
        evidence=gate.collect(self.base,self.identity,False)
        report=self.base/"html"
        (report/"widgets").mkdir(parents=True)
        (report/"index.html").write_text("report")
        p=report/"widgets/summary.json"
        p.write_text(json.dumps({"statistic":{"total":1,"passed":1}}))
        with self.assertRaises(ValueError):
            gate.seal(report,evidence)
        p.write_text(json.dumps({"statistic":{"total":2,"passed":2}}))
        gate.seal(report,evidence)
        self.assertEqual(json.loads((report/"evidence.json").read_text()),evidence)
