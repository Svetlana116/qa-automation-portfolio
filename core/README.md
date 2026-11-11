# core

Test infrastructure shared by `api-tests`, `ui-tests` and `microservice-tests`. It contains no
tests of a product, only unit tests of itself (`./gradlew :core:test`).

| Package | What it provides | Why it exists |
|---|---|---|
| `config` | `TestConfig`: system property → environment variable → `application.properties` | one visible order of precedence; a missing key fails instead of falling back |
| `http` | `ApiClient`: base for API controllers | the same timeouts, JSON mapping and Allure attachments for every call |
| `cleanup` | `Cleanup`: JUnit extension with deferred undo actions | a test removes exactly what it created, even when it fails |
| `data` | `IdSequence`: IDs unique within and across runs | in-memory systems keep data between local runs |
| `time` | `TestClock`: a fixed date for test data | no test depends on the calendar |
| `report` | `step`, `attachJson`, `attachText` | readable Allure steps from Kotlin lambdas |
| `json` | `Json`: the shared Jackson mapper | dates and nulls serialize the same way everywhere |
