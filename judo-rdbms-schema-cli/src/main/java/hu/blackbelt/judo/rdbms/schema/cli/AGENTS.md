# AGENTS.md — `judo-rdbms-schema-cli/src/main/java/hu/blackbelt/judo/rdbms/schema/cli`

Command-line entry point of the RDBMS schema tool: `SchemaCli.main` with `generate`, `execute` and `apply`, plus the option interfaces of each command.

| File | Purpose |
| --- | --- |
| `ApplyParameters.java` | Jewel-CLI option interface for `apply`, extends `DatabaseParameters`. Adds `modelName`, `updateModel`, `outputDirectory` (required), `reviewScriptDirectory`, `useXmiId` (default true), `ignoreReview` (default false) and `transformationMode` (default ZETA). |
| `DatabaseParameters.java` | Shared options `dbType`, `jdbcUrl`, `dbUser`, `dbPassword`, and `createDatasourceForParameters`. Loads the HSQLDB and PostgreSQL drivers unconditionally, so one missing driver fails every dialect. For PostgreSQL a missing user or password is only printed to stdout. |
| `ExecuteParameters.java` | Jewel-CLI option interface for `execute`, extends `DatabaseParameters`. Nullable `baseModelVersion` and `incrementalDirectory`. Required `updateModelVersion`. Defaults: `useXmiId` true, `ignoreReview` false, `transformationMode` ZETA. |
| `GenerateParameters.java` | Jewel-CLI option interface for `generate`, extends `DatabaseParameters`. Required `modelName`, `updateModelFile`, `outputDirectory` and `reviewScriptDirectory`. Nullable `baseModelFile`, `baseModelVersion` and `updateModelVersion`. |
| `SchemaCli.java` | Final class. `main` dispatches `generate`, `execute`, `apply` and `help`, and exits with code 3 on failure. `args.length > 2` sends a command with one option to help. `FileInputStream`s for model files are never closed. In `generate`, `baseModelVersion` and `updateModelVersion` are only checked for blank, their values never used; `execute` uses them as versions. |
