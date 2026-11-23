## MODIFIED Requirements

### Requirement: Model comparison
`RdbmsIncrementalGenerator` SHALL compare a base and updated RDBMS model and determine whether they are identical. The comparison and the incremental diff SHALL run in plain Java (`RdbmsIncrementalTransformation`), without Epsilon, in every `transformationMode`.

#### Scenario: Identical models
- **GIVEN** a base model and an updated model with the same structure, for the `hsqldb` and the `postgresql` dialect
- **WHEN** `isIdentical(StringBuilder)` is called on the default (`ZETA`) classpath
- **THEN** `true` is returned and the StringBuilder contains no differences

#### Scenario: Different models
- **GIVEN** a base model with table `T1` and an updated model with table `T1` plus a new column
- **WHEN** `isIdentical(StringBuilder)` is called
- **THEN** `false` is returned and the StringBuilder describes the differences

### Requirement: Eight-phase changelog generation
The generator SHALL produce separate Liquibase models for each of the 8 execution phases. The engine SHALL be selected by `RdbmsIncrementalExecutionContextParameter.transformationMode`: `ZETA` (default) runs in the Epsilon-free `judo-tatami-rdbms2liquibase` artifact; `ETL` is opt-in and needs `hu.blackbelt.judo.tatami:judo-tatami-rdbms2liquibase-etl` on the classpath.

#### Scenario: Generating all phases
- **GIVEN** a base and updated model with structural differences
- **WHEN** `createRdbmsIncrementalExecutionContext(builder)` completes (default mode)
- **THEN** the generator contains LiquibaseModel instances for phases `01_check` through `08_dropBackup`
- **AND** the generated changelog applies on a database holding the base model, after which the stored model equals the updated model

#### Scenario: ETL mode without the add-on
- **GIVEN** `transformationMode=ETL` and no `judo-tatami-rdbms2liquibase-etl` on the classpath
- **WHEN** the incremental step (`createRdbmsIncrementalExecutionContext`) or the full-schema step (`IncrementalLiquibaseExecutor.getLiquibaseFromModel(..., ETL)`) runs
- **THEN** it fails with a message naming `hu.blackbelt.judo.tatami:judo-tatami-rdbms2liquibase-etl`, not with a `NoClassDefFoundError`

#### Scenario: No Epsilon on the classpath
- **GIVEN** the test classpath of `judo-rdbms-schema-incremental`
- **WHEN** `org.eclipse.epsilon.etl.EtlModule` or `hu.blackbelt.judo.tatami.rdbms2liquibase.etl.Rdbms2LiquibaseIncremental` is loaded
- **THEN** a `ClassNotFoundException` is thrown
