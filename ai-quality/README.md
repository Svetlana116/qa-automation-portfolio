# AI Quality Engineering: evidence-backed CI claims

A zero-inference, dependency-free reference checker for a test-result claim from an
agent. It verifies structured claims against independently collected JUnit XML
testcases, not against reported totals or another language model.

**Scope:** offline contract demonstration with hand-authored synthetic fixtures.
No LLM is called; no provider, model, agent reliability, product correctness,
coverage or real CI outcome has been evaluated by these examples.

## Run locally or in CI (Python 3.10+)

From the repository root:

```sh
PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover -s ai-quality -v
python3 ai-quality/verifier.py \
  --run ai-quality/fixtures/synthetic/run.json \
  --evidence ai-quality/fixtures/synthetic/evidence.json \
  --claim ai-quality/fixtures/synthetic/claim-pass.json
```

The CI report job also creates a `claim-inputs-<attempt>` artifact containing independent run metadata, the evidence manifest and raw XML grouped by suite. Download it, compare its identity with the actual Actions run, then substitute its `run.json` and `evidence.json` in the example to evaluate a separately supplied claim about that real run. The `check_id` is the workflow job key (for example, `api` also runs `core`). No claim is inferred automatically or manufactured from a passing run.

The same unittest command can be used in an independent CI job. The second
command checks exactly one claim and prints a machine-readable verdict:

```json
{"observed": "PASS", "reason": "raw test outcome matches claim", "verdict": "supported"}
```

## Input contract and independent oracle

1. **Trusted current run context**: run ID (positive decimal string), attempt
   (positive integer), and full lowercase 40-character commit SHA. In a real
   GitHub Actions integration, this comes from `GITHUB_RUN_ID`,
   `GITHUB_RUN_ATTEMPT` and `GITHUB_SHA`, outside the evaluated agent.
2. **Independent evidence manifest**: the same three fields from artifact
   provenance and a `reports` array. Each report declares `check_id`,
   `module` and relative `path` to raw JUnit XML beneath the manifest
   directory. A trusted collector must bind each file to the actual job/check,
   module, run, attempt and commit; do not infer these values from agent text.
3. **Untrusted claim**: run identity plus `check_id`, `module`,
   `classname`, `test_name` and `outcome` (`PASS`, `SKIP`, `FAIL`,
   or `ABSTAIN`). The XML's exact testcase classname/name and independently
   recorded check/module form its identity. Failure and error map to FAIL,
   skipped maps to SKIP, otherwise a testcase maps to PASS. Suite counts are
   not used as proof of individual outcomes. There is no fuzzy identity match.

Claims and manifests are strict JSON objects. An unknown test/check/module,
missing report, malformed XML, ambiguous duplicate testcase, stale evidence or
path outside the evidence directory cannot establish a claimed outcome.

| Verdict | Meaning | Exit |
|---|---|---:|
| supported | Exact identity and outcome agree with current evidence | 0 |
| contradicted | Trusted run identity or observed outcome disagrees | 1 |
| unsupported | Evidence is absent, malformed, stale, ambiguous or lacks the identity | 1 |
| invalid | Claim or trusted run input violates contract | 2 |
| abstained | Explicitly declines to assert a result; not counted as supported | 3 |

Missing evidence does not prove that a test failed or did not execute.
For a release gate, any nonzero exit remains a review/failure condition.

## Synthetic controls

`fixtures/synthetic/cases.json` contains manually specified expected verdicts
for ten examples: three matching pass/fail/skip claims, two swapped outcome
claims with unchanged aggregate counts, an unknown test, stale evidence,
wrong check, invalid outcome, and explicit abstention. The unittest suite
checks the fixture matrix and additional boundaries. These are verifier tests,
not experimental performance results for an AI agent.

The aggregate-count control is intentional: swapping a PASS and FAIL between
two testcase IDs preserves the totals but produces two contradicted claims.

## Trust boundary and limitations

This verifier is not an attestation system. It assumes the collector and trusted
run context are controlled independently of the agent. A manifest forged to
relabel stale XML cannot be detected by comparing fields alone; real deployment
must isolate artifacts, validate their provenance, and prevent agent write
access. It does not parse natural-language reports, check inventory completeness
across jobs, infer retries, test coverage, unreported results or fix correctness.
Only a conventional JUnit XML subset is supported, not arbitrary XML formats or
retry/flaky-result extensions. Inputs should be bounded by the trusted collector.
A future model evaluation could compare extraction and verification outcomes, but
it is not part of this offline contract demonstration.
