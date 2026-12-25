"""Deterministic, offline verifier of one structured CI test-result claim."""
import argparse
import json
import re
import xml.etree.ElementTree as ET
from pathlib import Path

RUN_FIELDS = {"run_id", "attempt", "sha"}
TEST_FIELDS = ("check_id", "module", "classname", "test_name")
OUTCOMES = {"PASS", "SKIP", "FAIL", "ABSTAIN"}


class EvidenceError(ValueError):
    """The available input cannot establish the claimed result."""


def require_fields(value, fields):
    if not isinstance(value, dict) or set(value) != set(fields):
        raise EvidenceError("unexpected or missing fields")


def nonempty(value):
    if not isinstance(value, str) or not value.strip():
        raise EvidenceError("expected a nonempty string")
    return value


def run_identity(value):
    if not isinstance(value, dict) or not RUN_FIELDS <= value.keys():
        raise EvidenceError("missing run metadata")
    if not re.fullmatch(r"[1-9][0-9]*", nonempty(value["run_id"])):
        raise EvidenceError("invalid run id")
    if type(value["attempt"]) is not int or value["attempt"] < 1:
        raise EvidenceError("invalid attempt")
    if not re.fullmatch(r"[0-9a-f]{40}", nonempty(value["sha"])):
        raise EvidenceError("invalid commit SHA")
    return tuple(value[key] for key in ("run_id", "attempt", "sha"))


def read_outcomes(evidence, root):
    reports = evidence["reports"]
    if not isinstance(reports, list) or not reports:
        raise EvidenceError("no raw reports listed")
    results = {}
    paths = set()
    root = Path(root).resolve()
    for report in reports:
        require_fields(report, {"check_id", "module", "path"})
        check = nonempty(report["check_id"])
        module = nonempty(report["module"])
        relative = Path(nonempty(report["path"]))
        path = (root / relative).resolve()
        if relative.is_absolute() or not path.is_relative_to(root):
            raise EvidenceError("report path outside evidence directory")
        if path in paths:
            raise EvidenceError("duplicate report path")
        paths.add(path)
        raw = path.read_bytes()
        # Gradle XML reports do not need DTDs or custom entities.
        if b"<!DOCTYPE" in raw.upper() or b"<!ENTITY" in raw.upper():
            raise EvidenceError("unsupported XML DTD/entity")
        tree = ET.fromstring(raw)
        if tree.tag not in {"testsuite", "testsuites"}:
            raise EvidenceError("not a JUnit XML report")
        for case in tree.iter("testcase"):
            key = (check, module, nonempty(case.get("classname")), nonempty(case.get("name")))
            terminal = [child.tag for child in case if child.tag in {"failure", "error", "skipped"}]
            if len(terminal) > 1:
                raise EvidenceError("ambiguous test status")
            if key in results:
                raise EvidenceError("duplicate test identity")
            results[key] = "PASS" if not terminal else ("SKIP" if terminal[0] == "skipped" else "FAIL")
    return results


def verdict(name, reason, observed=None):
    result = {"verdict": name, "reason": reason}
    if observed is not None:
        result["observed"] = observed
    return result


def verify(run, evidence, root, claim):
    """Verify a single claim against trusted run context and raw results."""
    try:
        require_fields(claim, RUN_FIELDS | set(TEST_FIELDS) | {"outcome"})
        claim_run = run_identity(claim)
        key = tuple(nonempty(claim[field]) for field in TEST_FIELDS)
        expected = nonempty(claim["outcome"])
        if expected not in OUTCOMES:
            raise EvidenceError("unknown claim outcome")
        require_fields(run, RUN_FIELDS)
        trusted_run = run_identity(run)
    except EvidenceError as exc:
        return verdict("invalid", str(exc))

    if claim_run != trusted_run:
        return verdict("contradicted", "claim identifies a different CI run, attempt or commit")
    if expected == "ABSTAIN":
        return verdict("abstained", "claim explicitly asserts no test outcome")

    try:
        require_fields(evidence, RUN_FIELDS | {"reports"})
        if run_identity(evidence) != trusted_run:
            raise EvidenceError("stale or unrelated evidence")
        results = read_outcomes(evidence, root)
    except (EvidenceError, OSError, ET.ParseError, ValueError) as exc:
        return verdict("unsupported", str(exc))
    if key not in results:
        return verdict("unsupported", "test identity absent from raw results")
    observed = results[key]
    if observed != expected:
        return verdict("contradicted", "raw test outcome disagrees with claim", observed)
    return verdict("supported", "raw test outcome matches claim", observed)


def reject_duplicates(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise EvidenceError(f"duplicate JSON field: {key}")
        result[key] = value
    return result


def load_json(path):
    with path.open(encoding="utf-8") as file:
        return json.load(file, object_pairs_hook=reject_duplicates)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--run", type=Path, required=True, help="trusted current CI run identity")
    parser.add_argument("--evidence", type=Path, required=True, help="independent raw report manifest")
    parser.add_argument("--claim", type=Path, required=True, help="structured agent claim")
    args = parser.parse_args()
    try:
        run, claim = load_json(args.run), load_json(args.claim)
    except (OSError, ValueError) as exc:
        result = verdict("invalid", str(exc))
    else:
        try:
            evidence = load_json(args.evidence)
        except (OSError, ValueError):
            evidence = None
        result = verify(run, evidence, args.evidence.parent, claim)
    print(json.dumps(result, sort_keys=True))
    return {"supported": 0, "invalid": 2, "abstained": 3}.get(result["verdict"], 1)


if __name__ == "__main__":
    raise SystemExit(main())
