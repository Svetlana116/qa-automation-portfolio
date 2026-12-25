# Brokerless Pact contract tests

A small independent checkout client consumes the real Spring Boot `pricing-service` HTTP API.
The client uses only `total` and `shipping` for checkout display and the stable `error` code
for a rejected quote. This is a demonstration consumer, not an existing production application.

## Contract lifecycle

1. `test_consumer.py` starts Pact's HTTP mock and exercises the actual adapter in
   `pricing_client.py`; successful consumer execution writes a V3 Pact file.
2. `run.sh` builds the actual provider JAR (or explicitly accepts a validated prebuilt artifact)
   and starts its existing Dockerfile with a fresh
   PostgreSQL 18 container in an isolated Compose project. The database is not published to the host.
   The provider must report healthy before verification begins.
3. `test_provider.py` uses Pact's native verifier to replay the generated file against that
   real HTTP provider. Provider state callbacks seed a 19% DE tax rate and ensure ZZ is absent,
   using fixed SQL inside the disposable database. Both interactions must actually be verified.
4. The negative control copies the generated contract into a separate directory and changes
   only the expected `total` from a JSON number to a string. The real provider must reject that
   contract through the verifier. The test asserts exactly one `BodyMismatch` at `$.total`;
   connection errors, failed state setup, or an unverified interaction cannot count as success.

| Interaction | Consumer requirement |
| --- | --- |
| Valid DE quote, 2 × 60 | `200`, JSON numeric `total` and `shipping` |
| Unsupported region ZZ | `422`, exact `UNKNOWN_REGION` code |
| Hypothetical string total (negative control) | Pact fails at `$.total` |

Only the fields the consumer depends on are contracted. Numeric matchers check types instead
of asserting every business calculation; the existing microservice scenario suite handles that.
The successful sample has a subtotal of 120, tax of 22.80, no discount or shipping and a total
of 142.80. It qualifies for free shipping, so no carrier service/stub is needed. The unknown
region fails before shipping. No Pact Broker, paid product, or external account is required.

## Run locally or in CI

Prerequisites: Python 3.12, Java 25, Docker with Compose v2, `curl`. From the repository root:

```bash
python -m venv contract-tests/.venv
source contract-tests/.venv/bin/activate
python -m pip install -r contract-tests/requirements.txt
bash contract-tests/run.sh
```

In CI, `USE_BUILT_PRICING_JAR=true bash contract-tests/run.sh` uses the exact current
workflow-attempt JAR transferred from the microservice job at `pricing-service/build/libs/pricing-service.jar`.
The runner validates archive integrity, the executable Spring Boot manifest, and the pricing application
and controller classes before building the provider image, then records the artifact SHA-256 in
`provider-jar.log`. CI separately verifies transferred artifact provenance. No implicit fallback or
silent build skip occurs if the artifact is absent or invalid. Local runs build by default.
Artifact structure controls can also run independently with `python -m unittest -v test_validate_provider_jar`
from `contract-tests/`.

The script uses a per-run Compose project, captures provider logs and removes the project and
its test database volume on exit. It uses a randomly published loopback provider port to avoid
conflicts with the other suites. To run the consumer alone without Docker or Java:

```bash
cd contract-tests
python -m unittest -v test_consumer
```

Evidence is generated under `contract-tests/build/`: `consumer.log`, `pacts/*.json`,
`compatible-verification.json`, `incompatible/*.json`, `incompatible-verification.json`,
`health.json`, `provider-jar.log`, `provider.log`, and `verification.log`. The incompatible result must show
`result: false` even on a successful overall test run; that is an expected and asserted
negative control, not a failing build. Generated evidence is not checked into source control.

This exercise shows local contract generation and verification, not a Pact Broker version matrix,
consumer deployment gating across separately released services, or exhaustive API testing.
Further reading: [Pact consumer testing](https://docs.pact.io/implementation_guides/python/docs/consumer)
and [provider verification](https://docs.pact.io/implementation_guides/python/docs/provider).
