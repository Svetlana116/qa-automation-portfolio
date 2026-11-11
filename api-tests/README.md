# api-tests

REST API tests with Rest Assured against two services:

- **Swagger Petstore v3**: CRUD, search, validation, boundaries, response schema.
- **Restful-Booker**: token authorization and a multi-step booking lifecycle.

## Run

```bash
docker compose up -d --wait petstore restful-booker
./gradlew :api-tests:test
```

Addresses come from `PETSTORE_BASE_URL` and `BOOKER_BASE_URL`, with defaults in
[`application.properties`](src/test/resources/application.properties).

## Layout

| Path | Content |
|---|---|
| `src/main/resources/openapi/petstore.json` | Petstore specification, committed once from the pinned image |
| `build/generated/openapi` | DTOs generated from it at build time (not committed) |
| `src/main/kotlin/.../petstore`, `.../booker` | endpoints, controllers, test data builders |
| `src/test/kotlin` | tests |
| `src/test/resources/schemas` | JSON Schemas for response validation |

## Key decisions

- **Controller + endpoints + DTO.** A controller method describes one call and returns the response;
  status codes and bodies are asserted in tests. `*Raw` methods accept any body so that invalid input
  can be sent without weakening the typed methods.
- **DTOs from a local specification.** The build never downloads a contract from a running service,
  so it is reproducible offline and a contract change is a reviewed diff of the JSON file.
- **Each test owns its data.** Petstore keeps data in memory and ships with sample records. Tests
  create what they need under unique IDs and delete exactly that; nothing is deleted by name or
  pattern.
- **Hand-written DTOs for Restful-Booker.** It publishes no machine-readable contract, so its DTOs
  and schema are written from its documentation.

## Specification deviations

Petstore 1.0.29 does not follow its own specification in these cases:

| Request | Specification | Actual |
|---|---|---|
| `POST /pet` without the required `name` | 400 or 422 | 200 |
| `POST /pet` with a `status` outside the enum | 400 or 422 | 200, value stored as is |
| `DELETE /store/order/{id}` for an unknown id | 404 | 200 |

Expectations are not adjusted to match. Each case appears twice in
[`PetstoreSpecDeviationsTest`](src/test/kotlin/dev/qaportfolio/api/petstore/PetstoreSpecDeviationsTest.kt):
a disabled test stating the contract, visible as skipped in the report, and a test pinning the
actual behaviour, which fails when an image upgrade changes it.

Restful-Booker has documented oddities that the tests follow as its contract: a successful delete
answers `201`, and bad credentials answer `200` with a `reason` instead of a token.
