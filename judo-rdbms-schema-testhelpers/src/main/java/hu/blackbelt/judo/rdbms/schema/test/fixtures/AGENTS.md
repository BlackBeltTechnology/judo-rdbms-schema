# Test fixtures

| File | Purpose |
|---|---|
| `RdbmsDatasourceByClassExtension.java` | JUnit 5 extension (`BeforeAllCallback`, `AfterAllCallback`, `AfterEachCallback`, `ParameterResolver`) with one `RdbmsDatasourceFixture` per test class: setup/prepare in `beforeAll`, teardown in `afterAll`, resolves fixture parameter, commits active transaction after each test. |
| `RdbmsDatasourceByTestCaseExtension.java` | JUnit 5 extension (`BeforeEachCallback`, `AfterEachCallback`, `ParameterResolver`) with one `RdbmsDatasourceFixture` per test method: setup/prepare in `beforeEach`, commits active transaction then teardown in `afterEach`, resolves fixture parameter. |
| `RdbmsDatasourceFixture.java` | Owns test database and Atomikos `DataSource`; `dialect` / `container` system properties select HSQLDB, PostgreSQL or Yugabyte. HSQLDB port probe and server both bind `localhost`, same as JDBC URL: wildcard bind misses loopback-only listener of other process, client gets `EOFException`. See change: karaf45-jakarta-runtime |
| `RdbmsDatasourceSingetonExtension.java` | JUnit 5 extension sharing one static `RdbmsDatasourceFixture` across test classes: `beforeAll` sets up/prepares only once (`initialized`); `afterAll` teardown commented out; `beforeEach` empty; commits active transaction in `afterEach`; resolves fixture parameter. |
| `YugabytedbSQLContainer.java` | Testcontainers `JdbcDatabaseContainer` for `yugabytedb/yugabyte:2.1.8.2-b1` (port 5433, yugabyte/yugabyte): waits for log `yugabyted started successfully` 60 s, starts `bin/yugabyted start --ui=false`, PostgreSQL driver/JDBC URL, `SELECT 1` test query, `withDatabaseName/Username/Password`. |
