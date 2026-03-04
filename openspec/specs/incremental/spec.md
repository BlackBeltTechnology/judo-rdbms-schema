# incremental Specification

## Purpose
Core module that diffs two RDBMS models (base and updated), generates Liquibase changelogs organised into eight execution phases, and executes them against a target database.

## Architecture
- `RdbmsIncrementalGenerator` — main orchestrator: accepts base/updated RDBMS models via a Builder, invokes `Rdbms2LiquibaseIncremental` transformation to produce phase-specific Liquibase models, provides methods to check identity, applyability, save artifacts, and execute
- `RdbmsIncrementalGenerator.ExecutionPhase` — enum defining 8 ordered phases: `check`, `backup`, `beforeIncremental`, `updateDataBeforeIncremental`, `incremental`, `updateDataAfterIncremental`, `afterIncremental`, `dropBackup`
- `IncrementalLiquibaseExecutor` — static utility that loads the current model from the database, creates an `RdbmsIncrementalGenerator`, executes the migration, and stores the updated version
- `ReviewCollector` (interface, extends `ReviewResolver`) — collects review scripts during generation
- `ReviewResolverAndCollector` — implementation that wraps a `ReviewResolver` and records all resolved scripts
- `ResourceAccessorReviewResolver` — resolves review scripts from a Liquibase `ResourceAccessor`

## Requirements

### Requirement: Model comparison
`RdbmsIncrementalGenerator` SHALL compare a base and updated RDBMS model and determine whether they are identical.

#### Scenario: Identical models
- **GIVEN** a base model and an updated model with the same structure
- **WHEN** `isIdentical(StringBuilder)` is called
- **THEN** `true` is returned and the StringBuilder contains no differences

#### Scenario: Different models
- **GIVEN** a base model with table `T1` and an updated model with table `T1` plus a new column
- **WHEN** `isIdentical(StringBuilder)` is called
- **THEN** `false` is returned and the StringBuilder describes the differences

### Requirement: Applyability check
`RdbmsIncrementalGenerator.isApplyable()` SHALL return `true` only when the generated changes can be auto-applied without manual review scripts.

#### Scenario: All changes are auto-applyable
- **GIVEN** the generated changelog contains only addColumn and createTable changes
- **WHEN** `isApplyable()` is called
- **THEN** `true` is returned

#### Scenario: Changes require review
- **GIVEN** the generated changelog contains a dropTable change that requires review
- **WHEN** `isApplyable()` is called
- **THEN** `false` is returned

### Requirement: Eight-phase changelog generation
The generator SHALL produce separate Liquibase models for each of the 8 execution phases.

#### Scenario: Generating all phases
- **GIVEN** a base and updated model with structural differences
- **WHEN** `createRdbmsIncrementalExecutionContext(builder)` completes
- **THEN** the generator contains LiquibaseModel instances for phases `01_check` through `08_dropBackup`

### Requirement: Save artifacts to disk
`RdbmsIncrementalGenerator.save(File)` SHALL write all generated artifacts (changesets, RDBMS models, review scripts, backup scripts) to a version-specific output directory.

#### Scenario: Saving generated artifacts
- **GIVEN** a generator with differences between base version `1.0.0` and update version `1.0.1`
- **WHEN** `save(outputDir)` is called
- **THEN** files are written to `outputDir/<modelName>/1.0.0-1.0.1/` including Liquibase XML changelogs for each phase

### Requirement: Review script handling
The generator SHALL detect when changes require manual review and create `.missing` placeholder files for unresolved review scripts.

#### Scenario: Missing review script
- **GIVEN** a changelog references a review script `review_drop_table.sql` that does not exist in the review script directory
- **WHEN** `createMissingReviewScripts(directory)` is called
- **THEN** a `review_drop_table.sql.missing` file is created in the directory

#### Scenario: Existing review script resolved
- **GIVEN** a changelog references `review_drop_table.sql` and the file exists in the review script directory
- **WHEN** the `ResourceAccessorReviewResolver` resolves it
- **THEN** the script content is returned and collected by `ReviewResolverAndCollector`

### Requirement: Incremental execution against a database
`IncrementalLiquibaseExecutor.executeIncremental(...)` SHALL load the current model from the database, generate the incremental, and apply it.

#### Scenario: Applying an incremental update
- **GIVEN** the database contains model `myapp` at version `1.0.0`
- **WHEN** `executeIncremental(baseModel, updatedModel, resourceAccessor, dataSource, dialect, baseVersion, updatedVersion, ...)` is called
- **THEN** the Liquibase changelog is executed against the database and the version in `JUDO_MODEL_VERSIONS` is updated to the new version

#### Scenario: Database lock during execution
- **GIVEN** multiple threads attempt to execute incrementals concurrently
- **WHEN** `executeIncremental` is called
- **THEN** the method synchronises on the datasource to prevent concurrent execution

### Requirement: XMI ID mode
When `useXmiId` is `true`, the generator SHALL use XMI IDs from the source model so that renames produce Modify operations instead of Delete+Create.

#### Scenario: Renaming a table with useXmiId=true
- **GIVEN** `useXmiId` is `true` and a table is renamed from `T1` to `T1_new`
- **WHEN** the incremental is generated
- **THEN** the changelog contains a rename/modify operation (not a drop and create)

### Requirement: Version storage after execution
After successful execution, `IncrementalLiquibaseExecutor` SHALL store the updated RDBMS model in the `JUDO_MODEL_VERSIONS` table via `ModelStoreRepository`.

#### Scenario: Version recorded after migration
- **GIVEN** a successful migration from `1.0.0` to `1.0.1`
- **WHEN** execution completes
- **THEN** `addNewModelVersion(updatedModel, dataSource)` is called and the database contains the `1.0.1` version entry
