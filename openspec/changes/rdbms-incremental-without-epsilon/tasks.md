## 1. judo-rdbms-schema (rank 8)

- [x] 1.1 `transformationMode` (default `ZETA`) in `RdbmsIncrementalExecutionContextParameter`, the three mojos and the CLI.
- [x] 1.2 `RdbmsIncrementalGenerator` on `RdbmsIncrementalTransformation` + `Rdbms2LiquibaseIncrementalTransformation`;
      `IncrementalLiquibaseExecutor.getLiquibaseFromModel(.., TransformationMode)` and `executeIncremental(.., TransformationMode)`.
- [x] 1.3 Remove `judo-tatami-rdbms2liquibase-etl` (and the CLI's Epsilon dependencies); enforcer `bannedDependencies`.
- [x] 1.4 Tests (identical, applyable, review, ETL without add-on, no Epsilon on classpath, CLI option), spec delta,
      README note, `AGENTS.md` rows.
