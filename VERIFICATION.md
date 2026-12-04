# Verification record — 2026-12-04

## Uploaded baseline evidence

The user's original `campus-task-api-main.zip` contains five Surefire XML reports. Parsed totals: 26 tests, 0 failures, 0 errors, 0 skipped. These are historical baseline results, not reruns of the new version.

## Checks actually completed on the updated source

- OpenJDK 21 javac parser (`JavacTask.parse`, `--release 17`, `-proc:none`): 66 Java files; 0 syntax errors. This does not perform dependency resolution, type checking or compilation.
- POM parsed successfully as XML; no duplicate Java fully qualified file/type paths detected.
- Counted 49 regular `@Test` methods and 8 explicit MySQL integration `@Test` methods (57 in total). Test counts are source counts, not execution results.
- Original `src/main/java/com/an/campustaskapi/task/` Java files compared byte-for-byte with the uploaded ZIP: no changes.
- Datasource password uses an environment placeholder; JWT secret is supplied externally. No local runtime configuration exported.
- `bash -n scripts/run-reproos-case.sh` passed. This does not validate an actual test execution.
- `git diff --check` passed.

## Subsequent local execution evidence (2026-12-04, UTC+08:00)

The source package was tested on the user's Windows 11 machine with JDK 17.0.21.1 and Maven 3.9.16. The results below are transcribed from the supplied Maven console logs, not independently rerun in the authoring environment.

| Command | Tests | Failures | Errors | Skipped | Maven total time | Finished |
|---|---:|---:|---:|---:|---|---|
| `mvn -B test` | 49 | 0 | 0 | 0 | 14.947 s | 17:21:28 |
| `mvn -B -Dtest=MarketClaimMySqlIT test` | 8 | 0 | 0 | 0 | 13.585 s | 17:32:40 |

Both invocations reported `BUILD SUCCESS`. The initial Java 25 run failed because the bundled Byte Buddy version did not support that JVM. Re-running on Java 17 resolved the compatibility issue. Initial MySQL test startup failed due to a missing test password; after configuring the dedicated test account the suite passed.

The MySQL run connected via HikariCP, created InnoDB tables and the composite unique constraint `uk_claim_posting_user`, and exercised actual SQL updates and row locks. A concurrent duplicate insert was rejected by MySQL (error 1062); the integration suite nevertheless passed all assertions. This is evidence of an expected handled conflict, not a reproduced application fault.

The eight integration cases are listed in `REPROOS.md`. These results establish a Windows functional and integration-test baseline. No raw credentials or private console logs are included here. The total of 57 tests refers to two separate runs. Build times are not application throughput or performance measurements.

## Remaining verification and limitations

- Actual HTTP server end-to-end JWT authentication has not been established by these test logs.
- Long-running stress tests, production deployment, and migration of existing data remain unverified.
- WSL/Linux single-case evidence script has not yet been exercised against this application in the supplied logs.
- ReproOS RC13 integration, controlled scheduling perturbation, and perf/JFR fault diagnosis remain unverified. No claim of actual intermittent-failure reproduction is made.
- Before sharing evidence, inspect and redact credentials, generated security passwords, personal paths and tokens. Preserve original evidence privately.
