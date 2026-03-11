# cli Specification

## Purpose
Provides a standalone command-line interface for generating, executing, and applying incremental RDBMS schema migrations. Packaged as a fat JAR with all dependencies embedded.

## Architecture
- `SchemaCli` — entry point (`main` method) that dispatches to `generate`, `execute`, `apply`, or `help` based on the first argument
- `GenerateParameters` (interface, extends `DatabaseParameters`) — JewelCLI-annotated interface for the `generate` command options
- `ExecuteParameters` (interface, extends `DatabaseParameters`) — JewelCLI-annotated interface for the `execute` command options
- `ApplyParameters` (interface, extends `DatabaseParameters`) — JewelCLI-annotated interface for the `apply` command options
- `DatabaseParameters` (interface) — shared JDBC connection options (`jdbcUrl`, `dbType`, `dbUser`, `dbPassword`) with a factory method `createDatasourceForParameters`

## Requirements

### Requirement: Command dispatching
`SchemaCli.main(String[])` SHALL parse the first argument and dispatch to the appropriate command handler.

#### Scenario: Generate command
- **GIVEN** the arguments `["generate", "--modelName", "myapp", "--updateModelFile", "model.model", ...]`
- **WHEN** `main(args)` is called
- **THEN** `executeSchemaGeneration(GenerateParameters, DataSource)` is invoked

#### Scenario: Execute command
- **GIVEN** the arguments `["execute", "--modelName", "myapp", "--baseModelVersion", "1.0.0", ...]`
- **WHEN** `main(args)` is called
- **THEN** `executeSchemaUpdate(ExecuteParameters, DataSource)` is invoked

#### Scenario: Apply command
- **GIVEN** the arguments `["apply", "--modelName", "myapp", "--updateModelFile", "model.model", ...]`
- **WHEN** `main(args)` is called
- **THEN** `applySchemaUpdate(ApplyParameters, DataSource)` is invoked

#### Scenario: Help command
- **GIVEN** the arguments `["help"]` or no arguments
- **WHEN** `main(args)` is called
- **THEN** usage information is printed to stdout

### Requirement: Generate command produces incremental scripts
`executeSchemaGeneration` SHALL load base and updated RDBMS models, generate incremental Liquibase changelogs, and save them to the output directory.

#### Scenario: Generating scripts from two model files
- **GIVEN** a base model file and an updated model file
- **WHEN** the generate command runs
- **THEN** incremental scripts are written to the specified output directory with `latest.version` and `previous.version` marker files

#### Scenario: Base model from database
- **GIVEN** `--baseModelFile` is omitted and a JDBC URL is provided
- **WHEN** the generate command runs
- **THEN** the base model is loaded from the `JUDO_MODEL_VERSIONS` table in the connected database

### Requirement: Execute command applies scripts to database
`executeSchemaUpdate` SHALL read pre-generated incremental scripts and apply them to the target database.

#### Scenario: Executing pre-generated scripts
- **GIVEN** incremental scripts exist in `--incrementalDirectory` for versions `1.0.0` to `1.0.1`
- **WHEN** the execute command runs with `--baseModelVersion 1.0.0 --updateModelVersion 1.0.1`
- **THEN** the scripts are applied and the model version in the database is updated

### Requirement: Apply command combines generate and execute
`applySchemaUpdate` SHALL generate incremental scripts from the database's current model and an updated model file, then apply them in one step.

#### Scenario: Apply with auto-applyable changes
- **GIVEN** a database with model `myapp` at `1.0.0` and an updated model file
- **WHEN** the apply command runs
- **THEN** scripts are generated, verified as applyable, executed, and the database is updated

### Requirement: Database connection creation
`DatabaseParameters.createDatasourceForParameters` SHALL create a JDBC DataSource from the provided `--jdbcUrl`, `--dbType`, `--dbUser`, and `--dbPassword` options.

#### Scenario: Creating a PostgreSQL datasource
- **GIVEN** `--jdbcUrl jdbc:postgresql://localhost/test --dbType postgresql --dbUser user --dbPassword pass`
- **WHEN** `createDatasourceForParameters` is called
- **THEN** a configured DataSource connecting to the specified PostgreSQL database is returned

### Requirement: XMI ID flag
All commands that involve model comparison SHALL respect the `--useXmiId` flag (default: `true`).

#### Scenario: useXmiId defaults to true
- **GIVEN** `--useXmiId` is not specified
- **WHEN** a generate or apply command runs
- **THEN** XMI IDs are used for model element identity (renames produce Modify, not Delete+Create)
