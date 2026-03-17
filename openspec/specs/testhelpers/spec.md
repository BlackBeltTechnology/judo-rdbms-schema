# testhelpers Specification

## Purpose
Provides JUnit 5 extensions and database fixtures that manage test datasource lifecycle for integration tests, supporting PostgreSQL (via TestContainers), YugabyteDB, and HSQLDB (in-memory).

## Architecture
- `RdbmsDatasourceFixture` — base fixture managing container startup, datasource creation (HikariCP/Atomikos), schema teardown, and transactional test execution
- `RdbmsDatasourceByClassExtension` — JUnit 5 extension: one datasource per test class, implements `BeforeAllCallback`, `AfterAllCallback`, `AfterEachCallback`, `ParameterResolver`
- `RdbmsDatasourceByTestCaseExtension` — JUnit 5 extension: one datasource per test method
- `RdbmsDatasourceSingetonExtension` — JUnit 5 extension: single shared datasource across the entire test suite
- `YugabytedbSQLContainer` — TestContainers container definition for YugabyteDB

## Requirements

### Requirement: Datasource lifecycle management
The fixture SHALL set up and tear down database connections (container start, datasource creation, schema cleanup) according to the configured lifecycle scope.

#### Scenario: Per-class datasource lifecycle
- **GIVEN** a test class annotated with `@ExtendWith(RdbmsDatasourceByClassExtension.class)`
- **WHEN** the test class begins execution
- **THEN** a database container is started and a datasource is created before any test method runs, and the container is stopped after all test methods complete

#### Scenario: Per-test datasource lifecycle
- **GIVEN** a test class annotated with `@ExtendWith(RdbmsDatasourceByTestCaseExtension.class)`
- **WHEN** each test method begins execution
- **THEN** a fresh database container and datasource are created before the method and torn down after it completes

#### Scenario: Singleton datasource lifecycle
- **GIVEN** a test class annotated with `@ExtendWith(RdbmsDatasourceSingetonExtension.class)`
- **WHEN** the test suite begins
- **THEN** a single datasource is shared across all test classes and methods

### Requirement: Database dialect support
The fixture SHALL support PostgreSQL, HSQLDB, and YugabyteDB dialects.

#### Scenario: PostgreSQL via TestContainers
- **GIVEN** the fixture is configured for PostgreSQL
- **WHEN** `setupDatasource()` is called
- **THEN** a PostgreSQL TestContainer is started and the datasource connects to it

#### Scenario: HSQLDB in-memory
- **GIVEN** the fixture is configured for HSQLDB
- **WHEN** `setupDatasource()` is called
- **THEN** an in-memory HSQLDB instance is created without Docker

### Requirement: Schema cleanup between tests
The fixture SHALL provide a `dropSchema()` method that removes all database objects to ensure test isolation.

#### Scenario: Schema dropped after test
- **GIVEN** a test has created tables and data
- **WHEN** `dropSchema()` is called
- **THEN** all database objects are removed and the database is in a clean state

### Requirement: Transactional test execution
The fixture SHALL provide `runInTransaction(Supplier<R>)` and `assertThrowsInTransaction(Class<T>, Executable)` to run test code within a transaction.

#### Scenario: Running code in a transaction
- **GIVEN** a datasource fixture is active
- **WHEN** `runInTransaction(() -> { ... })` is called
- **THEN** the supplier runs within a database transaction that is committed on success

### Requirement: Parameter injection
JUnit 5 extensions SHALL resolve `RdbmsDatasourceFixture` as a constructor or method parameter.

#### Scenario: Injecting fixture via parameter resolver
- **GIVEN** a test constructor declares a `RdbmsDatasourceFixture` parameter
- **WHEN** JUnit resolves test parameters
- **THEN** the active fixture instance is injected
