# JUDO RDBMS Schema - Migration Guide

This guide explains how to generate incremental database migrations, review the changes before applying them, and inject custom Liquibase steps into the migration pipeline.

## Table of Contents

- [Migration Workflow Overview](#migration-workflow-overview)
- [Step 1: Generate Migration Scripts](#step-1-generate-migration-scripts)
- [Step 2: Review the Generated Changes](#step-2-review-the-generated-changes)
- [Step 3: Modify or Add Custom Liquibase Steps](#step-3-modify-or-add-custom-liquibase-steps)
- [Step 4: Execute the Migration](#step-4-execute-the-migration)
- [The Apply Shortcut](#the-apply-shortcut)
- [The Eight Execution Phases](#the-eight-execution-phases)
- [File Resolution: How Execute Finds Scripts](#file-resolution-how-execute-finds-scripts)
- [Review Scripts (Required Manual SQL)](#review-scripts-required-manual-sql)
- [Injecting Custom Liquibase Models via Java API](#injecting-custom-liquibase-models-via-java-api)
- [Version Tracking](#version-tracking)

---

## Migration Workflow Overview

```
 +-----------+      +--------+      +---------+
 | generate  | ---> | review | ---> | execute |
 +-----------+      +--------+      +---------+
       |                |                |
  Compares base    Inspect XML      Applies scripts
  & updated model  files, edit if   to database,
  produces 8       needed, provide  records new
  phase scripts    review scripts   version
```

The recommended workflow is:

1. **Generate** - produce Liquibase changelogs from two RDBMS models
2. **Review** - inspect the generated XML files and `.missing` files
3. **Edit** (optional) - add custom changesets to the generated XML files
4. **Execute** - apply the scripts to the database

## Step 1: Generate Migration Scripts

Generation compares a **base model** (current DB state) with an **updated model** (desired state) and produces Liquibase changelogs.

### Via CLI

```bash
java -jar judo-rdbms-schema-cli.jar generate \
  --modelName myapp \
  --baseModelFile base-rdbms.model \
  --updateModelFile updated-rdbms.model \
  --outputDirectory ./schema \
  --dbType postgresql
```

The base model can come from three sources (tried in this order):
1. `--baseModelFile` - explicit file path
2. `latest.version` / `previous.version` files in the output directory (from a prior generation)
3. Database lookup via `--jdbcUrl` + `--modelName` (reads from `JUDO_MODEL_VERSIONS` table)

### Via Maven Plugin

```xml
<execution>
    <id>generate-schema</id>
    <goals><goal>generate</goal></goals>
    <configuration>
        <modelName>myapp</modelName>
        <baseModel>${basedir}/target/classes/esm/base-rdbms.model</baseModel>
        <updateModel>${basedir}/target/classes/esm/updated-rdbms.model</updateModel>
        <outputDirectory>${basedir}/target/classes/schema</outputDirectory>
        <dbType>postgresql</dbType>
    </configuration>
</execution>
```

### Generated Output

After generation, the output directory looks like:

```
schema/
├── latest.version                              # Contains the updated model version
├── previous.version                            # Contains the base model version
└── 1_0_0_to_1_0_1/                            # Versioned subdirectory
    ├── 00_myapp_incremental_postgresql.changeset.xml     # Master (includes all phases)
    ├── 01_check_postgresql.changeset.xml                 # Phase 1: Pre-checks
    ├── 02_backup_postgresql.changeset.xml                # Phase 2: Backup tables
    ├── 03_beforeIncremental_postgresql.changeset.xml     # Phase 3: Pre-migration DDL
    ├── 04_updateDataBeforeIncremental_postgresql.changeset.xml  # Phase 4: Data fixes before
    ├── 05_incremental_postgresql.changeset.xml           # Phase 5: Core schema changes
    ├── 06_updateDataAfterIncremental_postgresql.changeset.xml   # Phase 6: Data fixes after
    ├── 07_afterIncremental_postgresql.changeset.xml      # Phase 7: Post-migration DDL
    ├── 08_dropBackup_postgresql.changeset.xml            # Phase 8: Drop backup tables
    ├── myapp-rdbms_1.0.0_postgresql.model                # Serialized base model
    ├── myapp-rdbms_1.0.1_postgresql.model                # Serialized updated model
    ├── myapp-rdbms_incremental_postgresql.model           # Diff (incremental) model
    ├── some_review_script.sql                            # Resolved review scripts (if any)
    ├── some_review_script.sql.missing                    # Missing review scripts (if any)
    └── backup_data_script.sql                            # Generated data backup scripts
```

## Step 2: Review the Generated Changes

After generation, **before executing**, review the output:

### Check if models are identical

If generation produces no meaningful changes, the phase XML files will contain empty changelogs. You can verify programmatically via `generator.isIdentical()`.

### Inspect the phase XML files

Each `.changeset.xml` file is a standard Liquibase changelog. Open them to see what DDL operations will be performed:

- **`05_incremental_*.changeset.xml`** - the core schema changes (CREATE TABLE, ADD COLUMN, DROP COLUMN, MODIFY COLUMN, etc.)
- **`03_beforeIncremental_*.changeset.xml`** - operations that must run before the core changes
- **`07_afterIncremental_*.changeset.xml`** - operations that must run after the core changes

### Check for `.missing` files

If the generator detects changes that require manual SQL (e.g., complex data type conversions), it creates `.missing` placeholder files:

```
some_review_script.sql.missing
```

Each `.missing` file contains a comment explaining what SQL you need to write. If any `.missing` files exist, `generator.isApplyable()` returns `false` and execution will be blocked until you provide the corresponding `.sql` files.

### Check the master changelog

The `00_myapp_incremental_postgresql.changeset.xml` file contains `<include>` elements referencing all 8 phase files:

```xml
<databaseChangeLog>
    <include file="01_check_postgresql.changeset.xml"/>
    <include file="02_backup_postgresql.changeset.xml"/>
    <include file="03_beforeIncremental_postgresql.changeset.xml"/>
    <include file="04_updateDataBeforeIncremental_postgresql.changeset.xml"/>
    <include file="05_incremental_postgresql.changeset.xml"/>
    <include file="06_updateDataAfterIncremental_postgresql.changeset.xml"/>
    <include file="07_afterIncremental_postgresql.changeset.xml"/>
</databaseChangeLog>
```

Note: Phase 8 (`08_dropBackup`) is executed separately after the main phases complete.

## Step 3: Modify or Add Custom Liquibase Steps

You can manually edit any of the generated `.changeset.xml` files before execution. The most common injection points are:

| Phase file | When to use |
|---|---|
| `03_beforeIncremental_*.changeset.xml` | Custom DDL that must run **before** schema changes (e.g., create temp tables) |
| `04_updateDataBeforeIncremental_*.changeset.xml` | Data transformations needed **before** schema changes |
| `06_updateDataAfterIncremental_*.changeset.xml` | Data transformations needed **after** schema changes (e.g., populate new columns) |
| `07_afterIncremental_*.changeset.xml` | Custom DDL that must run **after** schema changes (e.g., create indexes, views) |

### Example: Adding a custom changeset

Edit `06_updateDataAfterIncremental_postgresql.changeset.xml` and add a `<changeSet>` element:

```xml
<databaseChangeLog xmlns="http://www.liquibase.org/xml/ns/dbchangelog"
                   xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
                   xsi:schemaLocation="http://www.liquibase.org/xml/ns/dbchangelog
                   http://www.liquibase.org/xml/ns/dbchangelog/dbchangelog-3.1.xsd">

    <!-- Auto-generated changesets may already be here -->

    <!-- Your custom changeset -->
    <changeSet id="custom-populate-new-column" author="developer">
        <sql>
            UPDATE my_table SET new_column = old_column WHERE new_column IS NULL;
        </sql>
    </changeSet>

</databaseChangeLog>
```

The `execute` command reads these files from disk, so your edits will be included.

## Step 4: Execute the Migration

Execution reads the previously generated scripts and applies them to the database.

### Via CLI

```bash
java -jar judo-rdbms-schema-cli.jar execute \
  --modelName myapp \
  --incrementalDirectory ./schema \
  --jdbcUrl jdbc:postgresql://localhost:5432/mydb \
  --dbType postgresql \
  --dbUser user \
  --dbPassword password
```

### Via Maven Plugin

```xml
<execution>
    <id>execute-schema</id>
    <goals><goal>execute</goal></goals>
    <configuration>
        <modelName>myapp</modelName>
        <incrementalDirectory>${basedir}/target/classes/schema</incrementalDirectory>
        <jdbcUrl>jdbc:postgresql://localhost/mydb</jdbcUrl>
        <dbType>postgresql</dbType>
        <dbUser>user</dbUser>
        <dbPassword>password</dbPassword>
    </configuration>
</execution>
```

### What execute does internally

1. **Determines versions** - reads `baseVersion` from parameter or DB, `updateVersion` from parameter or `latest.version` file
2. **Builds directory path** - `{incrementalDirectory}/{baseVersion}_to_{updateVersion}/` (dots/dashes replaced with underscores)
3. **Creates a `FileSystemResourceAccessor`** pointing to that versioned subdirectory
4. **Loads files by naming convention:**
   - `{modelName}-rdbms_{baseVersion}_{dialect}.model` - base model
   - `{modelName}-rdbms_{updateVersion}_{dialect}.model` - updated model
   - `00_{modelName}_incremental_{dialect}.changeset.xml` - master changelog
   - `08_dropBackup_{dialect}.changeset.xml` - backup cleanup
5. **Verifies compatibility** - compares the base model against the model stored in `JUDO_MODEL_VERSIONS`
6. **Re-generates internally** to check for missing review scripts (using `ResourceAccessorReviewResolver` to load `.sql` files from the same directory)
7. **Executes via Liquibase** - runs the master changelog (which includes phases 1-7), then runs phase 8 separately
8. **Records new version** - stores the updated model in `JUDO_MODEL_VERSIONS`

## The Apply Shortcut

The `apply` command combines generate + execute in one step. It always reads the base model from the database.

```bash
java -jar judo-rdbms-schema-cli.jar apply \
  --modelName myapp \
  --updateModelFile updated-rdbms.model \
  --outputDirectory ./schema \
  --jdbcUrl jdbc:postgresql://localhost:5432/mydb \
  --dbType postgresql \
  --dbUser user \
  --dbPassword password
```

**Important:** `apply` does **not** allow manual editing between generation and execution. Use the two-step `generate` + `execute` workflow if you need to review or modify scripts.

| Command | Base model source | Allows manual editing? | Use case |
|---|---|---|---|
| `generate` | File, previous output, or DB | Yes (edit files after) | CI/CD pipelines, review workflows |
| `execute` | Generated files | N/A (already generated) | Apply reviewed/edited scripts |
| `apply` | Always from DB | No | Quick dev iterations |

## The Eight Execution Phases

```
01_check              Verify preconditions before migration
       |
02_backup             Create backup copies of tables that will be modified
       |
03_beforeIncremental  DDL that must happen before the core schema change
       |
04_updateDataBefore   Data transformations before schema change
       |
05_incremental        Core schema changes (CREATE, ALTER, DROP)
       |
06_updateDataAfter    Data transformations after schema change
       |
07_afterIncremental   DDL that must happen after the core schema change
       |
08_dropBackup         Remove backup tables after successful migration
```

Phases 1-7 are bundled in the master changelog and executed as a single Liquibase update. Phase 8 runs as a separate Liquibase update afterward.

## File Resolution: How Execute Finds Scripts

```
--incrementalDirectory (e.g., ./schema)
  |
  +-- latest.version          --> read to get updateVersion (e.g., "1.0.1")
  +-- previous.version        --> read to get baseVersion (alternative source)
  |
  +-- 1_0_0_to_1_0_1/         --> resolved as "{base}_to_{update}" with dots→underscores
       |
       +-- 00_myapp_incremental_postgresql.changeset.xml   (master - loaded first)
       |     <include file="01_check_postgresql.changeset.xml"/>
       |     <include file="02_backup_postgresql.changeset.xml"/>
       |     <include file="03_beforeIncremental_postgresql.changeset.xml"/>
       |     ...
       |
       +-- 01_check_postgresql.changeset.xml         (resolved via ResourceAccessor)
       +-- 02_backup_postgresql.changeset.xml
       +-- 03_beforeIncremental_postgresql.changeset.xml
       +-- ...
       +-- myapp-rdbms_1.0.0_postgresql.model        (base model)
       +-- myapp-rdbms_1.0.1_postgresql.model        (updated model)
       +-- review_script.sql                          (review scripts loaded here too)
```

The `FileSystemResourceAccessor` is rooted at the versioned subdirectory. All file lookups (models, changelogs, review scripts) are resolved relative to this root.

If `--incrementalDirectory` is not provided, the executor falls back to `ClassLoaderResourceAccessor` (classpath lookup).

## Review Scripts (Required Manual SQL)

Some schema changes cannot be automatically generated and require you to write manual SQL. The system detects these during generation.

### How it works

1. During generation, the transformer flags changes that need manual review
2. For each required script, a `.missing` file is created with an explanation
3. `generator.isApplyable()` returns `false` if any `.missing` files exist
4. You write the required `.sql` files and provide them via `--reviewScriptDirectory`

### Providing review scripts

**Option A: During generation** (prevents `.missing` files)

```bash
java -jar judo-rdbms-schema-cli.jar generate \
  --baseModelFile base.model \
  --updateModelFile updated.model \
  --outputDirectory ./schema \
  --dbType postgresql \
  --reviewScriptDirectory ./review-scripts
```

The `--reviewScriptDirectory` must contain `.sql` files whose names match the expected review script names (shown in the `.missing` files).

**Option B: After generation** (place files in the versioned subdirectory)

1. Generate without review scripts
2. Check the `.missing` files for required script names
3. Write the `.sql` files and place them in the versioned subdirectory (e.g., `./schema/1_0_0_to_1_0_1/`)
4. The `execute` command will find them via `ResourceAccessorReviewResolver`

### Skipping review checks

Pass `--ignoreReview` (CLI) or `<ignoreReview>true</ignoreReview>` (Maven) to bypass review script requirements. Use with caution.

## Injecting Custom Liquibase Models via Java API

For programmatic use, the `RdbmsIncrementalExecutionContextParameter` builder accepts custom `LiquibaseModel` objects or URLs for each phase:

```java
RdbmsIncrementalGenerator generator = RdbmsIncrementalGenerator
    .createRdbmsIncrementalExecutionContext(
        RdbmsIncrementalExecutionContextParameter.builder()
            .baseModel(baseModel)
            .updatedModel(updatedModel)
            .dialect("postgresql")
            .schemaScripts(outputDir)
            // Inject as LiquibaseModel objects:
            .beforeIncrementalModel(myCustomModel)
            .updateDataAfterIncrementalModel(myDataFixModel)
            // Or load from URLs:
            .afterIncrementalModelUrl(getClass().getResource("/custom-after.model"))
    );
```

Available injection parameters:

| Parameter (Model) | Parameter (URL) | Phase |
|---|---|---|
| `checkupModel` | `checkupModelUrl` | 01_check |
| `backupModel` | `backupModelUrl` | 02_backup |
| `beforeIncrementalModel` | `beforeIncrementalModelUrl` | 03_beforeIncremental |
| `updateDataBeforeIncrementalModel` | `updateDataBeforeIncrementalModelUrl` | 04_updateDataBefore |
| `incrementalModel` | `incrementalModelUrl` | 05_incremental |
| `updateDataAfterIncrementalModel` | `updateDataAfterIncrementalModelUrl` | 06_updateDataAfter |
| `afterIncrementalModel` | `afterIncrementalModelUrl` | 07_afterIncremental |
| `dropBackupModel` | `dropBackupModelUrl` | 08_dropBackup |

Resolution priority: provided Model > provided URL > empty model (filled by automatic transformation).

**Note:** These injection parameters are only available through the Java API. The CLI and Maven plugin do not currently expose them.

## Version Tracking

The `JUDO_MODEL_VERSIONS` table (managed by `ModelStoreRepository`) stores:
- Model name
- Version (OSGi semantic version)
- Serialized RDBMS model data

This table is automatically created on first use. Each successful execution records the updated model version, enabling future incremental migrations to use the database as the base model source.
