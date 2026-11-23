# JUDO RDBMS Schema CLI

The CLI module provides a standalone command-line interface for generating and executing incremental database schema migrations. It packages all dependencies into a single fat JAR for easy deployment.

## Commands

The CLI supports four commands:

| Command | Description |
|---|---|
| `generate` | Compare a base and updated RDBMS model, produce Liquibase incremental scripts |
| `execute` | Apply previously generated incremental scripts to a database |
| `apply` | Generate and execute in a single step (reads the base model from the database) |
| `help` | Display usage information |

### Command Flow

```mermaid
flowchart LR
    subgraph generate
        G1["Load base model\n(file or DB)"] --> G2["Load updated model\n(file)"]
        G2 --> G3["Diff models via\nRdbmsIncrementalGenerator"]
        G3 --> G4["Save Liquibase\nchangelogs to disk"]
    end

    subgraph execute
        E1["Load scripts\nfrom directory"] --> E2["Connect to DB"]
        E2 --> E3["Run Liquibase\nchangesets per phase"]
        E3 --> E4["Store version in\nJUDO_MODEL_VERSIONS"]
    end

    subgraph apply
        A1["generate"] --> A2["execute"]
    end
```

## Usage

```bash
# Generate incremental scripts
java -jar judo-rdbms-schema-cli.jar generate \
  --modelName myapp \
  --baseModelFile base-rdbms.model \
  --updateModelFile updated-rdbms.model \
  --outputDirectory ./schema \
  --jdbcUrl jdbc:postgresql://localhost/myapp \
  --dbType postgresql \
  --dbUser user \
  --dbPassword password

# Execute previously generated scripts
java -jar judo-rdbms-schema-cli.jar execute \
  --modelName myapp \
  --baseModelVersion 1.0.0 \
  --updateModelVersion 1.0.1 \
  --incrementalDirectory ./schema \
  --jdbcUrl jdbc:postgresql://localhost/myapp \
  --dbType postgresql \
  --dbUser user \
  --dbPassword password

# Generate and apply in one step
java -jar judo-rdbms-schema-cli.jar apply \
  --modelName myapp \
  --updateModelFile updated-rdbms.model \
  --jdbcUrl jdbc:postgresql://localhost/myapp \
  --dbType postgresql \
  --dbUser user \
  --dbPassword password
```

## CLI Parameters

### Common Database Parameters

All commands that connect to a database accept:

| Parameter | Required | Description |
|---|---|---|
| `--jdbcUrl` | Yes | JDBC connection URL |
| `--dbType` | Yes | Database dialect: `postgresql` or `hsqldb` |
| `--dbUser` | Yes | Database username |
| `--dbPassword` | Yes | Database password |

### Generate Parameters

| Parameter | Required | Description |
|---|---|---|
| `--modelName` | Yes | Logical name for the model |
| `--baseModelFile` | No | Path to the base RDBMS model file (if omitted, reads from DB) |
| `--updateModelFile` | Yes | Path to the updated RDBMS model file |
| `--outputDirectory` | Yes | Directory for generated incremental scripts |
| `--reviewScriptDirectory` | No | Directory containing review scripts |
| `--baseModelVersion` | No | Override the version stored in the base model |
| `--updateModelVersion` | No | Override the version stored in the updated model |
| `--useXmiId` | No | Use XMI IDs instead of FQ-name UUIDs (default: `true`) |
| `--transformationMode` | No | `ZETA` (Java, default) or `ETL` (needs the `-etl` add-on) |

### Execute Parameters

| Parameter | Required | Description |
|---|---|---|
| `--modelName` | Yes | Logical name for the model |
| `--baseModelVersion` | Yes | Version of the base model |
| `--updateModelVersion` | Yes | Version to migrate to |
| `--incrementalDirectory` | Yes | Directory with generated scripts |
| `--ignoreReview` | No | Skip review script checks (default: `false`) |
| `--useXmiId` | No | Use XMI IDs (default: `true`) |
| `--transformationMode` | No | `ZETA` (Java, default) or `ETL` (needs the `-etl` add-on) |

## Transformation engine (default: Java/Zeta, ETL opt-in)

`--transformationMode` (env `JUDO_TRANSFORMATION_MODE`, accepted by `generate`, `execute` and `apply`) selects the engine that
turns the RDBMS models into Liquibase changelogs. The default is `ZETA` (plain Java, **no Epsilon in the fat JAR**); earlier
versions always used the Epsilon ETL. To keep the old engine, pass `--transformationMode ETL` and put the optional add-on
`hu.blackbelt.judo.tatami:judo-tatami-rdbms2liquibase-etl` (with its Epsilon dependencies) on the classpath; without it the
command fails naming those coordinates. `java -jar` ignores an extra `-cp`, so run the CLI by main class instead:
`java -cp judo-rdbms-schema-cli.jar:judo-tatami-rdbms2liquibase-etl.jar:<epsilon jars> hu.blackbelt.judo.rdbms.schema.cli.SchemaCli generate --transformationMode ETL ...`.

## Key Class

The entry point is `hu.blackbelt.judo.rdbms.schema.cli.SchemaCli`. It delegates to `RdbmsIncrementalGenerator` for generation and `IncrementalLiquibaseExecutor` for execution.

## Docker Tips

Backup a PostgreSQL database running in Docker:

```bash
docker exec -t your-db-container pg_dumpall -c -U your-db-user | gzip > ./dump_$(date +"%Y-%m-%d_%H_%M_%S").gz
```

Restore a dump:

```bash
gunzip < your_dump.sql.gz | docker exec -i your-db-container pg_restore --verbose --clean -U your-db-user -d your-db-name
```
