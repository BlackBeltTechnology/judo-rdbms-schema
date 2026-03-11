# JUDO RDBMS Schema - Project Documentation

## Project Overview


**Repository:** BlackBeltTechnology/judo-rdbms-schema
**License:** Eclipse Public License 2.0 (EPL-2.0)
**Java Version:** 21
**Build System:** Maven 3.9.4 with Maven Wrapper, OSGi Bundle Plugin, Flatten Plugin

1. Generates incremental database schema migration scripts by comparing two EMF-based RDBMS models and producing Liquibase changelogs
2. Executes the generated changelogs against PostgreSQL or HSQLDB databases through an eight-phase migration pipeline
3. Tracks model versions in a `JUDO_MODEL_VERSIONS` database table for rollback tracking and version history
4. Provides a standalone CLI (`generate`, `execute`, `apply` commands) and a Maven plugin (`generate`, `execute`, `apply` goals) for integration into CI/CD pipelines
5. Supports a review/approval workflow where DDL changes can require manual review scripts before execution

## Code Instructions

1. First think through the problem, read the codebase for relevant files.
2. Before you make any major changes, check in with me and I will verify the plan.
3. Please every step of the way just give me a high level explanation of what changes you made.
4. Make every task and code change you do as simple as possible. We want to avoid making any massive or complex changes. Every change should impact as little code as possible. Everything is about simplicity.
5. Maintain a documentation file that describes how the architecture of the app works inside and out.
6. Never speculate about code you have not opened. If the user references a specific file, you MUST read the file before answering. Make sure to investigate and read relevant files BEFORE answering questions about the codebase. Never make any claims about code before investigating unless you are certain of the correct answer - give grounded and hallucination-free answers.
7. For implementation use TDD (Test-Driven Development): write or update tests first to define the expected behaviour, verify they fail, then write the minimal implementation to make them pass.
8. Use DRY (Don't Repeat Yourself): extract reusable logic into separate classes, utilities, or components. If the same pattern appears in multiple places, refactor it into a shared helper.

## Directory Structure

```
judo-rdbms-schema/
├── judo-rdbms-schema-testhelpers/   # JUnit 5 test fixtures and DB lifecycle extensions
├── judo-rdbms-schema-modelstore/    # Model version persistence via Spring JDBC
├── judo-rdbms-schema-incremental/   # Core: model diffing, Liquibase generation, execution
├── judo-rdbms-schema-cli/           # Standalone CLI entry point (fat JAR)
├── judo-rdbms-schema-maven-plugin/  # Maven plugin with generate/execute/apply goals
├── judo-rdbms-schema-testdata/      # Test models and database backups
├── .github/workflows/               # CI/CD: build, release, merge-pr, version bump
├── pom.xml                          # Parent POM with shared configuration
└── logback-test.xml                 # Shared test logging config
```

## Core Modules

### Infrastructure Layer

| Module | Type | Purpose |
|--------|------|---------|
| `judo-rdbms-schema-testhelpers/` | OSGi bundle | JUnit 5 extensions (`RdbmsDatasourceByClassExtension`, `RdbmsDatasourceByTestCaseExtension`, `RdbmsDatasourceSingetonExtension`) and `RdbmsDatasourceFixture` for managing test database lifecycle with TestContainers (PostgreSQL) and HSQLDB |
| `judo-rdbms-schema-modelstore/` | OSGi bundle | `ModelStoreRepository` persists model versions to the `JUDO_MODEL_VERSIONS` table using Spring JdbcTemplate. `ModelVersion` and `ModelEntry` represent version metadata and serialised model data |

### Core Layer

| Module | Type | Purpose |
|--------|------|---------|
| `judo-rdbms-schema-incremental/` | OSGi bundle | `RdbmsIncrementalGenerator` creates incremental execution contexts from base/updated RDBMS models, generates 8 execution phases as Liquibase changelogs. `IncrementalLiquibaseExecutor` applies changelogs to databases. Includes `ReviewCollector`/`ReviewResolverAndCollector` for the review workflow |

### Integration Layer

| Module | Type | Purpose |
|--------|------|---------|
| `judo-rdbms-schema-cli/` | OSGi bundle (fat JAR) | `SchemaCli` entry point with `generate`, `execute`, `apply`, `help` commands. Uses JewelCLI for argument parsing. Embeds all dependencies for standalone execution |
| `judo-rdbms-schema-maven-plugin/` | Maven plugin | `GenerationMojo` (goal: `generate`), `ExecutionMojo` (goal: `execute`), `AutoExecutionMojo` (goal: `apply`). All extend `AbstractSchemaMojo` which provides datasource creation via HikariCP and Maven artifact resolution |

## Technology Stack

### Core Technologies
- **Eclipse EMF** — RDBMS and Liquibase metamodels (`.model` files in XMI format)
- **Liquibase** (via `osgi-liquibase` 1.3.0) — Database changelog execution
- **judo-tatami-rdbms2liquibase** 1.1.6 — Model-to-model transformation (RDBMS diff → Liquibase changelog)
- **judo-meta-rdbms** 1.0.2 — RDBMS metamodel
- **judo-meta-liquibase** 1.0.2 — Liquibase metamodel
- **Spring Framework** 6.2.7 — JDBC, core, beans, transactions
- **HikariCP** 5.0.0 — Connection pooling (Maven plugin)
- **JewelCLI** 0.8.3 — CLI argument parsing
- **Lombok** 1.18.34 — Boilerplate reduction (delombok for javadoc)
- **Guava** 30.0-jre — Collection utilities

### Build & Quality
- **Maven** 3.9.4 with wrapper (`./mvnw`)
- **JUnit 5** (Jupiter 5.6.2) — Test framework
- **TestContainers** 1.21.1 — PostgreSQL/YugabyteDB integration tests
- **HSQLDB** 2.6.0 — In-memory test databases
- **Mockito** 3.12.4 — Mocking
- **JaCoCo** 0.8.12 — Code coverage
- **SonarQube** — Static analysis
- **Apache Felix Maven Bundle Plugin** 6.0.0 — OSGi manifest generation
- **Flatten Maven Plugin** 1.1.0 — CI/CD-friendly `${revision}` versioning

### Database Support
- **PostgreSQL** (via JDBC driver 42.2.24)
- **HSQLDB** 2.6.0 (in-memory)

## Build Commands

```bash
# Full build with all modules
./mvnw clean install

# Run all tests (requires Docker for TestContainers)
./mvnw clean test

# Run tests for a specific module
./mvnw test -pl judo-rdbms-schema-incremental

# Run a specific test class
./mvnw test -pl judo-rdbms-schema-incremental -Dtest=IncrementalApplyableTest

# Run a specific test method
./mvnw test -pl judo-rdbms-schema-incremental -Dtest=IncrementalApplyableTest#testMethodName

# Build with a specific version
./mvnw -B -Drevision=1.0.0 clean install

# Skip modules (parent POM only)
./mvnw clean install -DskipModules=true

# Build CLI fat JAR
./mvnw clean package -pl judo-rdbms-schema-cli
```

### Maven Profiles

| Profile | Purpose |
|---------|---------|
| `modules` | Activates all submodules (active by default unless `skipModules=true`) |
| `sign-artifacts` | GPG-signs artifacts for release |
| `release-dummy` | Deploys to local `/tmp/` for testing |
| `release-judong` | Deploys to Judo Nexus repository |
| `release-central` | Deploys to Maven Central via Sonatype OSSRH |
| `generate-github-asciidoc-diagrams` | Generates PNG diagrams from AsciiDoc sources |
| `update-source-code-license` | Updates EPL-2.0 license headers in source files |

## Key Configuration Files

| File | Purpose |
|------|---------|
| `pom.xml` | Parent POM: shared properties, dependency management, plugin configuration |
| `logback-test.xml` | Shared test logging configuration (INFO level, console output) |
| `.github/workflows/build.yml` | Main CI: build, test, deploy, SonarQube (JDK 21) |
| `.github/workflows/release.yml` | Release automation: version bump, PR creation |
| `.mvn/wrapper/maven-wrapper.properties` | Maven wrapper version (3.9.4) |

## Development Environment

**Required:**
- Java 21 JDK
- Maven 3.9.4+ (or use the bundled `./mvnw` wrapper)
- Docker (for TestContainers — PostgreSQL integration tests)

**Surefire JVM arguments** (configured in parent POM):
```
-Dfile.encoding=UTF-8
--add-opens java.base/java.lang=ALL-UNNAMED
--add-opens java.base/java.util=ALL-UNNAMED
--add-opens java.base/java.time=ALL-UNNAMED
```

## Git Workflow

- **Main Branch:** `develop`
- **Versioning:** `${revision}` property resolved by flatten-maven-plugin. Non-release branches use `major.minor.qualifier.YYYYMMDD_HHmmss_commitHash_branch` format
- **Branch naming:** `feature/JNG-<number>`, `bugfix/JNG-<number>`, `release/<version>`, `hotfix/JNG-<number>`
- **Rule:** Every commit must reference a JIRA ticket (`JNG-xxx`)
- See [CIFLOW.md](.github/CIFLOW.md) for detailed CI/CD pipeline documentation

## Important Notes

1. Model files use `.model` extension and are EMF XMI serialisations — they are not human-editable text files
2. The incremental generator produces 8 ordered execution phases (`check` → `backup` → `beforeIncremental` → `updateDataBeforeIncremental` → `incremental` → `updateDataAfterIncremental` → `afterIncremental` → `dropBackup`)
3. Setting `useXmiId=true` (the default) means renames generate Modify operations instead of Delete+Create, because XMI IDs are stable across renames
4. The review workflow allows requiring manual SQL review scripts for certain DDL changes — `ReviewCollector` tracks which scripts are needed and `ResourceAccessorReviewResolver` loads them from the filesystem
5. All modules except CLI and Maven plugin are OSGi bundles with exported packages
6. Tests require Docker running for TestContainers (PostgreSQL); HSQLDB tests run in-memory without Docker
7. The `JUDO_MODEL_VERSIONS` table is automatically created by `ModelStoreRepository` using a Liquibase changelog on first use

## Related Documentation

- [CONTRIBUTING.md](CONTRIBUTING.md) — Development setup and contribution guidelines
- [CI/CD Flow](.github/CIFLOW.md) — Detailed branching and CI/CD pipeline documentation
- [CLI README](judo-rdbms-schema-cli/README.md) — CLI usage and commands
- [Maven Plugin README](judo-rdbms-schema-maven-plugin/README.md) — Maven plugin goals and configuration
