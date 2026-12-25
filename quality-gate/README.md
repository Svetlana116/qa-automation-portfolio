# Report quality gate

The producer copies the XML and Allure output of each Gradle module into a separate namespace, writes a SHA-256 file inventory, and records the GitHub commit, run, attempt and demo flag. The collector compares these fields to its own Actions context, rejects extra or missing modules and duplicate identities, and recomputes file digests. It reconciles Allure status counts with raw JUnit test cases for every module, then checks the generated report again before publication.

| Gradle suite | Minimum test cases | Maximum skips (documented baseline) |
| --- | ---: | ---: |
| core | 13 | 0 |
| api-tests | 42 | 3 |
| ui-tests | 11 | 0 |
| microservice-tests | 44 | 0 |

These are reviewed coverage floors, not an upper limit or a claim that counts prove semantic coverage. Adapt them only with an explained suite change. Broken/failed normal runs, ambiguous retries, malformed results and partial reruns do not publish. On GitHub, choose **Re-run all jobs** to generate fresh evidence for every module for the same attempt. Diagnostic raw artifacts remain available when a run fails. Optional trend history is not treated as current test evidence.

The report is tied to its supporting data under the trusted workflow/runner model; hashes detect accidental mutation, not a malicious producer that can rewrite both files and manifest. The fixtures in `test_gate.py` exercise the gate, not the application. Run `python3 -Bm unittest discover -s quality-gate -v` from the repository root.
