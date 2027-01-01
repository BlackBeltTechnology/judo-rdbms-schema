# AGENTS.md — `judo-rdbms-schema-cli/src/main/java/hu/blackbelt/judo/rdbms/schema/cli`

Command-line entry point of the RDBMS schema tool: `SchemaCli.main` with `generate`, `execute` and `apply`, plus the option interfaces of each command.

| File | Purpose |
| --- | --- |
| `ApplyParameters.java` | Jewel-CLI option interface for `apply`, extends `DatabaseParameters`. Required `modelName`, `updateModel`, `outputDirectory`. Nullable `reviewScriptDirectory`. Defaults: `useXmiId` true, `ignoreReview` false, `transformationMode` ZETA. |
| `DatabaseParameters.java` | Shared options `dbType`, `jdbcUrl`, `dbUser`, `dbPassword`, and `createDatasourceForParameters`. Loads the HSQLDB and PostgreSQL drivers unconditionally, so one missing driver fails every dialect. For PostgreSQL a missing user or password is only printed to stdout. |
| `ExecuteParameters.java` | Jewel-CLI option interface for `execute`, extends `DatabaseParameters`. Nullable `baseModelVersion` and `incrementalDirectory`. Required `updateModelVersion`. Defaults: `useXmiId` true, `ignoreReview` false, `transformationMode` ZETA. |
| `GenerateParameters.java` | Jewel-CLI option interface for `generate`, extends `DatabaseParameters`. Required `modelName`, `updateModelFile`, `outputDirectory` and `reviewScriptDirectory`. Nullable `baseModelFile`, `baseModelVersion` and `updateModelVersion`. |
| `SchemaCli.java` | Final class. `main` runs `generate`, `execute`, `apply` or `help`; under three args gives general help. Command and parse failures exit 3; datasource creation errors are uncaught. CLI does not close the model-file `FileInputStream`s it opens. `generate` only checks `baseModelVersion` and `updateModelVersion` for blank, never uses the values; `execute` does. |
