# AGENTS.md — `judo-rdbms-schema-modelstore/src/test/java/hu/blackbelt/judo/rdbms/schema/modelstore`

Unit tests for the model-store version helpers.

| File | Purpose |
| --- | --- |
| `VersionFactoryTest.java` | Single test `testVersionParseAndCompare`: `createVersion` for `.`, `-` and bare-qualifier forms, and `Version` ordering. Dotted qualifiers such as `1.0.0-rc1.1` are commented out as "NOT SUPPORTED YET", so the qualifier loss in `VersionFactory` is untested. |
