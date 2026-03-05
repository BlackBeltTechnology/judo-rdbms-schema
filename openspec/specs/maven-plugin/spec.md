# maven-plugin Specification

## Purpose
Maven plugin that integrates RDBMS schema migration into the Maven build lifecycle, providing `generate`, `execute`, and `apply` goals bound to the `generate-resources` phase by default.

## Architecture
- `AbstractSchemaMojo` (extends `AbstractMojo`) — base class providing datasource creation (HikariCP), Maven artifact resolution (via Aether `RepositorySystem`), archive extraction, and shared parameters (`jdbcUrl`, `dbType`, `dbUser`, `dbPassword`). Defines `DbType` enum (`postgresql`, `hsqldb`)
- `GenerationMojo` (goal: `generate`) — loads base and updated RDBMS models (from files or Maven artifacts), invokes `RdbmsIncrementalGenerator`, saves output to `outputDirectory`
- `ExecutionMojo` (goal: `execute`) — loads pre-generated scripts from `incrementalDirectory`, applies them to the database via `IncrementalLiquibaseExecutor`
- `AutoExecutionMojo` (goal: `apply`) — combines generation and execution in a single step

## Requirements

### Requirement: Generate goal
The `generate` goal SHALL compare a base and updated RDBMS model and produce incremental Liquibase scripts in the output directory.

#### Scenario: Generating from Maven artifact URIs
- **GIVEN** `<baseModel>` and `<updateModel>` are Maven artifact URIs in the form `mvn:groupId:artifactId:version!path/in/archive`
- **WHEN** the `generate` goal executes
- **THEN** the artifacts are resolved from the repository, models are extracted, and incremental scripts are written to `<outputDirectory>`

#### Scenario: Generating from file paths
- **GIVEN** `<baseModel>` and `<updateModel>` are local file paths
- **WHEN** the `generate` goal executes
- **THEN** the models are loaded from the filesystem

#### Scenario: Base model from database
- **GIVEN** `<baseModel>` is omitted and `<jdbcUrl>` is configured
- **WHEN** the `generate` goal executes
- **THEN** the base model is loaded from the `JUDO_MODEL_VERSIONS` table

### Requirement: Execute goal
The `execute` goal SHALL apply pre-generated incremental scripts to the target database.

#### Scenario: Executing versioned scripts
- **GIVEN** `<incrementalDirectory>` contains scripts for `<baseModelVersion>` to `<updateModelVersion>`
- **WHEN** the `execute` goal runs
- **THEN** the Liquibase changelogs are applied to the database and the version is updated

### Requirement: Apply goal
The `apply` goal SHALL generate and execute incremental changes in a single step.

#### Scenario: Auto-applying a model update
- **GIVEN** a database with an existing model and an `<updateModel>` artifact
- **WHEN** the `apply` goal runs
- **THEN** the current model is loaded from DB, diffed against the update, scripts are generated and executed

### Requirement: Datasource creation via HikariCP
`AbstractSchemaMojo.createDatasource()` SHALL create a HikariCP connection pool from the configured `<jdbcUrl>`, `<dbType>`, `<dbUser>`, and `<dbPassword>` parameters.

#### Scenario: Creating a connection pool
- **GIVEN** valid JDBC parameters in the plugin configuration
- **WHEN** `createDatasource()` is called
- **THEN** a HikariCP `DataSource` is returned and can be used for Liquibase execution

### Requirement: Maven artifact resolution
`AbstractSchemaMojo.getArtifact(String)` SHALL resolve Maven artifact coordinates using Aether and return the local file.

#### Scenario: Resolving a model artifact
- **GIVEN** the artifact string `mvn:hu.blackbelt.judo:myapp-rdbms:1.0.0!model/rdbms.model`
- **WHEN** `getArtifact(uri)` is called
- **THEN** the artifact is downloaded from the configured repositories and the model file is extracted from the archive

### Requirement: Archive extraction
`AbstractSchemaMojo.getFileFromArchive(File, String)` SHALL extract a specific file from a JAR, ZIP, or TAR archive.

#### Scenario: Extracting a model from a JAR
- **GIVEN** a JAR file containing `model/rdbms.model`
- **WHEN** `getFileFromArchive(jar, "model/rdbms.model")` is called
- **THEN** the file is extracted to a temporary location and its path is returned

### Requirement: Default output directory
The `generate` and `apply` goals SHALL default `<outputDirectory>` to `${project.basedir}/target/classes/schema`.

#### Scenario: No outputDirectory configured
- **GIVEN** `<outputDirectory>` is not specified
- **WHEN** the `generate` goal runs
- **THEN** scripts are written to `${project.basedir}/target/classes/schema`

### Requirement: useXmi flag for stable identity
The `<useXmi>` parameter (default: `true`) SHALL control whether XMI IDs are used for model element identity.

#### Scenario: useXmi enabled
- **GIVEN** `<useXmi>true</useXmi>` in the configuration
- **WHEN** a model element is renamed between base and update models
- **THEN** the generated changelog contains a Modify operation (not Delete+Create)
