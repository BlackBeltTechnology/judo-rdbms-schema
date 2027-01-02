# AGENTS.md — `judo-rdbms-schema-modelstore/src/main/java/hu/blackbelt/judo/rdbms/schema/modelstore`

Model store: persists versioned model entries, typed by free string (callers use `rdbms`), in a table, with version parsing to OSGi `Version`.

| File | Purpose |
| --- | --- |
| `ModelStoreDaoHelper.java` | Static SQL builders and row mappers for the model-store table: `insertStatement`, `readVersionStatement`, `checkVersionExistsStatement`, `readVersionRowMapper`. Statements concatenate `name`, `version` and `type` into SQL text with no escaping. Only `insertStatement` uses `?` bind parameters. |
| `ModelStoreInsertPreparedStatementCallback.java` | Binds one `ModelEntry` to an INSERT: name, type, version, size, create time, BLOB data at index 6. The Javadoc shows `VALUES(?, ?, ?, ?, ?)` with five placeholders; the code binds six. `(int) entry.getSize()` truncates sizes above 2 GB. |
| `ModelStoreRepository.java` | Repository over `JdbcTemplate` for `table`: `addVersion`, `addEntryToVersion`, `readVersion`, `getLatestVersion`, `getLatestModelVersion`. `addVersion` inserts entries one by one with no transaction. A version with zero entries throws `IllegalStateException` from `readVersion`. |
| `ModelVersion.java` | Model version value (Lombok builder `buildVersion`): `modelName`, `version`, `createTime`, `entries`. `getEntryByModelType` throws if absent. Nested `ModelEntry` (builder `buildEntry`) never assigns its `size` argument to the field; it only sets `size` from `InputStream.available()` when the argument is -1. |
| `VersionFactory.java` | `createVersion(String)` parses `major.minor.micro.qualifier` into OSGi `Version`, accepting `-` as separator. Only the first qualifier part is kept; later dotted parts are dropped: 1.0.0-rc1.1 gives qualifier rc1. A non-numeric major throws `NumberFormatException`. |
