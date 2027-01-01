# AGENTS.md — `judo-rdbms-schema-maven-plugin/src/main/java/hu/blackbelt/judo/rdbms/schema/maven/plugin`

Maven Mojos for RDBMS schema generation and Liquibase execution, with a shared base class that resolves artifacts and builds the datasource.

| File | Purpose |
| --- | --- |
| `AbstractSchemaMojo.java` | Base of the schema Mojos: `DbType` (`postgresql`, `hsqldb`), `createDatasource` (Hikari), `getArtifact` (resolves `mvn:` URLs; `!` selects an archive entry), `getFileFromArchive`, `getVersionDirectory`. `getArtifact` dereferences a null `fileFromArchive` in its catch, so it throws NPE. `createDatasource` only logs a missing postgresql user or password. |
| `AutoExecutionMojo.java` | Mojo `apply`: applies the incremental change set to the database. Parameters `modelName`, `updateModel`, `dbType`, `ignoreReview` (default `true`). Builds `versionPath` by replacing only `.`, while `getSaveDirectory` also replaces `-`. Error text names `dbModelName`, which is not a parameter. |
| `ExecutionMojo.java` | Mojo `execute`: runs a prepared incremental set from `incrementalDirectory`. `updateModelVersion` is never used: the `\|\|` test is always true, so `latest.version` always wins. `incrementalDirectory` has a default, so the `ClassLoaderResourceAccessor` branch never runs. |
| `GenerationMojo.java` | Mojo `generate`: writes change sets into `outputDirectory` from `baseModel` or the database. Identical models only warn and still save. With no base file or DB, the base model is read from the `<previous>_to_<latest>` dir, file named by `latest.version`. The `&&` and `\|\|` in the latest-version condition group differently than they read. |
