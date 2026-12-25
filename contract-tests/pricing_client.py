"""Small checkout adapter: the consumer of this contract, separate from its tests."""
from dataclasses import dataclass
from decimal import Decimal
import json
from urllib.error import HTTPError
from urllib.request import Request, urlopen


@dataclass(frozen=True)
class CheckoutQuote:
    total: Decimal
    shipping: Decimal


class QuoteRejected(Exception):
    def __init__(self, code: str):
        self.code = code
        super().__init__(code)


class CheckoutQuoteClient:
    def __init__(self, base_url: str):
        self.base_url = base_url.rstrip("/")

    def quote(self, region: str, items: list[dict]) -> CheckoutQuote:
        request = Request(
            self.base_url + "/api/v1/quotes",
            data=json.dumps({"region": region, "items": items}).encode(),
            headers={"Content-Type": "application/json", "Accept": "application/json"},
            method="POST",
        )
        try:
            with urlopen(request, timeout=5) as response:
                payload = json.load(response, parse_float=Decimal, parse_int=Decimal)
        except HTTPError as error:
            if error.code == 422:
                with error:
                    code = json.load(error)["error"]
                if not isinstance(code, str):
                    raise ValueError("Quote error code must be a string")
                raise QuoteRejected(code) from error
            raise
        total, shipping = payload["total"], payload["shipping"]
        if not isinstance(total, Decimal) or not isinstance(shipping, Decimal):
            raise ValueError("Quote amounts must be JSON numbers")
        return CheckoutQuote(total=total, shipping=shipping)
