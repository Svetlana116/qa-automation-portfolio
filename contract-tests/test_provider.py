"""Verify a freshly generated consumer Pact against the real HTTP provider."""
import json
import os
from pathlib import Path
import subprocess
import unittest

from pact import Verifier

ROOT = Path(__file__).parent
BUILD = ROOT / "build"
PACT_FILE = BUILD / "pacts" / "checkout-client-pricing-service.json"


def setup_state(state, parameters, action="setup"):
    if not state:
        return
    if action != "setup":
        raise ValueError(f"Unexpected state action: {action}")
    # Fixed SQL for an isolated, disposable database. Provider setup must fail on SQL errors.
    statements = {
        "DE tax rate is configured": (
            "INSERT INTO tax_rate (region, rate_percent) VALUES ('DE', 19.00) "
            "ON CONFLICT (region) DO UPDATE SET rate_percent = EXCLUDED.rate_percent;"
        ),
        "ZZ tax rate is absent": "DELETE FROM tax_rate WHERE region = 'ZZ';",
    }
    subprocess.run(
        ["docker", "compose", "-f", "compose.yml", "-p", os.environ["PACT_COMPOSE_PROJECT"],
         "exec", "-T", "db", "psql", "-v", "ON_ERROR_STOP=1", "-U", "pricing", "-d", "pricing"],
        cwd=ROOT, input=statements[state], text=True, check=True,
    )


def verifier_for(path):
    return (Verifier("pricing-service", host="127.0.0.1")
            .add_source(str(path))
            .add_transport(url=os.environ["PACT_PROVIDER_URL"])
            .state_handler(setup_state, teardown=False))


def verify_and_save(verifier, filename):
    try:
        verifier.verify()
    finally:
        (BUILD / filename).write_text(json.dumps(verifier.results, indent=2), encoding="utf-8")


class PricingProviderTest(unittest.TestCase):
    def test_compatible_consumer_contract(self):
        self.assertTrue(PACT_FILE.is_file(), "Run the consumer test first")
        verifier = verifier_for(PACT_FILE)
        verify_and_save(verifier, "compatible-verification.json")
        self.assertTrue(verifier.results["result"])
        self.assertEqual(2, len(verifier.results["interactionResults"]))
        self.assertTrue(all(row["result"] == "OK" for row in verifier.results["interactionResults"]))

    def test_rejects_incompatible_string_total(self):
        # Never edit the consumer-generated good pact. The separate mutant is intentionally invalid
        # for this provider: a hypothetical checkout expects a string, not a JSON number.
        pact = json.loads(PACT_FILE.read_text(encoding="utf-8"))
        quote = next(row for row in pact["interactions"] if row["description"] == "a free-shipping quote")
        quote["response"]["body"]["total"] = "142.80"
        del quote["response"]["matchingRules"]["body"]["$.total"]
        pact["interactions"] = [quote]
        negative_dir = BUILD / "incompatible"
        negative_dir.mkdir(exist_ok=True)
        incompatible = negative_dir / PACT_FILE.name
        incompatible.write_text(json.dumps(pact, indent=2), encoding="utf-8")
        verifier = verifier_for(incompatible)
        with self.assertRaises(RuntimeError):
            verify_and_save(verifier, "incompatible-verification.json")
        # A server outage, state-handler failure, or empty verification cannot pass this check.
        results = verifier.results
        self.assertFalse(results["result"])
        self.assertEqual(1, len(results["errors"]))
        mismatches = results["errors"][0]["mismatch"]["mismatches"]
        self.assertEqual(1, len(mismatches))
        self.assertEqual("BodyMismatch", mismatches[0]["type"])
        self.assertEqual("$.total", mismatches[0]["path"])
