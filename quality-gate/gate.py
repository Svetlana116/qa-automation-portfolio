"""Seal fresh raw Gradle/Allure evidence and check the generated static report."""
import argparse
import hashlib
import json
import os
import re
import shutil
import xml.etree.ElementTree as ET
from collections import Counter
from pathlib import Path

# Minimum observed inventory and approved maximum skips from the reviewed baseline.
# Deliberately a floor, not a hard cap on new tests. Lowering coverage requires review.
MODULES = {"core": (13, 0), "api-tests": (42, 3), "ui-tests": (11, 0), "microservice-tests": (44, 0)}
JOBS = {"core": "api", "api-tests": "api", "ui-tests": "ui", "microservice-tests": "microservice"}
STATUSES = ("passed", "skipped", "failed", "broken", "unknown")


def require(condition, message):
    if not condition:
        raise ValueError(message)


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


def write(path, value):
    path.write_text(json.dumps(value, sort_keys=True, indent=2) + "\n", encoding="utf-8")


def files(root):
    paths = [p for directory in ("allure-results", "test-results/test")
             for p in (root / directory).rglob("*") if p.is_file()]
    # Keep the digest explicitly typed. A path such as "...AuthTest.xml" used as
    # its JSON key makes a plain file checksum indistinguishable from an auth secret.
    return [{"path": str(p.relative_to(root)), "sha256": hashlib.sha256(p.read_bytes()).hexdigest()}
            for p in sorted(paths)]


def stamp(root, module, identity, demo):
    require(module in MODULES, f"unexpected module {module}")
    require(any((root / "allure-results").glob("*-result.json")), f"{module}: missing Allure results")
    require(any((root / "test-results/test").glob("TEST-*.xml")), f"{module}: missing JUnit XML")
    write(root / "manifest.json", {"module": module, "job": JOBS[module], **identity, "demo": demo, "files": files(root)})


def allure_identity(data):
    """Return exact Gradle testcase identity, stripping only a validated JUnit template prefix."""
    labels = data.get("labels", [])
    classes = [entry["value"] for entry in labels if entry["name"] == "testClass"]
    require(len(classes) == 1 and isinstance(classes[0], str) and bool(classes[0]),
            "missing or ambiguous Allure testClass label")
    classname, name = classes[0], data.get("name")
    require(isinstance(name, str) and bool(name), "missing Allure test name")
    unique = [entry["value"] for entry in data.get("parameters", []) if entry["name"] == "UniqueId"]
    if not unique:
        return (classname, name), None
    methods = [entry["value"] for entry in labels if entry["name"] == "testMethod"]
    require(len(unique) == 1 and isinstance(unique[0], str) and
            len(methods) == 1 and isinstance(methods[0], str) and bool(methods[0]),
            "ambiguous JUnit template metadata")
    method = methods[0]
    template = re.fullmatch(
        r"\[engine:junit-jupiter\]/\[class:" + re.escape(classname) +
        r"\]/\[test-template:" + re.escape(method) +
        r"\(([^)]*)\)\]/\[test-template-invocation:#[1-9][0-9]*\]", unique[0])
    require(template is not None, "unsupported JUnit template identity")
    types = template.group(1)
    signature = ", ".join(re.split(r"[.$]", t.strip())[-1] for t in types.split(",")) if types else ""
    prefix = f"{method}({signature}) "
    require(name.startswith(prefix) and len(name) > len(prefix), "unmatched JUnit template display prefix")
    return (classname, name[len(prefix):]), unique[0]


def collect(base, identity, demo):
    seen, by_module, aggregate = set(), {}, Counter()
    require({p.name for p in base.iterdir()} == set(MODULES), "missing or extra module evidence")
    for module, (minimum, skips) in MODULES.items():
        root = base / module
        expected = {"module": module, "job": JOBS[module], **identity, "demo": demo, "files": files(root)}
        require(read(root / "manifest.json") == expected, f"{module}: provenance or file inventory mismatch")
        junit, junit_statuses = Counter(), {}
        for p in sorted((root / "test-results/test").glob("TEST-*.xml")):
            suite = ET.parse(p).getroot()
            cases = suite.findall("testcase")
            require(len(cases) == int(suite.attrib["tests"]), f"{p}: incomplete suite")
            for case in cases:
                key = (case.attrib["classname"], case.attrib["name"])
                require(key not in junit_statuses, f"{module}: duplicate JUnit test {key}")
                terminals = [c.tag for c in case if c.tag in {"skipped", "failure", "error"}]
                require(len(terminals) <= 1, f"{p}: ambiguous terminal result")
                status = ("skipped" if case.find("skipped") is not None else
                          "failed" if any(case.find(t) is not None for t in ("failure", "error")) else "passed")
                junit[status] += 1
                junit_statuses[key] = status
        results, allure_statuses, template_ids = Counter(), {}, set()
        for p in sorted((root / "allure-results").glob("*-result.json")):
            data = read(p)
            uuid, status = data["uuid"], data["status"]
            require(uuid and uuid not in seen and status in STATUSES, f"{p}: invalid result identity/status")
            seen.add(uuid)
            key, template_id = allure_identity(data)
            require(key not in allure_statuses, f"{module}: duplicate Allure test identity {key}")
            if template_id is not None:
                require(template_id not in template_ids, f"{module}: duplicate JUnit template invocation")
                template_ids.add(template_id)
            allure_statuses[key] = "failed" if status == "broken" else status
            results[status] += 1
        require(junit_statuses.keys() == allure_statuses.keys(),
                f"{module}: JUnit/Allure test identities differ")
        require(junit_statuses == allure_statuses,
                f"{module}: JUnit/Allure per-test outcomes differ")
        matched = Counter({"passed":results["passed"], "skipped":results["skipped"],
                           "failed":results["failed"] + results["broken"]})
        require(matched == junit and not results["unknown"], f"{module}: Allure {results} != JUnit {junit}")
        require(sum(junit.values()) >= minimum and junit["skipped"] <= skips, f"{module}: coverage/skip budget")
        require(demo or not junit["failed"], f"{module}: failed tests")
        by_module[module] = dict(results)
        aggregate.update(results)
    return {**identity, "demo": demo, "modules": by_module, "counts": dict(aggregate)}


def seal(report, evidence):
    require((report / "index.html").stat().st_size > 0, "empty report")
    actual = read(report / "widgets/summary.json")["statistic"]
    expected = evidence["counts"]
    require(actual.get("total") == sum(expected.values()) and
            all(actual.get(s, 0) == expected.get(s, 0) for s in STATUSES),
            f"generated report {actual} does not match raw evidence {expected}")
    write(report / "evidence.json", evidence)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=["pack","collect","seal"])
    parser.add_argument("modules", nargs="*")
    args = parser.parse_args()
    identity = {"run_id": os.environ["GITHUB_RUN_ID"], "attempt": os.environ["GITHUB_RUN_ATTEMPT"],
                "sha": os.environ["GITHUB_SHA"]}
    demo = os.environ.get("ORG_GRADLE_PROJECT_demoFailure", "false").lower() == "true"
    evidence = Path("evidence")
    if args.command == "pack":
        for mod in args.modules:
            require(mod in MODULES and os.environ["GITHUB_JOB"] == JOBS[mod], f"wrong producer for {mod}")
            target = evidence / mod
            for path in ("allure-results", "test-results/test"):
                # XML, not Gradle's binary test cache.
                shutil.copytree(Path(mod)/"build"/path, target/path, ignore=shutil.ignore_patterns("binary"))
            stamp(target, mod, identity, demo)
    elif args.command == "collect":
        result = collect(evidence, identity, demo)
        write(Path("verified-evidence.json"), result)
        # An independent collector, not the evaluated agent, binds each raw XML
        # to its workflow job, module and current attempt. No model is called.
        claim_input = Path("claim-inputs")
        claim_input.mkdir()
        trusted = {**identity, "attempt": int(identity["attempt"])}
        reports = []
        for mod in MODULES:
            (claim_input/mod).mkdir()
            for xml in sorted((evidence/mod/"test-results/test").glob("TEST-*.xml")):
                rel = Path(mod)/xml.name
                shutil.copy2(xml, claim_input/rel)
                reports.append({"check_id": JOBS[mod], "module":mod, "path":str(rel)})
        write(claim_input/"run.json", trusted)
        write(claim_input/"evidence.json", {**trusted, "reports":reports})
        for mod in MODULES:
            shutil.copytree(evidence/mod/"allure-results", Path(mod)/"build/allure-results")
        print(json.dumps(result, indent=2))
    else:
        result = read(Path("verified-evidence.json"))
        require(all(result.get(k) == v for k,v in identity.items()) and result["demo"] == demo,
                "report does not belong to the current run")
        seal(Path("build/reports/allure-report/allureReport"), result)


if __name__ == "__main__":
    main()
