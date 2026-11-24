## Why

Module-level slice (group 4, rank 8) of the multi-module change `openspec/changes/rdbms-incremental-without-epsilon`
in the judo-ng superproject (JNG-6446). The schema tooling (`-incremental`, `-maven-plugin`, `-cli`) pulled Epsilon
through `judo-tatami-rdbms2liquibase-etl` (and, in the CLI, through explicit Epsilon dependencies) only to run the
incremental diff and the RDBMS-to-Liquibase transformations. Both now run in plain Java: the diff in
`RdbmsIncrementalTransformation` (judo-meta-rdbms) and the Liquibase generation in the Zeta engine of
`judo-tatami-rdbms2liquibase` (judo-tatami-base).

## What Changes

- `RdbmsIncrementalGenerator.RdbmsIncrementalExecutionContextParameter` gets `transformationMode` (default `ZETA`).
  The diff uses `RdbmsIncrementalTransformation.transform`; the Liquibase step uses
  `Rdbms2LiquibaseIncrementalTransformation`.
- `IncrementalLiquibaseExecutor.getLiquibaseFromModel(RdbmsModel, String, Database, TransformationMode)` (the old
  signature delegates with `ZETA`) and `executeIncremental(..., TransformationMode)` (the old signature delegates with
  `ZETA`).
- `GenerationMojo`, `AutoExecutionMojo`, `ExecutionMojo` (`transformationMode`) and the CLI (`--transformationMode`,
  `GenerateParameters` / `ExecuteParameters` / `ApplyParameters`) pass the mode through.
- The `judo-tatami-rdbms2liquibase-etl` dependency and the explicit Epsilon dependencies of `-cli` are removed. A
  maven-enforcer `bannedDependencies` rule (`org.eclipse.epsilon:*`, `hu.blackbelt.epsilon:*`,
  `hu.blackbelt.judo.tatami:judo-tatami-rdbms2liquibase-etl`, every scope, transitive) guards `-incremental`,
  `-maven-plugin` and `-cli`.

## Impact

- Compatibility: no public signature is removed. The default engine changes from ETL to Java/Zeta (README note).
  Projects that need the ETL set `transformationMode=ETL` and add `judo-tatami-rdbms2liquibase-etl` to their classpath
  (plugin dependency / CLI classpath); without it ETL mode fails naming the add-on coordinates.
- Migration: none. The stored RDBMS models and `JUDO_MODEL_VERSIONS` are unchanged.
- Rollback: revert the commit; pin `transformationMode=ETL` plus the `-etl` add-on to keep the previous behaviour.
