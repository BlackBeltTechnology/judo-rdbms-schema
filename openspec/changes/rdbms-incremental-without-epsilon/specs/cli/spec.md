## ADDED Requirements

### Requirement: Transformation mode parameter
The `generate`, `execute` and `apply` commands SHALL accept `--transformationMode` (environment `JUDO_TRANSFORMATION_MODE`, default `ZETA`; `ETL` is opt-in) selecting the Liquibase generation engine. An unknown value SHALL be rejected with a message listing the valid modes.

#### Scenario: Default engine
- **GIVEN** `--transformationMode` is not specified
- **WHEN** a generate, execute or apply command runs
- **THEN** the Java/Zeta engine is used and the CLI fat JAR contains no Epsilon

#### Scenario: ETL without the add-on
- **GIVEN** `--transformationMode ETL` and no `judo-tatami-rdbms2liquibase-etl` on the classpath
- **WHEN** the command runs
- **THEN** it fails naming `hu.blackbelt.judo.tatami:judo-tatami-rdbms2liquibase-etl`
