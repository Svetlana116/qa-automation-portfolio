"""File-system smoke test of the same pack → collect → seal CLI used by CI."""
import json
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from xml.etree.ElementTree import Element, SubElement, ElementTree

from gate import JOBS, MODULES


class PipelineTest(unittest.TestCase):
    def test_isolated_workers_and_report(self):
        command = [sys.executable, str(Path(__file__).with_name("gate.py").resolve())]
        env = {**os.environ, "GITHUB_RUN_ID": "42", "GITHUB_RUN_ATTEMPT": "2",
               "GITHUB_SHA": "b" * 40, "ORG_GRADLE_PROJECT_demoFailure":"false"}
        with tempfile.TemporaryDirectory() as tmp:
            home = Path(tmp)
            report_job = home / "report"
            evidence_root = report_job / "evidence"
            evidence_root.mkdir(parents=True)
            for module, (total, skips) in MODULES.items():
                worker = home / JOBS[module]
                build = worker / module / "build"
                junit = build / "test-results/test"
                allure = build / "allure-results"
                junit.mkdir(parents=True)
                allure.mkdir()
                suite = Element("testsuite", tests=str(total))
                for i in range(total):
                    case = SubElement(suite,"testcase", classname="Smoke", name=f"case[{i}]")
                    if i < skips:
                        SubElement(case,"skipped")
                    uid=f"{module}-{i}"
                    (allure/f"{uid}-result.json").write_text(json.dumps(
                        {"uuid":uid, "name":f"case[{i}]", "labels":[{"name":"testClass","value":"Smoke"}], "status":"skipped" if i < skips else "passed"}))
                ElementTree(suite).write(junit/"TEST-Smoke.xml")
                subprocess.run([*command,"pack",module],cwd=worker,env={**env,"GITHUB_JOB":JOBS[module]},check=True)
                (worker/"evidence"/module).rename(evidence_root/module)
            subprocess.run([*command,"collect"],cwd=report_job,env=env,check=True,stdout=subprocess.PIPE)
            bundle=report_job/"claim-inputs"
            self.assertEqual(len(json.loads((bundle/"evidence.json").read_text())["reports"]),4)
            self.assertEqual(json.loads((bundle/"run.json").read_text())["attempt"],2)
            html=report_job/"build/reports/allure-report/allureReport"
            (html/"widgets").mkdir(parents=True)
            (html/"index.html").write_text("synthetic")
            n=sum(v[0] for v in MODULES.values())
            skipped=sum(v[1] for v in MODULES.values())
            (html/"widgets/summary.json").write_text(json.dumps(
                {"statistic":{"passed":n-skipped,"skipped":skipped,"total":n}}))
            subprocess.run([*command,"seal"],cwd=report_job,env=env,check=True)
            self.assertEqual(json.loads((html/"evidence.json").read_text())["counts"]["passed"],n-skipped)
