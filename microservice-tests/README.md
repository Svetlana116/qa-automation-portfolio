# microservice-tests

Resource-driven tests of [`pricing-service`](../pricing-service): discounts, tax, shipping,
rounding and input validation, with a real PostgreSQL database and a mocked carrier API.

## Run

```bash
./gradlew :microservice-tests:test
```

Docker must be running; nothing else has to be started. The build creates the service jar, and
Testcontainers builds the service image and starts it together with PostgreSQL and WireMock.

## How a test is written

One YAML file under [`src/test/resources/scenarios`](src/test/resources/scenarios) is one test:

```yaml
scenario: Order one cent below the free-shipping threshold pays the carrier rate
rule: shipping              # section of pricing-service/README.md the expectation comes from
prepare:                    # the complete state: tables and carrier answers start empty
  taxRates:
    - { region: DE, ratePercent: 19 }
  carrier:
    DE: { amount: 4.99 }
request:                    # sent to POST /api/v1/quotes as is
  region: DE
  items:
    - { sku: LAMP, unitPrice: 99.99, quantity: 1 }
expect:
  status: 200
  quote:
    subtotal: 99.99
    discount: 0.00
    tax: 19.00        # 19% of 99.99 = 18.9981 -> 19.00
    shipping: 4.99    # 99.99 < 100.00
    total: 123.98     # 99.99 + 19.00 + 4.99
  carrierCalls: 1
```

Adding a file adds a test; no Kotlin changes are needed.

| Section | Content |
|---|---|
| `prepare.taxRates`, `prepare.promoCodes` | rows inserted into the service database |
| `prepare.carrier` | answer of the carrier API per region: `amount`, `status`, `delayMs` |
| `request` | request body, free-form so that invalid input can be expressed |
| `expect.quote` | all five amounts; required for status 200 |
| `expect.error`, `expect.violations` | error code and messages for other statuses |
| `expect.carrierCalls` | how many times the carrier must have been called |

## Key decisions

- **Expected values are calculated, not captured.** Each file shows the arithmetic that leads from
  the rule to the number. "Today" is fixed at `2030-01-15` so that promo code validity is stable.
- **The runner protects the files from themselves.** An unknown key fails the load, a 200 scenario
  must state every amount, and a total that does not equal
  `subtotal - discount + tax + shipping` is rejected before the service is called.
- **Scenarios cannot influence each other.** Every scenario starts by emptying the tables and the
  carrier mock, so `prepare` is the whole state.
- **The real artifact is tested.** The service runs from its own Dockerfile, with its real SQL and
  HTTP client; only the carrier, a third party, is replaced.
- **A failure is diagnosable from the report.** The scenario file, request, response and the tail of
  the service log are attached.

## Coverage

| Group | Cases |
|---|---|
| `subtotal` | one item, several items, zero-priced item |
| `discounts` | percent and fixed codes, cap at subtotal, first and last valid day, expired, not started, unknown, minimum subtotal at and below the limit |
| `tax` | zero and fractional rates, rounding exactly at and just below half a cent, unknown region |
| `shipping` | threshold at, below and above by one cent, threshold after discount, carrier error, timeout, empty answer, outage with free shipping |
| `validation` | missing, null, zero, negative, minimum and maximum values, too many decimals, all violations reported together |
