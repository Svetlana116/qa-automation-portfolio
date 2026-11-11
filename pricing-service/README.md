# pricing-service

A small Spring Boot service that prices an order. It is **the system under test** of
[`microservice-tests`](../microservice-tests), not a test module: it exists so that the tests have a
service with a documented contract, a database and an external dependency.

This document is the contract. The expected values in the test scenarios are calculated from the
rules below, never copied from the service's answers.

## API

`POST /api/v1/quotes`

```json
{
  "region": "DE",
  "promoCode": "SAVE10",
  "items": [
    { "sku": "MUG", "unitPrice": 12.50, "quantity": 4 }
  ]
}
```

`200 OK`

```json
{ "subtotal": 50.00, "discount": 5.00, "tax": 8.55, "shipping": 4.99, "total": 58.54 }
```

Errors share one shape:

```json
{ "error": "VALIDATION_FAILED", "message": "Quote request is invalid", "violations": ["region is required"] }
```

## Calculation rules

All amounts are money with 2 decimal places. Whenever a rule produces more decimals, the result is
rounded **half up** (`0.525 -> 0.53`).

A request can fail at four points, checked in this order: validation, tax rate of the region,
promo code, carrier. The first failure ends the request.

### Validation

| Field | Rule |
|---|---|
| `region` | required, not blank |
| `promoCode` | optional; when present, not blank |
| `items` | required, 1 to 100 entries |
| `items[].sku` | required, not blank |
| `items[].unitPrice` | required, `0.00` to `1000000.00`, at most 2 decimal places |
| `items[].quantity` | required, `1` to `1000` |

A request that breaks any rule gets `400 VALIDATION_FAILED`, and `violations` lists **every** broken
rule, not only the first. A body that is not parseable JSON gets `400 MALFORMED_REQUEST`.

### Subtotal

`subtotal = sum of unitPrice x quantity over all items`

### Discount

Without a promo code the discount is `0.00`. A promo code comes from the `promo_code` table:

| Check | Failure |
|---|---|
| the code exists | `422 PROMO_NOT_FOUND` |
| today is within `valid_from`..`valid_until`, both inclusive | `422 PROMO_NOT_ACTIVE` |
| `subtotal >= min_subtotal` | `422 PROMO_MIN_SUBTOTAL_NOT_REACHED` |

| Kind | Discount |
|---|---|
| `PERCENT` | `subtotal x amount / 100` |
| `FIXED` | `min(amount, subtotal)`: a discount never makes the order negative |

### Tax

The tax rate (percent) of the region comes from the `tax_rate` table.
A region without a rate gets `422 UNKNOWN_REGION`.

`tax = (subtotal - discount) x rate / 100`

Shipping is not taxed.

### Shipping

Let `discounted = subtotal - discount`.

- `discounted >= 100.00` (the free-shipping threshold, inclusive): shipping is `0.00` and the carrier
  is **not** called, so a carrier outage cannot block large orders.
- otherwise: shipping is the rate returned by the external carrier API,
  `GET {carrier}/rates?region=XX` -> `{"amount": 4.99}`.

If the carrier answers with an error, answers later than the timeout (2 s) or answers without a
usable amount, the request gets `503 CARRIER_UNAVAILABLE`.

### Total

`total = subtotal - discount + tax + shipping`

## Configuration

| Property | Environment variable | Default | Meaning |
|---|---|---|---|
| `spring.datasource.url` | `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/pricing` | PostgreSQL database |
| `pricing.free-shipping-threshold` | `PRICING_FREE_SHIPPING_THRESHOLD` | `100.00` | free-shipping threshold |
| `pricing.carrier.base-url` | `PRICING_CARRIER_BASE_URL` | `http://localhost:8089` | carrier API |
| `pricing.carrier.timeout` | `PRICING_CARRIER_TIMEOUT` | `2s` | carrier connect and read timeout |
| `pricing.clock.fixed` | `PRICING_CLOCK_FIXED` | empty | ISO-8601 instant that freezes "today"; empty means the system clock |

The schema (`src/main/resources/schema.sql`) is created on startup. The service ships no data:
tax rates and promo codes are whatever is in the tables.

## Build and run

```bash
./gradlew :pricing-service:bootJar
docker build -t pricing-service pricing-service
```

The tests do this themselves: `./gradlew :microservice-tests:test` builds the jar, builds the image
from this `Dockerfile` and starts it with PostgreSQL and a mocked carrier.

## Design notes

- **Fixed clock as configuration.** Promo validity depends on "today". Making the clock injectable
  lets tests check the first and last valid day without waiting for a date or rewriting data.
- **Validation in plain code.** The limits are few and are part of the contract, so they live in one
  readable class (`QuoteValidator`) instead of annotations spread over DTOs.
- **`BigDecimal` end to end.** Amounts never pass through binary floating point, from JSON to SQL.
