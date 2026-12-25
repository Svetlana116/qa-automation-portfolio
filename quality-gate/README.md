# Report quality gate

The producer copies the XML and Allure output of each Gradle module into a separate namespace, writes a SHA-256 file inventory, and records the GitHub commit, run, attempt and demo flag. The collector compares these fields to its own Actions context, rejects extra or missing modules and duplicate identities, and recomputes file digests. It reconciles the exact Allure test identity and normalized status with each raw JUnit testcase for every module, then checks generated report counts again before publication. Equal aggregate counts cannot conceal exchanged test outcomes.

| Gradle suite | Minimum test cases | Maximum skips (documented baseline) |
| --- | ---: | ---: |
| core | 13 | 0 |
| api-tests | 42 | 3 |
| ui-tests | 11 | 0 |
| microservice-tests | 44 | 0 |

These are reviewed coverage floors, not an upper limit or a claim that counts prove semantic coverage. Adapt them only with an explained suite change. Broken/failed normal runs, ambiguous retries, malformed results and partial reruns do not publish. On GitHub, choose **Re-run all jobs** to generate fresh evidence for every module for the same attempt. Diagnostic raw artifacts remain available when a run fails. Optional trend history is not treated as current test evidence.

The report is tied to its supporting data under the trusted workflow/runner model; hashes detect accidental mutation, not a malicious producer that can rewrite both files and manifest. The fixtures in `test_gate.py` exercise the gate, not the application. Run `python3 -Bm unittest discover -s quality-gate -v` from the repository root.

### Test identity contract

Gradle records the exact class and testcase display name in JUnit XML. For ordinary Allure results, the key is the unique `testClass` label plus the exact result `name`. For JUnit Jupiter parameterized invocations, Allure prepends the method and short argument type signature to the Gradle display name. The gate removes this prefix only when the Allure `UniqueId` parameter identifies a matching class/method template and positive invocation index and the prefix agrees with its signature. The remaining display name must match JUnit exactly; duplicate normalized keys, duplicate template invocation IDs, ambiguous/missing labels, unmatched prefixes, or unknown tests fail closed. No fuzzy suffix matching or count-only fallback is permitted. Allure `broken` maps to the JUnit failure/error bucket; all other statuses must match directly.

### Public report hygiene

Selenide used to put a disposable local Juice Shop session value into generated Allure step names. The source now writes browser storage without recording the sensitive command arguments. Restful-Booker calls carrying credentials or session cookies keep their HTTP bodies/parameters out of Allure.

Gitleaks runs at two boundaries without an allowlist:

1. Scan the full ancestry of the checked-out source commit (`git log HEAD`, full fetch), including merged code. Push and PR jobs each check their own revision. Unrelated, orphan histories such as the independently generated legacy `gh-pages` site are not source ancestors.
2. Scan every worker's raw Gradle evidence before upload, and scan the actual generated site before it is uploaded or considered for deployment. A finding prevents release; logs list rule, path and line without printing the matched text.

The previously published historical site was not rewritten by this change. Its previous findings were fixture session values from disposable localhost test containers, not credentials for the repository or a production system.
