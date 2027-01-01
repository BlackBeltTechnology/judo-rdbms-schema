# AGENTS.md — `judo-rdbms-schema-cli/src/test/java/hu/blackbelt/judo/rdbms/schema/cli`

Tests of the schema CLI: end-to-end runs through `SchemaCli.main`, executable-JAR smoke test and the `transformationMode` option.

| File | Purpose |
| --- | --- |
| `SchemaCliJarIT.java` | Failsafe IT on the JAR named by system property `schemaCli.jar`. `testClassIsEmbedded` loads listed classes with a platform-parent `URLClassLoader`. `testGenerateRunsFromExecutableJar` runs `generate` as a subprocess and asserts exit code 0. Uses the relative path `target/test-classes/models`. |
| `SchemaCliTest.java` | Tests run `SchemaCli.main` against a `RdbmsDatasourceFixture`: `testExecutionFromLocalDirectory`, `testExecutionFromClassLoader`, `testExecutionFromDbModelAndLocalDirectory`, `testApplyFromDB`. `testGeneration*` helpers run `generate`. `setup` opens a `FileInputStream` on the base model and never closes it. |
| `SchemaCliTransformationModeTest.java` | Tests the `transformationMode` option: listed in help for the three parameter interfaces, default `ZETA`, `etl` and ` ETL ` accepted, `epsilon` rejected by `parseTransformationMode` with `IllegalArgumentException`. |
