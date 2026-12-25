"""Generate a contract only after the checkout client exercises Pact's HTTP mock."""
from decimal import Decimal
from pathlib import Path
import unittest

from pact import Pact, match
from pricing_client import CheckoutQuoteClient, QuoteRejected

OUTPUT = Path(__file__).parent / "build" / "pacts"


class CheckoutConsumerTest(unittest.TestCase):
    def test_quote_and_unknown_region(self):
        pact = Pact("checkout-client", "pricing-service").with_specification("V3")
        items = [{"sku": "MUG", "unitPrice": 60, "quantity": 2}]
        (
            pact.upon_receiving("a free-shipping quote")
            .given("DE tax rate is configured")
            .with_request("POST", "/api/v1/quotes")
            .with_body({"region": "DE", "items": items}, content_type="application/json")
            .will_respond_with(200)
            # Consumer needs the final numeric amount and shipping cost, not provider internals.
            .with_body({"total": match.number(142.80), "shipping": match.number(0.0)},
                       content_type="application/json")
        )
        (
            pact.upon_receiving("a quote in an unsupported region")
            .given("ZZ tax rate is absent")
            .with_request("POST", "/api/v1/quotes")
            .with_body({"region": "ZZ", "items": items}, content_type="application/json")
            .will_respond_with(422)
            .with_body({"error": "UNKNOWN_REGION"}, content_type="application/json")
        )
        with pact.serve() as server:
            client = CheckoutQuoteClient(str(server.url))
            quote = client.quote("DE", items)
            self.assertEqual(Decimal("142.80"), quote.total)
            self.assertEqual(Decimal("0.0"), quote.shipping)
            with self.assertRaises(QuoteRejected) as rejected:
                client.quote("ZZ", items)
            self.assertEqual("UNKNOWN_REGION", rejected.exception.code)
        OUTPUT.mkdir(parents=True, exist_ok=True)
        pact.write_file(OUTPUT, overwrite=True)
