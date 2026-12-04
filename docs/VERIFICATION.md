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

## Blocking conditions and open verification

`mvn` is not installed in this environment. Running `bash ./mvnw -v` failed with `wget: Failed to fetch https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.16/apache-maven-3.9.16-bin.zip`. Consequently the new version has not been compiled with dependencies, run through JUnit, or started against MySQL. The new schema mapping and pessimistic locking behavior have not been validated against MySQL. ReproOS RC13 has not been executed or changed.

Required next commands (JDK 17, local Maven):

1. `mvn -B test` — review actual Surefire reports.
2. After configuring the dedicated database, `mvn -B -Dtest=MarketClaimMySqlIT test`.
3. In WSL/Linux, run the single-case evidence script and validate the exit code and reports.
4. Use the actual ReproOS RC13 interface to perform controlled experiments. Keep negative results and environment failures distinct from reproduced business failures.

Do not present new tests as passing or claim real fault reproduction until verified locally.
