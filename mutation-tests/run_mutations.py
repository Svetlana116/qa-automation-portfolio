#!/usr/bin/env python3
"""Run three explicitly defined source mutations against existing pricing API scenarios."""
from __future__ import annotations

import argparse
from dataclasses import asdict, dataclass
from datetime import datetime, timezone
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import tarfile
import tempfile
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parent.parent
SOURCE = Path("pricing-service/src/main/kotlin/dev/qaportfolio/pricing/domain/QuoteCalculator.kt")
SCENARIOS = Path("microservice-tests/src/test/resources/scenarios")
JUNIT = Path("microservice-tests/build/test-results/test")
TEST_CLASS = "dev.qaportfolio.microservice.PricingScenariosTest"


@dataclass(frozen=True)
class Mutant:
    id: str
    original: str
    replacement: str
    scenario: str
    field: str


MUTANTS = (
    Mutant("rounding-half-even", "setScale(2, RoundingMode.HALF_UP)", "setScale(2, RoundingMode.HALF_EVEN)",
           "tax/rounds-half-up.yaml", "tax"),
    Mutant("shipping-exclusive", "discounted >= properties.freeShippingThreshold",
           "discounted > properties.freeShippingThreshold", "shipping/exactly-at-threshold.yaml", "shipping"),
    Mutant("uncapped-fixed-promo", "promo.amount.min(subtotal).toMoney()", "promo.amount.toMoney()",
           "discounts/fixed-promo-larger-than-subtotal.yaml", "discount"),
)


def mutate(source: str, mutant: Mutant) -> str:
    if source.count(mutant.original) != 1:
        raise ValueError(f"{mutant.id}: expected exactly one source expression")
    return source.replace(mutant.original, mutant.replacement, 1)


def allure_identifies_scenario(directory: Path | None, scenario: str) -> bool:
    if directory is None:
        return False
    try:
        results = [json.loads(path.read_text(encoding="utf-8"))
                   for path in sorted(directory.glob("*-result.json"))]
    except (OSError, ValueError):
        return False
    return (len(results) == 1
            and results[0].get("fullName", "").startswith(TEST_CLASS + ".quote follows the documented rule")
            and any(item.get("name") == "Scenario file " + scenario
                    for item in results[0].get("attachments", [])))


def read_results(directory: Path, scenario: str, allure: Path | None = None) -> dict:
    """Read exact fresh JUnit invocation; reject partial, skipped or mismatched results."""
    cases = []
    try:
        for path in sorted(directory.glob("TEST-*.xml")):
            cases.extend(ET.parse(path).getroot().iter("testcase"))
    except (ET.ParseError, OSError) as error:
        return {"status": "invalid", "detail": str(error)}
    expected = scenario.removesuffix(".yaml") + ":"
    name = cases[0].get("name", "") if len(cases) == 1 else ""
    # Gradle versions differ in whether parameterized display names enter XML.
    identifies_scenario = (expected in name or
                           ("quote follows the documented rule" in name
                            and allure_identifies_scenario(allure, scenario)))
    if len(cases) != 1 or not identifies_scenario or cases[0].get("classname") != TEST_CLASS:
        return {"status": "invalid", "detail": "expected exactly one named scenario invocation",
                "observed": [case.get("name") for case in cases]}
    case = cases[0]
    result = {"name": case.get("name")}
    if case.find("skipped") is not None:
        return {**result, "status": "skipped"}
    failures = case.findall("failure")
    if case.find("error") is not None or len(failures) > 1:
        return {**result, "status": "error"}
    if failures:
        failure = failures[0]
        return {**result, "status": "failed", "type": failure.get("type", ""),
                "detail": (failure.get("message", "") + "\n" + (failure.text or ""))}
    return {**result, "status": "passed"}


def classify(exit_code: int | None, result: dict, mutant: Mutant, *, baseline_passed: bool) -> str:
    if not baseline_passed:
        return "inconclusive"
    if exit_code == 0 and result["status"] == "passed":
        return "survived"
    if exit_code != 1 or result["status"] != "failed":
        return "inconclusive"
    assertion_types = {"java.lang.AssertionError", "org.assertj.core.error.AssertJMultipleFailuresError",
                       "org.opentest4j.MultipleFailuresError", "org.opentest4j.AssertionFailedError"}
    detail = result.get("detail", "").lower()
    # Only a documented amount assertion (not a health, status, network, compile or setup error)
    # can kill this specific mutant. The full JUnit XML and log remain available for audit.
    if (result.get("type") in assertion_types and f"[{mutant.field}]" in detail
            and "expected" in detail and ("but was" in detail or "actual" in detail)):
        return "killed"
    return "inconclusive"


def digest(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def run_attempt(revision: str, mutant: Mutant, mutated: bool, output: Path, timeout: int) -> dict:
    output.mkdir(parents=True)
    result = {"variant": "mutant" if mutated else "baseline", "command": [], "exit_code": None}
    try:
        with tempfile.TemporaryDirectory(prefix="pricing-mutation-") as tmp:
            workspace = Path(tmp)
            archive = workspace / "source.tar"
            with archive.open("wb") as handle:
                subprocess.run(["git", "archive", revision], cwd=ROOT, stdout=handle, check=True)
            with tarfile.open(archive) as handle:
                handle.extractall(workspace, filter="data")
            archive.unlink()
            source = workspace / SOURCE
            fixture = workspace / SCENARIOS / mutant.scenario
            result["fixture_sha256"] = digest(fixture)
            result["original_source_sha256"] = digest(source)
            if mutated:
                source.write_text(mutate(source.read_text(encoding="utf-8"), mutant), encoding="utf-8")
            result["tested_source_sha256"] = digest(source)
            # Test logic and expected values stay byte-identical to the chosen Git revision.
            # Only other YAML files are omitted from this disposable test classpath.
            for file in (workspace / SCENARIOS).rglob("*.yaml"):
                if file != fixture:
                    file.unlink()
            command = ["./gradlew", ":microservice-tests:test", "--tests", TEST_CLASS,
                       "--no-daemon", "--console=plain", "--no-build-cache", "--rerun-tasks"]
            result["command"] = command
            with (output / "gradle.log").open("wb") as log:
                try:
                    completed = subprocess.run(command, cwd=workspace, stdout=log, stderr=subprocess.STDOUT,
                                               timeout=timeout, check=False)
                    result["exit_code"] = completed.returncode
                except subprocess.TimeoutExpired:
                    result["error"] = "Gradle timed out"
            junit = workspace / JUNIT
            allure = workspace / "microservice-tests/build/allure-results"
            result["junit"] = read_results(junit, mutant.scenario, allure)
            if junit.exists():
                shutil.copytree(junit, output / "junit")
            if allure.exists():
                shutil.copytree(allure, output / "allure-results")
    except (OSError, ValueError, subprocess.SubprocessError, tarfile.TarError) as error:
        result["error"] = str(error)
        result["junit"] = {"status": "invalid"}
    return result


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=ROOT / "mutation-tests/build/results")
    parser.add_argument("--revision", default="HEAD", help="Git revision to archive (default HEAD)")
    parser.add_argument("--timeout", type=int, default=900, help="seconds per attempt")
    args = parser.parse_args()
    if args.timeout <= 0:
        parser.error("--timeout must be positive")
    revision = subprocess.check_output(["git", "rev-parse", "--verify", args.revision + "^{commit}"],
                                       cwd=ROOT, text=True).strip()
    args.output.mkdir(parents=True, exist_ok=True)
    output = Path(tempfile.mkdtemp(prefix="campaign-", dir=args.output))
    report = {"schema_version": 1, "revision": revision, "started_at": datetime.now(timezone.utc).isoformat(),
              "mutants": []}
    for mutant in MUTANTS:
        baseline = run_attempt(revision, mutant, False, output / mutant.id / "baseline", args.timeout)
        baseline_passed = baseline["exit_code"] == 0 and baseline["junit"]["status"] == "passed"
        # Execute every mutant even when the baseline fails, but never interpret it as a kill.
        actual = run_attempt(revision, mutant, True, output / mutant.id / "mutant", args.timeout)
        classification = classify(actual["exit_code"], actual["junit"], mutant, baseline_passed=baseline_passed)
        if (baseline.get("fixture_sha256") != actual.get("fixture_sha256")
                or baseline.get("original_source_sha256") != actual.get("original_source_sha256")
                or actual.get("original_source_sha256") == actual.get("tested_source_sha256")):
            classification = "inconclusive"
        report["mutants"].append({"mutation": asdict(mutant), "baseline": baseline, "mutant": actual,
                                  "classification": classification})
        print(f"{mutant.id}: {classification}", flush=True)
        (output / "report.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    counts = {status: sum(entry["classification"] == status for entry in report["mutants"])
              for status in ("killed", "survived", "inconclusive")}
    report["counts"] = counts
    report["finished_at"] = datetime.now(timezone.utc).isoformat()
    report["score"] = counts["killed"] / (counts["killed"] + counts["survived"]) if counts["killed"] + counts["survived"] else None
    (output / "report.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print(f"Results: {output / 'report.json'}; {counts}")
    return 0 if counts["killed"] == len(MUTANTS) else 1


if __name__ == "__main__":
    raise SystemExit(main())
