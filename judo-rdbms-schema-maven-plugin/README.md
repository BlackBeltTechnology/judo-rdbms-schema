# JUDO RDBMS Schema Maven Plugin

This Maven plugin generates and executes incremental RDBMS schema changes between RDBMS models as part of a Maven build lifecycle.

## Requirements

- Java 21
- Maven 3.9.4+

## Installation

Add the plugin to your `pom.xml` (replace `LATEST_VERSION` with the current version):

```xml
<plugin>
    <groupId>hu.blackbelt.judo</groupId>
    <artifactId>judo-rdbms-schema-maven-plugin</artifactId>
    <version>LATEST_VERSION</version>
</plugin>
```

## Goals

The plugin provides three goals, all bound to the `generate-resources` phase by default:

```mermaid
flowchart LR
    subgraph "Maven Plugin Goals"
        generate["generate\nDiff two models → scripts"]
        execute["execute\nApply scripts → database"]
        apply["apply\nDiff + apply in one step"]
    end

    generate -->|"output directory"| execute
    apply -.->|"internally combines"| generate
    apply -.->|"internally combines"| execute
```

### Goal: `generate`

Compares a base and updated RDBMS model and produces Liquibase incremental scripts.

```xml
<execution>
    <id>generate-incremental-schema</id>
    <phase>compile</phase>
    <goals>
        <goal>generate</goal>
    </goals>
    <configuration>
        <modelName>test</modelName>
        <baseModel>${basedir}/target/classes/esm/basemodel-rdbms.model</baseModel>
        <updateModel>${basedir}/target/classes/esm/updatemodel-rdbms.model</updateModel>
        <outputDirectory>${basedir}/target/classes/schema</outputDirectory>
        <reviewScriptDirectory>${basedir}/target/classes/esm/artifact</reviewScriptDirectory>
        <jdbcUrl>jdbc:postgresql://localhost/test</jdbcUrl>
        <dbType>postgresql</dbType>
        <dbUser>user</dbUser>
        <dbPassword>password</dbPassword>
        <baseModelVersion>1.0.0</baseModelVersion>
        <updateModelVersion>1.0.1</updateModelVersion>
        <useXmi>true</useXmi>
    </configuration>
</execution>
```

| Parameter | Default | Description |
|---|---|---|
| `modelName` | — | Logical name for the model |
| `baseModel` | — | Base model URI (file path or Maven artifact `mvn:groupId:artifactId:version`) |
| `updateModel` | — | Updated model URI |
| `outputDirectory` | `${project.basedir}/target/classes/schema` | Where incremental scripts are written |
| `reviewScriptDirectory` | `${project.basedir}/target/classes/schema` | Where review scripts are read from |
| `jdbcUrl` | — | Optional JDBC URL to initialise the base model from a live database |
| `dbType` | — | `postgresql` or `hsqldb` |
| `dbUser` | — | Database username |
| `dbPassword` | — | Database password |
| `baseModelVersion` | — | Override version in base model for tracking |
| `updateModelVersion` | — | Override version in updated model for tracking |
| `useXmi` | `true` | Use XMI IDs (preserves identity across renames; rename = Modify, not Delete+Create) |
| `transformationMode` | `ZETA` | `ZETA` (Java) or `ETL` (needs the `-etl` add-on as plugin dependency) |

> **Note:** URI parameters support both file paths and Maven artifact coordinates in the form `mvn:<groupId>:<artifactId>[:<extension>[:<classifier>]]:<version>[!path/in/archive]`.

### Goal: `execute`

Applies previously generated incremental scripts to a target database.

```xml
<execution>
    <id>execute-incremental-schema</id>
    <phase>compile</phase>
    <goals>
        <goal>execute</goal>
    </goals>
    <configuration>
        <modelName>test</modelName>
        <baseModelVersion>1.0.0</baseModelVersion>
        <updateModelVersion>1.0.1</updateModelVersion>
        <incrementalDirectory>${basedir}/target/classes/schema</incrementalDirectory>
        <jdbcUrl>jdbc:postgresql://localhost/test</jdbcUrl>
        <dbType>postgresql</dbType>
        <dbUser>user</dbUser>
        <dbPassword>password</dbPassword>
    </configuration>
</execution>
```

| Parameter | Default | Description |
|---|---|---|
| `modelName` | — | Logical name for the model |
| `baseModelVersion` | — | Version to migrate from |
| `updateModelVersion` | — | Version to migrate to |
| `incrementalDirectory` | `${basedir}/target/classes/schema` | Directory containing generated scripts |
| `jdbcUrl` | — | JDBC connection URL |
| `dbType` | — | `postgresql` or `hsqldb` |
| `dbUser` | — | Database username |
| `dbPassword` | — | Database password |

### Transformation engine (default: Java/Zeta, ETL opt-in)

All goals accept `transformationMode` (`-DtransformationMode=...`). The default is `ZETA` (plain Java, **no Epsilon** is
needed by the plugin); earlier versions always used the Epsilon ETL. To keep the old engine set
`<transformationMode>ETL</transformationMode>` and add `hu.blackbelt.judo.tatami:judo-tatami-rdbms2liquibase-etl` as a
`<dependency>` of the plugin; without it the goal fails naming those coordinates.

### Goal: `apply`

Combines `generate` and `execute` in a single step. Reads the current model from the database, diffs it against the updated model, and applies the changes.

## Execution Phases

The generated scripts are organised into eight ordered phases:

```mermaid
flowchart LR
    A["01 check"] --> B["02 backup"]
    B --> C["03 beforeIncremental"]
    C --> D["04 updateDataBefore"]
    D --> E["05 incremental"]
    E --> F["06 updateDataAfter"]
    F --> G["07 afterIncremental"]
    G --> H["08 dropBackup"]
```

Each phase corresponds to a Liquibase changelog that is executed in sequence against the target database.
