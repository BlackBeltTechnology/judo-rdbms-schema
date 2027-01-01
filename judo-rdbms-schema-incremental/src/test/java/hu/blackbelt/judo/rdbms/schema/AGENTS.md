# AGENTS.md — `judo-rdbms-schema-incremental/src/test/java/hu/blackbelt/judo/rdbms/schema`

Tests of the incremental RDBMS schema upgrade: identical, applyable and review-required cases, plus the Epsilon-free Zeta and ETL checks.

| File | Purpose |
| --- | --- |
| `AbstractIncrementalTest.java` | Base class: `@BeforeEach` opens `database` and runs the model-store changelog; `executeInitState` applies a model via `getLiquibaseFromModel` and `addVersion`. `purgeDb` drops the schema and closes `database`. Commented-out `killDb` block. |
| `IncrementalApplyableTest.java` | Applyable case, `initial` to `applyable`. `testIdentical` asserts the models are NOT identical. `testApplayable` (typo) saves, checks `isApplyable` and runs `executeIncremental`. `FileInputStream`s are not closed. |
| `IncrementalEtlModeWithoutAddOnTest.java` | TP-26: ETL mode without the add-on must fail naming `COORDINATES`, in the incremental step and in `getLiquibaseFromModel`. Fails on any `LinkageError` in the cause chain. Assumes the add-on is absent. |
| `IncrementalIdenticalTest.java` | Identical case: `testIdentical` compares the `initial` model with itself. `testIdenticalIncremental` saves the set and runs `executeIncremental`. `FileInputStream`s are not closed. |
| `IncrementalReviewRequiredTest.java` | Review-required case. `testIdentical` asserts non-identity despite its name. `testReviewRequiredAndNotPresented` expects `isApplyable` false with no explicit `reviewResolver` (default: `FileSystemReviewResolver` under `schemaScripts`). `testReviewRequiredAndPresented` uses `FileSystemReviewResolver` on `review` and expects applyable. |
| `IncrementalZetaApplyableTest.java` | TP-24: changelog from the ZETA engine applies on the `initial` model. Asserts non-identity, saves, runs `executeIncremental`, then checks the stored model via `getLatestRdbmsModelVersion` equals `applyable`. |
| `IncrementalZetaIdenticalTest.java` | TP-23: identical check in ZETA mode without Epsilon for `hsqldb` and `postgresql`. Asserts identical and applyable, saves under `ZETA_IDENTICAL` + `"_" + dialect` and asserts the directory is non-empty. |
| `IncrementalZetaReviewRequiredTest.java` | TP-25: ZETA review-required case. `makeTopicMandatory` sets `TOPIC_UUID` field mandatory. Expects exactly one missing review script naming `c_topic`, and the present script's `C_MANDATORY` update in the saved changelogs. |
| `NoEpsilonOnClasspathTest.java` | TP-27: asserts `org.eclipse.epsilon.etl.EtlModule` and `hu.blackbelt.judo.tatami.rdbms2liquibase.etl.Rdbms2LiquibaseIncremental` fail to load with `ClassNotFoundException`. Fails if either add-on is on the test classpath. |
