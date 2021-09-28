package hu.blackbelt.judo.rdbms.schema;

import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.rdbms.schema.test.fixtures.RdbmsDatasourceFixture;
import hu.blackbelt.judo.rdbms.schema.test.fixtures.RdbmsDatasourceSingetonExtension;
import liquibase.Liquibase;
import liquibase.exception.DatabaseException;
import liquibase.exception.LockException;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

import static hu.blackbelt.judo.rdbms.schema.CheckRdbmsModelCompatibility.isRdbmsModelIdentical;
import static hu.blackbelt.judo.rdbms.schema.IncrementalLiquibaseExecutor.getLiquibaseFromModel;
import static hu.blackbelt.judo.rdbms.schema.IncrementalLiquibaseExecutor.loadRdbms;
import static hu.blackbelt.judo.rdbms.schema.LiquibaseVersionUpdate.executeLiquibase;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MockitoExtension.class)
@ExtendWith(RdbmsDatasourceSingetonExtension.class)
@Slf4j
public class IncrementalTest {
    private static final String TARGET_TEST_CLASSES = "target/test-classes";

    Liquibase liquibase;

    @AfterEach
    public void purgeDb(final RdbmsDatasourceFixture datasourceFixture) throws LockException, DatabaseException {
        if (liquibase != null && !liquibase.getDatabase().getConnection().isClosed()) {
            liquibase.dropAll();
        }
    }

    @AfterAll
    public static void killDb(final RdbmsDatasourceFixture datasourceFixture) throws Exception {
        datasourceFixture.teardownDatasource();
    }

    @Test
    void testInitialState(final RdbmsDatasourceFixture datasourceFixture) throws RdbmsModel.RdbmsValidationException, IOException, DatabaseException {
        RdbmsModel rdbmsModel = loadRdbms("test", new FileInputStream(new File(TARGET_TEST_CLASSES, "initial_rdbms.model")));

        liquibase = getLiquibaseFromModel(rdbmsModel,
                datasourceFixture.getDialect(),
                datasourceFixture.getDataSource());
    }

    @Test
    void testIdentical(final RdbmsDatasourceFixture datasourceFixture) throws Exception {
        RdbmsModel rdbmsModel = loadRdbms("test",
                new FileInputStream(new File(TARGET_TEST_CLASSES, "initial_rdbms.model")));

        liquibase = getLiquibaseFromModel(rdbmsModel,
                datasourceFixture.getDialect(),
                datasourceFixture.getDataSource());

        RdbmsModel newRdbmsModel = loadRdbms("test",
                new FileInputStream(new File(TARGET_TEST_CLASSES, "initial_rdbms.model")));

        Liquibase newLiquibase = getLiquibaseFromModel(newRdbmsModel,
                datasourceFixture.getDialect(),
                datasourceFixture.getDataSource());
        newLiquibase.getDatabase().close();

        //RdbmsModel incrementalModel = buildRdbmsModel().name("IncrementalModel").build();
        //transformRdbmsIncrementalModel(rdbmsModel,
        //        newRdbmsModel,
        //        incrementalModel,
        //        datasourceFixture.getDialect(),
        //        true);

        StringBuilder report = new StringBuilder();
        assertEquals(true, isRdbmsModelIdentical(rdbmsModel,
                newRdbmsModel,
                datasourceFixture.getDialect(),
                report));

        executeLiquibase("initial", liquibase, datasourceFixture.getDataSource());
    }

    @Test
    void testApplayable(final RdbmsDatasourceFixture datasourceFixture) throws Exception {
        RdbmsModel rdbmsModel = loadRdbms("test",
                new FileInputStream(new File(TARGET_TEST_CLASSES, "initial_rdbms.model")));

        liquibase = getLiquibaseFromModel(rdbmsModel,
                datasourceFixture.getDialect(),
                datasourceFixture.getDataSource());

        RdbmsModel newRdbmsModel = loadRdbms("test",
                new FileInputStream(new File(TARGET_TEST_CLASSES, "auto_applyable.model")));
        Liquibase newLiquibase = getLiquibaseFromModel(newRdbmsModel,
                datasourceFixture.getDialect(),
                datasourceFixture.getDataSource());
        newLiquibase.getDatabase().close();

//        StringBuilder report = new StringBuilder();
//        assertEquals(false, isRdbmsModelIdentical(rdbmsModel,
//                newRdbmsModel,
//                datasourceFixture.getDialect(),
//                report));
//        log.info(report.toString());

        RdbmsIncrementalExecutionContext rdbmsIncrementalExecutionContext =
                RdbmsIncrementalExecutionContext.createRdbmsIncrementalExecutionContext(RdbmsIncrementalExecutionContext.RdbmsIncrementalExecutionContextParameter.builder()
                        .baseModel(rdbmsModel)
                        .newModel(newRdbmsModel)
                        .schemaScripts(new File(TARGET_TEST_CLASSES))
                        .dialect(datasourceFixture.getDialect())
                );

        rdbmsIncrementalExecutionContext.saveChangeSets(new File(TARGET_TEST_CLASSES, "changesetApplayable"));
        rdbmsIncrementalExecutionContext.createMissingScripts(new File(TARGET_TEST_CLASSES, "missingApplayable"));
        rdbmsIncrementalExecutionContext.createBackupDataScripts(new File(TARGET_TEST_CLASSES, "backupApplayable"));

        assertTrue(rdbmsIncrementalExecutionContext.isApplyable());

    }
}
