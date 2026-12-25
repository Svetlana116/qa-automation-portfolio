# QA Automation Portfolio | Kotlin & JUnit

[![CI](https://github.com/Svetlana116/qa-automation-portfolio/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Svetlana116/qa-automation-portfolio/actions/workflows/ci.yml)
[![Allure report](https://img.shields.io/badge/Allure-report-blue)](https://svetlana116.github.io/qa-automation-portfolio/)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

I built this Kotlin framework to test REST APIs, browser workflows, and a Spring Boot pricing service.
All four applications run locally in Docker, so I can reproduce CI failures without a shared demo server.
For pricing, I use PostgreSQL for tax and discount data and WireMock to simulate carrier outages.

## CI results · December 25, 2026

**94 passed · 3 skipped · 0 failed · 0 broken** across 97 test cases in Allure.
All six jobs passed in [GitHub Actions run #45](https://github.com/Svetlana116/qa-automation-portfolio/actions/runs/51781570124)
on [`ee8be5f`](https://github.com/Svetlana116/qa-automation-portfolio/commit/ee8be5fcc56220b7ff4c367a5f6844de05987d50).

[Allure report for the latest published run](https://svetlana116.github.io/qa-automation-portfolio/) ·
[December 25 snapshot](https://github.com/Svetlana116/qa-automation-portfolio/blob/f48ac31daf998f3936d4b1dec161f542fc7abec3/summary.json) ·
[Results by test](https://github.com/Svetlana116/qa-automation-portfolio/blob/f48ac31daf998f3936d4b1dec161f542fc7abec3/data/behaviors.json)

| Suite | Passed | Skipped | What the tests verify |
| --- | ---: | ---: | --- |
| [REST API](api-tests) | 39 | 3 | Petstore contracts, booking lifecycle, and authorization |
| [Web UI](ui-tests) | 11 | 0 | Login, search, basket totals, and checkout through the payment screen in OWASP Juice Shop |
| [Pricing service](microservice-tests) | 44 | 0 | Discounts, tax rounding, shipping thresholds, carrier failures, and input validation |

**Why three tests were skipped.** Petstore 1.0.29 returns HTTP 200 when creating a pet without
a required `name`, creating one with an invalid `status`, or deleting an order that doesn't exist.
I marked the three [contract tests](api-tests/src/test/kotlin/dev/qaportfolio/api/petstore/PetstoreSpecDeviationsTest.kt)
with `@Disabled` and documented the [expected responses](api-tests/README.md#specification-deviations).
Three companion tests verified the current behavior. All three passed. If a Petstore upgrade fixes
a defect, the companion test fails, signaling that the contract test can be re-enabled.

The [evidence gate](quality-gate) now includes the 13 core tests that were absent from that historical Allure snapshot. [Run #46's report job](https://github.com/Svetlana116/qa-automation-portfolio/actions/runs/51822042719/job/160211656182) reconciled 107 passed and 3 skipped across four modules. The extra 13 are existing tests, not newly discovered coverage.

## Beyond green test counts

| Question | Check and evidence |
| --- | --- |
| Would existing scenarios catch a pricing defect? | [Mutation campaign](mutation-tests): inject three isolated source changes, run unchanged business scenarios, and distinguish a killed mutant from an infrastructure failure. |
| Can checkout still consume the pricing response? | [Brokerless Pact](contract-tests): generate the contract from two client interactions, replay it against the exact tested service JAR, then reject a deliberately incompatible type. |
| Is a specific agent claim supported by this CI attempt? | [Offline verifier](ai-quality): compare a structured claim with independent run identity and raw JUnit records. Synthetic fixtures test the verifier, not the quality of a live model. |
| Does this HTML describe this commit? | [Quality gate](quality-gate): verify all four modules by run, attempt, SHA, individual test identity and outcome, then reconcile the rendered totals. |

## Engineering decisions

### Verify when checkout can skip the carrier API

The [pricing rules](pricing-service/README.md) grant free shipping when the discounted subtotal
reaches 100.00. Checking only the total would miss an unnecessary carrier call that could delay checkout.

| Scenario | Shipping charge | Expected carrier calls |
| --- | ---: | ---: |
| [99.99, one cent below the threshold](microservice-tests/src/test/resources/scenarios/shipping/one-cent-below-threshold.yaml) | 4.99 | 1 |
| [100.00, exactly at the threshold](microservice-tests/src/test/resources/scenarios/shipping/exactly-at-threshold.yaml) | 0.00 | 0 |
| [105.00 before a 10.00 discount](microservice-tests/src/test/resources/scenarios/shipping/threshold-uses-discounted-amount.yaml) | 4.99 | 1 |

The [scenario runner](microservice-tests/src/main/kotlin/dev/qaportfolio/microservice/scenario/ScenarioRunner.kt) resets PostgreSQL and WireMock between
cases, then checks the response and the call count. A [carrier timeout](microservice-tests/src/test/resources/scenarios/shipping/carrier-timeout.yaml)
must produce `503 CARRIER_UNAVAILABLE`. An [eligible order](microservice-tests/src/test/resources/scenarios/shipping/carrier-outage-does-not-affect-free-shipping.yaml)
still ships free during an outage.

Each case is a YAML file. The [loader](microservice-tests/src/main/kotlin/dev/qaportfolio/microservice/scenario/ScenarioLoader.kt) rejects unknown fields
and inconsistent expected totals before calling the service. Adding a case requires no Kotlin changes.

### Check what happens after a rejected API request

[BookingAuthorizationTest](api-tests/src/test/kotlin/dev/qaportfolio/api/booker/BookingAuthorizationTest.kt) covers `PUT`, `PATCH`,
and `DELETE` with missing and forged tokens. Each case checks for HTTP 403, reads the booking back,
and compares it with the original. This catches a service that rejects a request after changing data.

For Petstore, [Gradle generates Kotlin models](api-tests/build.gradle.kts) from a versioned OpenAPI
spec. [Negative tests](api-tests/src/test/kotlin/dev/qaportfolio/api/petstore/PetNegativeTest.kt) also send raw payloads to exercise
inputs that typed models would prevent.

### Keep browser failures easy to diagnose

The [checkout test](ui-tests/src/test/kotlin/dev/qaportfolio/ui/CheckoutTest.kt) creates a customer,
session, and address through the [shop API](ui-tests/src/main/kotlin/dev/qaportfolio/ui/api/ShopApi.kt). Selenide Page Objects then
drive the basket, address selection, and delivery steps. The test stops at the payment screen
without placing an order.

A [JUnit extension](ui-tests/src/main/kotlin/dev/qaportfolio/ui/browser/BrowserExtension.kt) closes the browser after each test.
On failure, it attaches the screenshot, page source, and URL to Allure when a browser is available.

## Architecture

Kotlin 2.4 · JUnit 6 · Gradle 9 · REST Assured 6 · Selenide 7 · Spring Boot 4 · Testcontainers 2 ·
WireMock 3 · Allure Java 3 · Allure Report 2

```mermaid
flowchart TD
    core["Shared Kotlin test infrastructure"]
    core --> api["REST Assured"]
    core --> ui["Selenide"]
    core --> ms["JUnit pricing scenarios"]
    subgraph compose["Docker Compose"]
        pet["Petstore"]
        book["Restful-Booker"]
        shop["Juice Shop"]
    end
    subgraph tc["Testcontainers"]
        pricing["Pricing service"]
        db[("PostgreSQL")]
        carrier["WireMock carrier API"]
        pricing --> db
        pricing --> carrier
    end
    api --> pet
    api --> book
    ui --> shop
    ms --> pricing
```

The shared [`core`](core) module provides an [HTTP client](core/src/main/kotlin/dev/qaportfolio/core/http/ApiClient.kt),
[test data IDs](core/src/main/kotlin/dev/qaportfolio/core/data/IdSequence.kt), and [cleanup utilities](core/src/main/kotlin/dev/qaportfolio/core/cleanup/Cleanup.kt)
for the test suites. The [Gradle conventions](buildSrc/src/main/kotlin/portfolio.test-conventions.gradle.kts)
disable test result caching and clear old Allure results before each run.

[Design decisions](docs/DECISIONS.md) · [Dependency versions](gradle/libs.versions.toml) ·
[Container setup](microservice-tests/src/main/kotlin/dev/qaportfolio/microservice/env/PricingEnvironment.kt)

## Run locally

Use **JDK 25** and **Docker with Compose**. The UI suite also needs Chrome by default.
On Windows, replace `./gradlew` with `gradlew.bat`.

Run the pricing scenarios on their own. Testcontainers builds the service image and starts its dependencies.

```bash
./gradlew :microservice-tests:test
```

Run the full suite and generate the report from the repository root.

```bash
docker compose up -d --wait
./gradlew test
./gradlew allureReport
docker compose down
```

To view the report, serve `build/reports/allure-report/allureReport` over HTTP.
With Python 3 installed, run the command below and open `http://127.0.0.1:8000/`.

```bash
python3 -m http.server 8000 --bind 127.0.0.1 --directory build/reports/allure-report/allureReport
```

| Task | Command |
| --- | --- |
| Run the API suite | `docker compose up -d --wait petstore restful-booker` then `./gradlew :api-tests:test` |
| Run the UI suite | `docker compose up -d --wait juice-shop` then `./gradlew :ui-tests:test` |
| Watch the browser | `./gradlew :ui-tests:test -Pheadless=false` |
| Use Firefox | `./gradlew :ui-tests:test -Pbrowser=firefox` |

Override service URLs with `PETSTORE_BASE_URL`, `BOOKER_BASE_URL`, or `UI_BASE_URL`
(see [`.env.example`](.env.example)). Juice Shop retains test accounts until you recreate its
container. Each test that needs a customer creates a new one.

## Continuous integration

The [GitHub Actions workflow](.github/workflows/ci.yml) runs on pushes, pull requests, a daily schedule, and manual dispatch. Gradle jobs run the API, UI, pricing and core suites. Separate jobs handle code style, source-history secret scanning, mutation testing, Pact and offline evidence controls; these do not inflate the Allure totals.

Only the [UI suite](ui-tests/build.gradle.kts) permits a retry, limited to one per test. The report job requires fresh evidence from every module, checks each JUnit test against Allure, restores optional trend history and verifies the rendered statistics. Raw evidence and the exact final site are scanned for secrets before upload. Ambiguous retries are rejected rather than counted as a clean run. After a partial CI rerun, choose **Re-run all jobs** to produce one coherent attempt.

Only the deployment job has Pages write permission. A successful non-demo push or scheduled run of the current `main` may replace the public report. Branches and PRs cannot deploy. A missing, stale or rejected report leaves the previous public deployment intact.

<details>
<summary>Inspect an intentional failure</summary>

Run the workflow manually with `demo_failure` enabled to include one failing API test and one
failing UI test. If all evidence reconciles, download the `allure-report-<attempt>` artifact to inspect HTTP exchanges and browser
evidence. These demos are excluded from normal runs and never replace the public report.

To reproduce both failures locally, start the Compose services and run
`./gradlew test --continue -PdemoFailure=true`, then `./gradlew allureReport`.

</details>

<details>
<summary>Publish reports from a fork</summary>

Keep default workflow permissions read-only. For native deployment, select **Settings → Pages → Build and deployment → Source → GitHub Actions**, restrict the `github-pages` environment to `main`, then use a green eligible main run. Existing sites need not delete the legacy branch. [GitHub publishing-source guide](https://docs.github.com/en/pages/getting-started-with-github-pages/configuring-a-publishing-source-for-your-github-pages-site).
Update the live report link and badges to point to your fork.

</details>

## License

[MIT](LICENSE) covers the code in this repository. Third-party applications retain their own licenses.
