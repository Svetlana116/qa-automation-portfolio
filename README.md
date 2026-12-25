# QA Automation Portfolio

[![CI](https://github.com/Svetlana116/qa-automation-portfolio/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Svetlana116/qa-automation-portfolio/actions/workflows/ci.yml)
[![Allure report](https://img.shields.io/badge/Allure-report-blue)](https://Svetlana116.github.io/qa-automation-portfolio/)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

Test automation for three kinds of systems in one Kotlin/Gradle repository: a **REST API**, a
**web UI** and a **microservice with a database and an external dependency**. Every system under
test runs locally in Docker, so the tests behave the same on a laptop and in CI and never depend on
somebody else's public host.

<!-- Screenshot of the published Allure report goes here after the first CI run on main:
![Allure report](docs/allure-report.png)
-->

## What is inside

| Module | What it tests | System under test | How it is tested |
|---|---|---|---|
| [`api-tests`](api-tests) | REST API | Swagger Petstore v3, Restful-Booker | Rest Assured, DTOs generated from OpenAPI, JSON Schema |
| [`ui-tests`](ui-tests) | Web UI | OWASP Juice Shop | Selenide, Page Object, headless Chrome |
| [`microservice-tests`](microservice-tests) | Business calculations and integrations | [`pricing-service`](pricing-service) (this repository) | Resource-driven scenarios, Testcontainers, WireMock |
| [`core`](core) | Shared infrastructure | Configuration, cleanup, and data utilities | JUnit; included in Allure |
| [`mutation-tests`](mutation-tests) | Can pricing scenarios detect realistic faults? | Three isolated, deliberately changed provider builds | Existing business assertions with unchanged fixtures |
| [`contract-tests`](contract-tests) | Checkout ↔ pricing HTTP compatibility | Consumer client and the real pricing service | Local Pact generation, provider replay, incompatible-contract control |
| [`ai-quality`](ai-quality) | Are structured test-result claims supported? | Offline examples and independent raw JUnit evidence | Deterministic verification; no live agent or API |
| [`quality-gate`](quality-gate) | Is this report complete and current? | Four Gradle modules and the generated HTML | JUnit/Allure cross-check and publication controls |

## Stack

Kotlin 2.4 · JDK 25 · Gradle 9 (Kotlin DSL, version catalog, convention plugins) · JUnit 6 ·
Rest Assured 6 · AssertJ · Selenide 7 · Testcontainers 2 · WireMock 3 · OpenAPI Generator ·
Allure 3 · Spring Boot 4 (system under test) · ktlint · GitHub Actions

## Architecture

```mermaid
flowchart LR
    subgraph repo["This repository"]
        core["core<br/>config · HTTP client · cleanup · Allure steps"]
        api["api-tests"]
        ui["ui-tests"]
        ms["microservice-tests"]
        pricing["pricing-service<br/>(Spring Boot)"]
        api --> core
        ui --> core
        ms --> core
    end

    subgraph compose["docker compose"]
        petstore["Petstore v3"]
        booker["Restful-Booker"]
        juice["Juice Shop"]
    end

    subgraph tc["Testcontainers"]
        pricingc["pricing-service image"]
        pg[("PostgreSQL")]
        wm["WireMock<br/>(carrier API)"]
        pricingc --> pg
        pricingc --> wm
    end

    api -- HTTP --> petstore
    api -- HTTP --> booker
    ui -- "headless Chrome" --> juice
    ms -- HTTP --> pricingc
    ms -. "seed data, stubs" .-> pg
    ms -.-> wm
    pricing -. "built into" .-> pricingc

    core & api & ui & ms --> allure["One Allure report<br/>core · API · UI · microservice"]
```

## Run it in two minutes

You need **JDK 25** and **Docker** (Docker Desktop on Windows/macOS). Chrome is needed for the UI
tests only.

```bash
docker compose up -d --wait      # Petstore, Restful-Booker, Juice Shop
./gradlew test                   # all modules
./gradlew allureReport           # build/reports/allure-report/allureReport/index.html
docker compose down
```

On Windows use `gradlew.bat` instead of `./gradlew`; everything else is the same.

One module at a time:

| Command | Needs `docker compose up` |
|---|---|
| `./gradlew :api-tests:test` | `petstore`, `restful-booker` |
| `./gradlew :ui-tests:test` | `juice-shop` |
| `./gradlew :microservice-tests:test` | nothing: Testcontainers starts everything |

Useful switches:

| Switch | Effect |
|---|---|
| `-Pheadless=false` | watch the browser while UI tests run |
| `-Pbrowser=firefox` | another browser for UI tests |
| `-PdemoFailure=true` | include the tests that fail on purpose (see below) |
| `PETSTORE_BASE_URL`, `BOOKER_BASE_URL`, `UI_BASE_URL` | point a module at another address (see [`.env.example`](.env.example)) |

## Where to look

| Skill | Where to see it |
|---|---|
| API client design: controller + endpoints + DTO | [`PetController`](api-tests/src/main/kotlin/dev/qaportfolio/api/petstore/PetController.kt), [`ApiClient`](core/src/main/kotlin/dev/qaportfolio/core/http/ApiClient.kt) |
| DTOs generated from a committed OpenAPI spec | [`api-tests/build.gradle.kts`](api-tests/build.gradle.kts) |
| Negative and boundary API cases | [`PetNegativeTest`](api-tests/src/test/kotlin/dev/qaportfolio/api/petstore/PetNegativeTest.kt), [`StoreOrderTest`](api-tests/src/test/kotlin/dev/qaportfolio/api/petstore/StoreOrderTest.kt) |
| Authorization, parameterized over operations | [`BookingAuthorizationTest`](api-tests/src/test/kotlin/dev/qaportfolio/api/booker/BookingAuthorizationTest.kt) |
| Reporting a product defect instead of bending the test | [`PetstoreSpecDeviationsTest`](api-tests/src/test/kotlin/dev/qaportfolio/api/petstore/PetstoreSpecDeviationsTest.kt) |
| Test data that is unique, reproducible and cleaned up | [`IdSequence`](core/src/main/kotlin/dev/qaportfolio/core/data/IdSequence.kt), [`Cleanup`](core/src/main/kotlin/dev/qaportfolio/core/cleanup/Cleanup.kt) |
| Page Object with components, no sleeps | [`BasketPage`](ui-tests/src/main/kotlin/dev/qaportfolio/ui/pages/BasketPage.kt), [`CheckoutPages`](ui-tests/src/main/kotlin/dev/qaportfolio/ui/pages/CheckoutPages.kt) |
| Preparing UI state through the API | [`ShopApi`](ui-tests/src/main/kotlin/dev/qaportfolio/ui/api/ShopApi.kt), [`Shop`](ui-tests/src/main/kotlin/dev/qaportfolio/ui/pages/Shop.kt) |
| Screenshot and page source on any failure | [`BrowserExtension`](ui-tests/src/main/kotlin/dev/qaportfolio/ui/browser/BrowserExtension.kt) |
| Resource-driven tests: a new file is a new test | [`scenarios/`](microservice-tests/src/test/resources/scenarios), [`ScenarioRunner`](microservice-tests/src/main/kotlin/dev/qaportfolio/microservice/scenario/ScenarioRunner.kt) |
| Expected values derived from a documented rule | [`pricing-service/README.md`](pricing-service/README.md), [`tax/rounds-half-up.yaml`](microservice-tests/src/test/resources/scenarios/tax/rounds-half-up.yaml) |
| Service + database + mocked dependency in containers | [`PricingEnvironment`](microservice-tests/src/main/kotlin/dev/qaportfolio/microservice/env/PricingEnvironment.kt) |
| Configuration without hidden defaults | [`TestConfig`](core/src/main/kotlin/dev/qaportfolio/core/config/TestConfig.kt) |
| Build logic: version catalog, convention plugins | [`gradle/libs.versions.toml`](gradle/libs.versions.toml), [`buildSrc`](buildSrc/src/main/kotlin) |
| CI: parallel jobs, one report, history, least privilege | [`.github/workflows/ci.yml`](.github/workflows/ci.yml) |

Why things are built this way: [`docs/DECISIONS.md`](docs/DECISIONS.md).

## Continuous integration

[`ci.yml`](.github/workflows/ci.yml) runs on every push and pull request, once a day, and on demand:

- The Gradle jobs record JUnit and Allure evidence for the core, API, UI and pricing integration suites.
- Separate jobs run code style, secret scanning, offline evidence controls, the Pact pair and the pricing mutation campaign. These checks have their own results and are **not added** to the Gradle test count.
- The report compares the commit, run and attempt, module inventory, unmodified raw files, suite counts and skip budgets. Its final Allure statistics must match raw results; inspect `evidence.json` in the report. Ambiguous retries are rejected rather than counted as a clean run.
- Only a successful non-demo push or scheduled run for the current `main` SHA can deploy. Branches and pull requests cannot deploy. Missing or contradictory evidence fails the gate and the previous public report stays in place. On a partial rerun, use **Re-run all jobs** to produce one coherent attempt.

### Demonstrate a failure

Start a manual run with **demo_failure** checked, or run `./gradlew test -PdemoFailure=true`. Two intentionally failing tests (API and UI) demonstrate diagnostic attachments. Raw test artifacts stay available; a demo run can produce a downloadable report if its evidence reconciles, but never replaces the public one.

### Publishing setup (repository owner, once after adopting this workflow)

Keep default workflow permissions read-only. In **Settings → Pages → Build and deployment → Source** select **GitHub Actions** and restrict the `github-pages` deployment environment to `main`. The publishing job alone requests Pages write and OIDC permissions. Retain the existing site until a green run deploys; there is no need to delete the historical branch. See [GitHub's publishing-source guide](https://docs.github.com/en/pages/getting-started-with-github-pages/configuring-a-publishing-source-for-your-github-pages-site).

## Known limits

- The UI checkout test stops at the payment step and does not place an order.
- Juice Shop has no API to delete a customer, so UI test users stay in the container until it is
  recreated. Every test uses a new unique user, so runs do not affect each other.
- Petstore deviates from its own specification in three places. They are documented as tests, see
  [`api-tests`](api-tests#specification-deviations).

## License

[MIT](LICENSE). The systems under test are third-party open-source projects with their own licenses;
none of their code is part of this repository.
