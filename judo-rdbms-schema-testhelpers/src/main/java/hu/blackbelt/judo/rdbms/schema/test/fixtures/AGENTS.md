# Test fixtures

| File | Purpose |
|---|---|
| `RdbmsDatasourceFixture.java` | Owns test database and Atomikos `DataSource`; `dialect` / `container` system properties select HSQLDB, PostgreSQL or Yugabyte. HSQLDB port probe and server both bind `localhost`, same as JDBC URL: wildcard bind misses loopback-only listener of other process, client gets `EOFException`. See change: karaf45-jakarta-runtime |
