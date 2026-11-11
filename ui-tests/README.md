# ui-tests

Browser tests of **OWASP Juice Shop** with Selenide: login, product search, basket and checkout.

## Run

```bash
docker compose up -d --wait juice-shop
./gradlew :ui-tests:test
```

Headless Chrome by default. To watch a run or use another browser:

```bash
./gradlew :ui-tests:test -Pheadless=false
./gradlew :ui-tests:test -Pbrowser=firefox
```

The shop address comes from `UI_BASE_URL`; defaults are in
[`application.properties`](src/test/resources/application.properties).

## Layout

| Path | Content |
|---|---|
| `src/main/kotlin/.../pages` | Page Objects and components (`Header`, `BasketPage.BasketRow`) |
| `src/main/kotlin/.../api` | REST client that prepares users, sessions and addresses |
| `src/main/kotlin/.../browser` | JUnit extension: browser setup, evidence on failure |
| `src/test/kotlin` | tests and the product data of the pinned image |

## Key decisions

- **Local headless Chrome, no grid.** A recruiter or a CI runner needs only a browser; there is no
  Selenium Grid or browser container to operate.
- **State through the API.** A test that checks the basket does not click through registration and
  login first. `Shop.openLoggedIn` puts the session where the front end keeps it, so the browser
  starts already logged in.
- **No sleeps.** Every wait is a condition: an element's text, a row count, the confirmation that an
  item reached the basket.
- **Evidence on any failure.** `BrowserExtension` attaches a screenshot, the page source and the URL
  whenever a test fails, including failures of plain assertions.
- **One retry, visible.** A UI test may be retried once; a test that passed only on retry is shown
  as flaky in the Allure report.

## Limits

- The checkout test ends at the payment step; no payment details are entered and no order is placed.
- The shop cannot delete customers, so each test registers a new unique one. They disappear when
  the container is recreated.
- Product names and prices are those of image `v20.4.0`; see
  [`Catalog`](src/test/kotlin/dev/qaportfolio/ui/Catalog.kt) when changing the tag.
