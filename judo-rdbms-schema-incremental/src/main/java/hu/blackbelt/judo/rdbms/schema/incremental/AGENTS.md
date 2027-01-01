# AGENTS.md — `judo-rdbms-schema-incremental/src/main/java/hu/blackbelt/judo/rdbms/schema/incremental`

Main classes of the incremental RDBMS schema upgrade: change-set generation, Liquibase execution and review-script resolution.

| File | Purpose |
| --- | --- |
| `IncrementalLiquibaseExecutor.java` | Incremental upgrade entry point: `getLiquibaseFromModel`, `loadRdbms`, `addNewModelVersion`, `executeIncremental`; store name `JUDO_MODEL_VERSIONS`. `getLiquibaseFromModel` closes the caller's `Database` on error; `getDatabase` closes the `Database` it creates on error. Both log "DROP DATABASE". `loadRdbms` computes `modelVersion` and never uses it. |
| `LiquibaseVersionUpdate.java` | Runs a `LiquibaseModel` against a `Database`, `Connection` or `DataSource` via `executeModel`; `executeLiquibase` runs a ready `Liquibase`. Serves `init.changelog.xml` from the model stream. The standard-URL branch calls `getResource(streamPath).openStream()` with no null check. |
| `RdbmsIncrementalGenerator.java` | Generates the change set from `baseModel` to `updatedModel`: builder `RdbmsIncrementalExecutionContextParameter`, factory `createRdbmsIncrementalExecutionContext`. `save(File)` writes models, changelogs, `.missing`, review and backup data scripts. `isApplyable` needs no missing review scripts. Enum value `aferIncremental` is misspelled. |
| `ResourceAccessorReviewResolver.java` | `ReviewResolver` over a Liquibase `ResourceAccessor`: `exists` and `resolve` open streams. `exists` never closes the stream it opens. `resolve` swallows every `IOException` and returns `null`. |
| `ReviewCollector.java` | Interface extending `ReviewResolver` with `getReviewScripts()`, the `Map<String, String>` of collected review scripts. Implemented by `ReviewResolverAndCollector`. |
| `ReviewResolverAndCollector.java` | Wraps a `ReviewResolver`; `resolve(name)` records the result in `collectedReviews`. Stores `null` when the delegate returns `null`, with no check. Repeated names overwrite earlier entries. |
