## Why

This change is part of the multi-module feature: **karaf45-jakarta-runtime**

### Master Feature Context
> Batch position 3 of 4. `karaf45-jakarta-spike` has the verdict `GO`; the scope comes from its findings.

## Why

Karaf 4.4 does not run on JDK 25, so the Karaf runtime of JUDO is limited to Java 21. Karaf 4.5 supports both. It runs on Java 21, which lets JUDO move the container first and the JDK later.

Karaf 4.5 uses Jakarta EE. Inside one container a bundle that uses `javax.ws.rs` or `javax.servlet` cannot work with services of the `jakarta` packages. Libraries, runtime, generators and application code therefore have to move together.

## What Changes

- **BREAKING**: Karaf 4.4.7 and 4.4.8 become 4.5.1, still on Java 21.
- **BREAKING**: REST, servlet and JAXB move from `javax.*` to `jakarta.*` in runtime, generators and templates. All other `javax` packages stay, because Karaf 4.5 and the libraries still work with them.
- CXF moves to 4.2.5, Jetty to 12, Jackson to 2.23.1. CXF 4 has no Karaf support any more, so JUDO maintains its own feature file and five classes.
- **BREAKING**: a new major version. Karaf 4.4 and the `javax` line get no more fixes after the switch.
- A migration guide for custom operations, interceptors and hand-written REST code.

## Capabilities

### New Capabilities
- `jakarta-karaf-runtime`: running JUDO applications on Karaf 4.5 with Jakarta APIs.

### Modified Capabilities
None at master level.

## Impact

- **19 modules** need real changes. Most work: `judo-platform`, `judo-runtime-core`, `cxf-jaxrs-application-manager`.
- **20 modules** only need the conversion script, for their integration tests.
- **Applications**: regenerate, and convert custom code that uses `javax` APIs.
- `judo-documentation` gets the migration guide; two of its pages show `javax.ws.rs` code.
- **`standalone-guice-runtime`** uses the same `judo-runtime-core` and moves to Jakarta too. Its application jars are rebuilt, or converted with Eclipse Transformer. Decided on 2026-12-30.
- **Out of scope**: JDK 25, removing Karaf, Spring Boot 4, the lightweight Karaf services (`karaf-web`, `karaf-light`).


### Module-Specific Context (judo-rdbms-schema)
# judo-rdbms-schema — module agent doctrine

## Module purpose

`judo-rdbms-schema` is what turns an RDBMS *model* into an actual database
schema — and, more precisely, into the **migration** between two versions of
one. It takes two `judo-meta-rdbms` model instances (the schema currently
deployed and the schema the new application version wants), diffs them with
`RdbmsIncremental`/`RdbmsCloneUtil`, and drives the
`judo-tatami-rdbms2liquibase` incremental transformation to emit
`judo-meta-liquibase` models, which are serialised as real Liquibase changelog
XML (`<name>_<dialect>.changeset.xml`) and then executed against a live
datasource by `IncrementalLiquibaseExecutor`. So `judo-meta-rdbms` supplies the
vocabulary, `judo-tatami-rdbms2liquibase` supplies the model-to-model rules, and
this repo supplies the version bookkeeping, the phased execution engine, the
review gate and the two user-facing drivers (CLI and Maven plugin).

Execution is not one changelog but **eight ordered phases** — `check`, `backup`,
`beforeIncremental`, `updateDataBeforeIncremental`, `incremental`,
`updateDataAfterIncremental`, `afterIncremental`, `dropBackup` — so data
movement can be interleaved with DDL and a failed migration has a backup to fall
back on. Which version is currently deployed is read from and written to the
`JUDO_MODEL_VERSIONS` table by `ModelStoreRepository`; the DDL a human must
approve before it runs is tracked by `ReviewCollector` /
`ReviewResolverAndCollector` and loaded from disk by
`ResourceAccessorReviewResolver`.

**Dialects:** `hsqldb` and `postgresql` — the two values `DatabaseParameters`
accepts on the CLI and `AbstractSchemaMojo.DbType` accepts in the plugin. The
dialect is not cosmetic: it is baked into the generated changelog and model file
names, so a changelog generated for one dialect is not executable against the
other. Tests additionally boot Yugabyte via `YugabytedbSQLContainer`
(PostgreSQL wire protocol).

**Repository:** BlackBeltTechnology/judo-rdbms-schema · **License:** EPL-2.0
(secondary: GPL-2.0 with Classpath exception) · **Java:** 21 · **Build:** Maven
3.9.4 with wrapper, `${revision}` + flatten-maven-plugin, Felix bundle plugin.

## Reactor map

The root `pom.xml` declares its `<modules>` inside the `modules` profile, which
is active unless `-DskipModules=true` is passed. Declared order is build order:
fixtures and version store first, the engine on top, then the two drivers.

<modules>
  <module>judo-rdbms-schema-testhelpers</module>
  <module>judo-rdbms-schema-modelstore</module>
  <module>judo-rdbms-schema-incremental</module>
  <module>judo-rdbms-schema-cli</module>
  <module>judo-rdbms-schema-maven-plugin</module>
</modules>

| Module | Shape | What it contributes |
|---|---|---|
| `judo-rdbms-schema-testhelpers` | OSGi bundle | Gives every downstream test a real database instead of a mock: `RdbmsDatasourceFixture` plus the JUnit 5 extensions `RdbmsDatasourceByClassExtension`, `RdbmsDatasourceByTestCaseExtension` and `RdbmsDatasourceSingetonExtension` control the lifecycle scope of that database — HSQLDB in-memory, or PostgreSQL/Yugabyte (`YugabytedbSQLContainer`) via TestContainers. Shipped as a main-scope bundle because the Maven plugin and CLI test suites consume it too. |
| `judo-rdbms-schema-modelstore` | OSGi bundle | Owns the `JUDO_MODEL_VERSIONS` table: `ModelStoreRepository` (Spring `JdbcTemplate`) reads and writes which model version is deployed, `ModelVersion` and `VersionFactory` model the OSGi-style version, `ModelStoreInsertPreparedStatementCallback` streams the serialised model blob in. Its own `src/main/resources/liquibase` changelog creates the table on first use, so the version store bootstraps itself. |
| `judo-rdbms-schema-incremental` | OSGi bundle | The engine. `RdbmsIncrementalGenerator` (diff via `RdbmsIncrementalTransformation.transform`, changelogs via core `Rdbms2LiquibaseIncrementalTransformation`; `transformationMode` default `ZETA`, `ETL` opt-in through `EtlEngineRegistry`; no `-etl`/Epsilon dependency, enforcer-banned; `IncrementalLiquibaseExecutor.getLiquibaseFromModel(.., TransformationMode)` / `executeIncremental(.., TransformationMode)`; See change: rdbms-incremental-without-epsilon) builds an incremental execution context from base + updated RDBMS models and emits the eight-phase Liquibase changelog set; `IncrementalLiquibaseExecutor` applies those changelogs to a `DataSource`; `LiquibaseVersionUpdate` records the resulting version; `ReviewCollector` / `ReviewResolverAndCollector` / `ResourceAccessorReviewResolver` implement the manual-review gate over risky DDL. |
| `judo-rdbms-schema-cli` | OSGi bundle, fat JAR | Standalone driver for operators and pipelines without Maven: `SchemaCli` dispatches `generate`, `execute`, `apply`, `help`, with JewelCLI-parsed `GenerateParameters`, `ExecuteParameters`, `ApplyParameters` and the shared `DatabaseParameters` (which validates that `user`/`password` are present for `postgresql`). Fat JAR via `Embed-Dependency *;scope=compile|runtime;inline=true` WITHOUT `Embed-Transitive`: only DIRECT deps are inlined, so the runtime closure of `judo-tatami-rdbms2liquibase` (`judo-tatami-core`, `zeta.{annotations,common,transformation-core}`, `gson`) plus `logback-core` is declared directly, versions from the imported `judo-tatami-base-parent` BOM. `SchemaCliJarIT` (failsafe, `useModulePath=false`) runs the packaged JAR (`java -jar … generate`, offline HSQLDB) and class-loads key classes in isolation; missing embedded class fails the build. No Epsilon (enforcer-banned); `--transformationMode` (default `ZETA`, `SchemaCli.parseTransformationMode`; See change: rdbms-incremental-without-epsilon). See change: JNG-6456. |
| `judo-rdbms-schema-maven-plugin` | Maven plugin | The same three operations as build goals: `GenerationMojo` (`generate`), `ExecutionMojo` (`execute`), `AutoExecutionMojo` (`apply`), all on `AbstractSchemaMojo`, which creates the HikariCP datasource, resolves model artifacts through the Maven repository system, and exposes the `postgresql`/`hsqldb` `DbType` choice; all three mojos take `transformationMode` (default `ZETA`; enforcer bans Epsilon/`-etl`; See change: rdbms-incremental-without-epsilon). |

`judo-rdbms-schema-testdata/` (test models, `backup-postgresql`,
`testupdateaction-backend`) is on disk but has **no `pom.xml`** — it is fixture
data consumed by tests, not a reactor module.

## Build commands

Use the bundled Maven wrapper (`./mvnw`), never a repo-root `mvn`.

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

### Maven profiles

| Profile | Purpose |
|---------|---------|
| `modules` | Activates all submodules (active by default unless `skipModules=true`) |
| `sign-artifacts` | GPG-signs artifacts for release |
| `release-dummy` | Deploys to local `/tmp/` for testing |
| `release-judong` | Deploys to Judo Nexus repository |
| `release-central` | Deploys to Maven Central via Sonatype OSSRH |
| `generate-github-asciidoc-diagrams` | Generates PNG diagrams from AsciiDoc sources |
| `update-source-code-license` | Updates EPL-2.0 license headers in source files |

### Build-affecting configuration

- The root `pom.xml` is the parent: shared properties, dependency management and
  plugin configuration for every module. Its `dependencyManagement` imports
  `judo-tatami-base-parent:${judo-tatami-base-version}` as a BOM, LAST, so local
  entries win; it aligns `judo-tatami-core` / Zeta versions with `rdbms2liquibase`
  and moves `slf4j-api` to 2.0.x (bundle `Import-Package` range unchanged). See change: JNG-6456.
- `logback-test.xml` at the repo root is the shared test logging config (INFO,
  console); modules reference it, so moving it silences or breaks test logging.
- `.mvn/wrapper/maven-wrapper.properties` pins the Maven wrapper to 3.9.4.
- CI: `.github/workflows/build.yml` (build, test, deploy, SonarQube on JDK 21)
  and `.github/workflows/release.yml` (version bump, PR creation).

**Surefire JVM arguments** (configured in the parent POM):

```
-Dfile.encoding=UTF-8
--add-opens java.base/java.lang=ALL-UNNAMED
--add-opens java.base/java.util=ALL-UNNAMED
--add-opens java.base/java.time=ALL-UNNAMED
```

## Technology stack

**Core:** Eclipse EMF (RDBMS and Liquibase metamodels, `.model` files in XMI) ·
Liquibase via `osgi-liquibase` 1.3.0 · `judo-tatami-rdbms2liquibase` 1.1.6
(RDBMS diff → Liquibase changelog) · `judo-meta-rdbms` 1.0.2 ·
`judo-meta-liquibase` 1.0.2 · Spring Framework 6.2.7 (JDBC, core, beans,
transactions) · HikariCP 5.0.0 (Maven plugin pooling) · JewelCLI 0.8.3 ·
Lombok 1.18.48 (delombok for javadoc) · Guava 30.0-jre.

**Build & quality:** Maven 3.9.4 with wrapper · JUnit 5 (Jupiter 5.6.2) ·
TestContainers 1.21.1 (PostgreSQL/YugabyteDB) · HSQLDB 2.6.0 (in-memory) ·
Mockito 5.25.0 · JaCoCo 0.8.16 · SonarQube · Apache Felix Maven Bundle Plugin
6.0.0 · Flatten Maven Plugin 1.1.0.

**Databases:** PostgreSQL (JDBC driver 42.2.24) and HSQLDB 2.6.0 (in-memory).

## Development environment

**Required:** Java 21 JDK; Maven 3.9.4+ (or the bundled `./mvnw`); Docker, for
the TestContainers-backed PostgreSQL integration tests.

## Git workflow

- **Main branch:** `develop`
- **Versioning:** `${revision}` resolved by flatten-maven-plugin. Non-release
  branches use `major.minor.qualifier.YYYYMMDD_HHmmss_commitHash_branch`.
- **Branch naming:** `feature/JNG-<number>`, `bugfix/JNG-<number>`,
  `release/<version>`, `hotfix/JNG-<number>`
- **Rule:** every commit must reference a JIRA ticket (`JNG-xxx`)
- See [CIFLOW.md](.github/CIFLOW.md) for the detailed CI/CD pipeline

## Important notes

1. Model files use the `.model` extension and are EMF XMI serialisations — they
   are not human-editable text files.
2. The incremental generator produces 8 ordered execution phases (`check` →
   `backup` → `beforeIncremental` → `updateDataBeforeIncremental` →
   `incremental` → `updateDataAfterIncremental` → `afterIncremental` →
   `dropBackup`).
3. Setting `useXmiId=true` (the default) means renames generate Modify
   operations instead of Delete+Create, because XMI IDs are stable across
   renames.
4. The review workflow allows requiring manual SQL review scripts for certain
   DDL changes — `ReviewCollector` tracks which scripts are needed and
   `ResourceAccessorReviewResolver` loads them from the filesystem.
5. All modules except CLI and Maven plugin are OSGi bundles with exported
   packages.
6. Tests require Docker running for TestContainers (PostgreSQL); HSQLDB tests
   run in-memory without Docker.
7. The `JUDO_MODEL_VERSIONS` table is automatically created by
   `ModelStoreRepository` using a Liquibase changelog on first use.

## Code instructions

1. First think through the problem, read the codebase for relevant files.
2. Before you make any major changes, check in with me and I will verify the plan.
3. Please every step of the way just give me a high level explanation of what changes you made.
4. Make every task and code change you do as simple as possible. We want to avoid making any massive or complex changes. Every change should impact as little code as possible. Everything is about simplicity.
5. Maintain a documentation file that describes how the architecture of the app works inside and out.
6. Never speculate about code you have not opened. If the user references a specific file, you MUST read the file before answering. Make sure to investigate and read relevant files BEFORE answering questions about the codebase. Never make any claims about code before investigating unless you are certain of the correct answer - give grounded and hallucination-free answers.
7. For implementation use TDD (Test-Driven Development): write or update tests first to define the expected behaviour, verify they fail, then write the minimal implementation to make them pass.
8. Use DRY (Don't Repeat Yourself): extract reusable logic into separate classes, utilities, or components. If the same pattern appears in multiple places, refactor it into a shared helper.

## Related documentation

- [CONTRIBUTING.md](CONTRIBUTING.md) — Development setup and contribution guidelines
- [CI/CD Flow](.github/CIFLOW.md) — Detailed branching and CI/CD pipeline documentation
- [CLI README](judo-rdbms-schema-cli/README.md) — CLI usage and commands
- [Maven Plugin README](judo-rdbms-schema-maven-plugin/README.md) — Maven plugin goals and configuration

<!-- dox-doctrine -->
## Documentation Update Protocol (WRITE discipline)

Per-directory `AGENTS.md` files form a tree. Each directory `AGENTS.md` is the
per-file record for the files in that directory. This module-root `AGENTS.md`
holds doctrine + architecture pointers only — never a per-file index.

**Keep the root lean.** This file loads into every agent turn — every byte costs
tokens on every turn. A verbose root file buries the rules the model must follow
(signal dilution) and measurably degrades adherence; a lean file keeps doctrine
salient. Default assumption: your update does NOT belong in the root — route it
by the table below.

**Route every doc update by kind:**

| Kind of update | Goes in |
|---|---|
| New file in a directory, or its per-file detail / change history | Nearest directory `AGENTS.md`. Add a `` | `<basename>` | <purpose> | `` row, path-alphabetical. |
| Data flow, protocol, architecture rationale | `docs/architecture.md` or a `docs/<topic>.md` |
| End-user / developer setup | `README.md` |
| Cross-cutting rule every agent needs every turn (rare) | this module-root `AGENTS.md` |

**Read before editing (chain walk).** Before editing a file, read the nearest
`AGENTS.md` chain root→leaf so you know the file's recorded purpose, contracts,
and change history. Do not edit blind.

**Update after editing (closeout pass).** After changing a file, update its row
in the nearest directory `AGENTS.md`: find the file's row, update its purpose in
place; if absent, add it in path-alphabetical order. New directory → scaffold
its `AGENTS.md`. One row per file. The purpose carries a one-line summary, key
exported symbols, contracts/invariants, and `See change: <id>` history.

**Row style (caveman).** Short declarative fragments. Drop articles. Subject →
verb → object, present tense. One fact per row. Prefer concrete tokens (paths,
symbols, env vars) over prose. Keep identifiers verbatim.

**Size rule — split an over-large directory `AGENTS.md` file-based.** pi
auto-injects a directory `AGENTS.md` on every turn when cwd sits at/below it, so
an over-large directory `AGENTS.md` is not supported. Split it file-based: a row
exceeding the length threshold promotes to a per-file `<File>.AGENTS.md`
sidecar carrying that file's full detail (including every `See change:`). The
sidecar is pull-only — its name is not `AGENTS.md`, so pi never auto-injects it
— yet it stays search-indexed (`agents` doc_type). The directory `AGENTS.md`
keeps a one-line summary plus a `→ see `<File>.AGENTS.md`` pointer. Rows within
the threshold stay verbatim (lossless).

## Finding docs (READ discipline)

`kb_*` tools are faster and cheaper than raw search — they return a one-line
purpose + key exports per file, not raw bytes. **This fires on the ACTION, not
the intent** — before you `grep`/`rg` for a symbol, `cat`/read a file to learn
what it does, or chase an import, the kb call goes first. It fires **even
mid-task when you already know the file**; knowing the file does not exempt you.
When your reflex is the left column, run the right column instead:

| You're about to… | Do this FIRST instead |
|---|---|
| `grep -rn "SymbolName" src/` — find where a fn / type / const lives | `kb_search --doc-type agents "SymbolName"` — tree indexes key exports per file |
| `grep -rn "feature\|topic" src/` — how does X work / where's X handled | `kb_search "feature topic"` |
| `cat` / read a file just to learn its purpose before editing | `kb agents <path>` — one-line purpose + exports + change history |
| chase imports / callers across files | `kb_neighbors <path\|heading>` |
| read one doc section in full | `kb_get <path> <section>` |

**Fall-through (explicit):** if the kb call returns nothing relevant, `rg` /
source read is allowed — then add the missing directory `AGENTS.md` row per the
WRITE discipline. kb does NOT replace grep; it goes first.


## What Changes

Changes specific to `judo-rdbms-schema` as part of the karaf45-jakarta-runtime feature.
See design.md and tasks.md for implementation details.
