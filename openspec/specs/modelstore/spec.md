# modelstore Specification

## Purpose
Persists and retrieves RDBMS model version metadata in a database table (`JUDO_MODEL_VERSIONS`), enabling version tracking across schema migrations.

## Architecture
- `ModelStoreRepository` — Spring JdbcTemplate-based repository with methods for reading, writing, and querying model versions
- `ModelVersion` — Lombok `@Builder` domain object with `modelName`, `version` (OSGi Version), `createTime`, and a collection of `ModelEntry` objects
- `ModelVersion.ModelEntry` — nested builder representing a single model payload with `modelType`, `data` (InputStream), and `size`
- `ModelStoreDaoHelper` — static SQL builder utility generating parameterised queries for the model store table
- `ModelStoreInsertPreparedStatementCallback` — PreparedStatement callback for BLOB insertion
- `VersionFactory` — parses version strings into OSGi `Version` objects

Database table schema:
| Column | Type | Description |
|--------|------|-------------|
| NAME | VARCHAR | Model logical name |
| TYPE | VARCHAR | Model type (e.g. `rdbms`) |
| VERSION | VARCHAR | OSGi version string |
| SIZE | BIGINT | Serialised model size in bytes |
| CREATE_TIME | TIMESTAMP | When the version was stored |
| DATA | BLOB | Serialised model data |

## Requirements

### Requirement: Store a new model version
`ModelStoreRepository.addVersion(ModelVersion)` SHALL persist a new model version with all its entries to the `JUDO_MODEL_VERSIONS` table.

#### Scenario: Adding a model version with one entry
- **GIVEN** a `ModelVersion` with modelName `myapp`, version `1.0.0`, and one `ModelEntry` of type `rdbms`
- **WHEN** `addVersion(modelVersion)` is called
- **THEN** a row is inserted into `JUDO_MODEL_VERSIONS` with the model name, type, version, data, and current timestamp

### Requirement: Retrieve latest model version
`ModelStoreRepository.getLatestModelVersion(String)` SHALL return the most recent `ModelVersion` for a given model name.

#### Scenario: Querying the latest version
- **GIVEN** the database contains versions `1.0.0` and `1.0.1` for model `myapp`
- **WHEN** `getLatestModelVersion("myapp")` is called
- **THEN** an `Optional<ModelVersion>` containing version `1.0.1` is returned

#### Scenario: No version exists
- **GIVEN** no versions exist for model `myapp`
- **WHEN** `getLatestModelVersion("myapp")` is called
- **THEN** `Optional.empty()` is returned

### Requirement: Retrieve latest version by type
`ModelStoreRepository.getLatestModelVersionByType(String, String)` SHALL filter by both model name and model type.

#### Scenario: Querying by model name and type
- **GIVEN** the database contains entries for model `myapp` with types `rdbms` and `liquibase`
- **WHEN** `getLatestModelVersionByType("myapp", "rdbms")` is called
- **THEN** only the latest `rdbms`-typed version is returned

### Requirement: Read a specific version
`ModelStoreRepository.readVersion(String, Version)` SHALL return the exact `ModelVersion` matching the given name and version.

#### Scenario: Reading an existing version
- **GIVEN** version `1.0.0` exists for model `myapp`
- **WHEN** `readVersion("myapp", Version.parseVersion("1.0.0"))` is called
- **THEN** the complete `ModelVersion` with all entries and data is returned

### Requirement: Add entry to existing version
`ModelStoreRepository.addEntryToVersion(String, Version, ModelEntry)` SHALL add a new model entry to an existing version record.

#### Scenario: Adding a second entry type
- **GIVEN** version `1.0.0` for model `myapp` exists with a `rdbms` entry
- **WHEN** `addEntryToVersion("myapp", version, liquibaseEntry)` is called
- **THEN** the `liquibase` entry is added alongside the existing `rdbms` entry

### Requirement: Automatic table creation
The `JUDO_MODEL_VERSIONS` table SHALL be created automatically via a Liquibase changelog if it does not exist.

#### Scenario: First use on empty database
- **GIVEN** the target database has no `JUDO_MODEL_VERSIONS` table
- **WHEN** `ModelStoreRepository` is initialised
- **THEN** the table is created with the correct schema

### Requirement: Version parsing
`VersionFactory` SHALL parse version strings in OSGi format (`major.minor.micro.qualifier`) and semantic version format.

#### Scenario: Parsing an OSGi version string
- **GIVEN** the string `"1.0.2.20260202_144825_fd632c1e_develop"`
- **WHEN** `VersionFactory.parseVersion(string)` is called
- **THEN** an OSGi `Version` object with major=1, minor=0, micro=2, qualifier=`20260202_144825_fd632c1e_develop` is returned
