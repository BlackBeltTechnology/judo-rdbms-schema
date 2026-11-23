## ADDED Requirements

### Requirement: Transformation mode parameter
The `generate`, `execute` and `apply` goals SHALL accept a `transformationMode` parameter (property `transformationMode`, default `ZETA`) selecting the Liquibase generation engine for both the incremental step and the full-schema step.

#### Scenario: Default engine
- **GIVEN** `transformationMode` is not configured
- **WHEN** a goal runs
- **THEN** the Java/Zeta engine is used and no Epsilon type is loaded

#### Scenario: ETL opt-in
- **GIVEN** `<transformationMode>ETL</transformationMode>` and `judo-tatami-rdbms2liquibase-etl` as plugin dependency
- **WHEN** a goal runs
- **THEN** the ETL engine is used; without the plugin dependency the goal fails naming the add-on coordinates
