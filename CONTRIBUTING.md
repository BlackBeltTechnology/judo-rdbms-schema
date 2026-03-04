# Contributing to JUDO RDBMS Schema

This guide covers how to set up your development environment, understand the project structure, and submit contributions to the judo-rdbms-schema project.

## Development Environment

### Requirements

- **Java 21** JDK
- **Maven 3.9.4+** (bundled via `./mvnw` wrapper)
- **Docker** (required for TestContainers — PostgreSQL integration tests)

Make sure your environment also complies with the [parent project CONTRIBUTING guide](https://github.com/BlackBeltTechnology/judo-community/blob/develop/CONTRIBUTING.adoc).

## Project Structure

The project is a multi-module Maven build with five modules that form a layered architecture:

```mermaid
graph TD
    CLI["judo-rdbms-schema-cli\n(Standalone CLI)"]
    Plugin["judo-rdbms-schema-maven-plugin\n(Maven Plugin)"]
    Incremental["judo-rdbms-schema-incremental\n(Core Generation & Execution)"]
    ModelStore["judo-rdbms-schema-modelstore\n(Version Persistence)"]
    TestHelpers["judo-rdbms-schema-testhelpers\n(Test Fixtures)"]

    CLI --> Incremental
    Plugin --> Incremental
    Incremental --> ModelStore
    Incremental -.->|test| TestHelpers
    ModelStore -.->|test| TestHelpers
```

| Module | Purpose |
|---|---|
| `judo-rdbms-schema-testhelpers` | JUnit 5 extensions and database fixtures for integration testing |
| `judo-rdbms-schema-modelstore` | Stores and retrieves model versions from the database |
| `judo-rdbms-schema-incremental` | Core engine: diffs RDBMS models and generates Liquibase changelogs |
| `judo-rdbms-schema-cli` | Command-line interface with `generate`, `execute`, and `apply` commands |
| `judo-rdbms-schema-maven-plugin` | Maven plugin exposing `generate`, `execute`, and `apply` goals |

### Core Runtime Flow

```mermaid
sequenceDiagram
    participant User as Developer / CI
    participant CLI as SchemaCli / MavenPlugin
    participant Gen as RdbmsIncrementalGenerator
    participant Transform as Rdbms2LiquibaseIncremental
    participant Exec as IncrementalLiquibaseExecutor
    participant DB as Database

    User->>CLI: generate / apply command
    CLI->>Gen: createRdbmsIncrementalExecutionContext(base, updated)
    Gen->>Transform: diff(baseModel, updatedModel)
    Transform-->>Gen: LiquibaseModel (changelog)
    Gen-->>CLI: incremental scripts saved

    User->>CLI: execute / apply command
    CLI->>Exec: executeIncremental(scripts, dataSource)
    Exec->>DB: execute Liquibase changelog
    Exec->>DB: store version in JUDO_MODEL_VERSIONS
    Exec-->>CLI: migration complete
```

## Build Commands

```bash
# Full build (all modules)
./mvnw clean install

# Run all tests
./mvnw clean test

# Run tests for a single module
./mvnw test -pl judo-rdbms-schema-incremental

# Run a specific test class
./mvnw test -pl judo-rdbms-schema-incremental -Dtest=IncrementalApplyableTest
```

## Submitting an Issue

Before filing a new issue, search the [issue tracker](https://github.com/BlackBeltTechnology/judo-rdbms-schema/issues) first — the problem may already be resolved or discussed.

To help us reproduce and fix bugs quickly, please include:

- Output of `java -version` and `mvn -version`
- Your `pom.xml` or `.flattened-pom.xml` (if relevant)
- A minimal reproduction case that demonstrates the failure

File new issues via the [issue form](https://github.com/BlackBeltTechnology/judo-rdbms-schema/issues/new/choose).

## Submitting a Pull Request

This project uses [GitHub's standard forking model](https://guides.github.com/activities/forking/). Fork the repository, create your branch, and submit a pull request.

> **Important:** Every commit and PR must reference a JIRA ticket number (`JNG-xxx`). There is no commit without a ticket number.
