# Decisions

Short records of the choices that shape this repository, with the reason for each.

## 1. Every system under test runs locally

**Decision.** Petstore, Restful-Booker and Juice Shop run from pinned Docker images through
`docker compose`; `pricing-service` is built from this repository and started by Testcontainers.
No test talks to a public demo host.

**Why.** Public demo hosts are shared, rate-limited and reset at random, which makes a red build
meaningless. Pinned local images make a failure point at the tests or the product, and let anyone
reproduce a CI run on a laptop. Restful-Booker has no versioned image, so it is built from a pinned
upstream commit.

## 2. A purpose-built service for calculation tests

**Decision.** `microservice-tests` target `pricing-service`, a small Spring Boot service written for
this repository, instead of a public application.

**Why.** Calculation tests need a contract precise enough to derive expected values by hand:
rounding mode, inclusive thresholds, order of checks. Public demo applications do not document
that. Owning the service also allows a real database, a real outbound HTTP dependency and an
injectable clock. The service is deliberately small; the tests are the subject.

## 3. Resource-driven scenarios

**Decision.** Each calculation case is a YAML file with `prepare`, `request` and `expect` sections,
run by one parameterized test.

**Why.** The cases differ only in data. Keeping them as data makes a case reviewable by someone who
does not read Kotlin, makes adding a case a one-file change, and keeps the arithmetic next to the
expectation as comments. The runner guards against the usual weaknesses of the approach: unknown
keys are rejected, every amount must be stated, and a total that contradicts the other amounts is
rejected before the service is called.

## 4. Expected values come from the rules, never from the service

**Decision.** Expected amounts are calculated from `pricing-service/README.md` and written with the
calculation. Where a system deviates from its specification, the deviation is recorded as a
disabled contract test plus a test of the actual behaviour.

**Why.** A test whose expectation was copied from the system proves only that the system equals
itself. Recording deviations explicitly keeps the suite green without hiding the defect, and the
"actual behaviour" test fails the day an upgrade fixes it.

## 5. Selenide for the UI, state prepared through the API

**Decision.** UI tests use Selenide with Page Objects. Users, sessions and addresses are created
through the shop's REST API; only the behaviour under test goes through the browser.

**Why.** Selenide waits for conditions by default, which removes the main source of flaky UI tests
and all fixed sleeps. Preparing state through the API keeps each test short and makes a failure
mean what the test name says: the login form is exercised by the login tests, not by every test.

## 6. WireMock where it is honest

**Decision.** WireMock replaces the carrier API of `pricing-service`. It is not used in `ui-tests`.

**Why.** Juice Shop serves its front end and its API from one origin, so stubbing its back end would
need a proxy or request interception that tests the plumbing more than the product. The carrier API
is a genuine external dependency: mocking it is how error answers, timeouts and "must not be called"
are tested at all.

## 7. Configuration with one visible order of precedence

**Decision.** Every setting is resolved as system property → environment variable →
`application.properties`, and a missing key fails the run. Each system under test has its own
address variable.

**Why.** A default hidden in code is how tests end up running against the wrong environment
unnoticed. One documented order, and a loud failure, make the target of a run unambiguous.

## 8. Build logic in convention plugins, versions in one catalog

**Decision.** Shared build setup lives in `buildSrc` convention plugins; all versions are in
`gradle/libs.versions.toml`. Compiler warnings are errors and ktlint runs in CI.

**Why.** Each module's build file then states only what is specific to it. One catalog makes an
upgrade a one-line change and keeps modules on the same versions.

## 9. Current stable versions on an LTS JDK

**Decision.** JDK 25 (LTS), Kotlin 2.4, Gradle 9, JUnit 6, Rest Assured 6, Selenide 7, Allure 3,
Testcontainers 2, WireMock 3, Spring Boot 4. Versions were checked against Maven Central and each
project's compatibility notes, then confirmed by running the build.

**Why.** A portfolio should show the tools as they are used now. Two upgrades changed code:
Rest Assured 6 replaced HTTP client parameters with typed timeouts, and Allure 3 renamed its JUnit
adapter and attachment API. WireMock 4 and AssertJ 4 were still pre-release and were not used.

## 10. One report, published only when it should be

**Decision.** The three test jobs upload raw Allure results; one job merges them, adds trend history
from the `gh-pages` branch and publishes to GitHub Pages only for `main`. A single retry is allowed
for UI tests only.

**Why.** One report answers "what is the state of the product" in one place. Publishing only from
`main` keeps a pull request or the intentional demo failure from replacing the public report.
Limiting retries to one, in one module, keeps instability visible instead of averaged away.
