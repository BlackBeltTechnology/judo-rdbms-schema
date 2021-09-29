package hu.blackbelt.judo.rdbms.schema;

import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.rdbms.schema.test.fixtures.RdbmsDatasourceFixture;
import hu.blackbelt.judo.rdbms.schema.test.fixtures.RdbmsDatasourceSingetonExtension;
import hu.blackbelt.judo.tatami.rdbms2liquibase.FileSystemReviewResolver;
import liquibase.Liquibase;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.File;
import java.io.FileInputStream;

import static hu.blackbelt.judo.rdbms.schema.CheckRdbmsModelCompatibility.isRdbmsModelIdentical;
import static hu.blackbelt.judo.rdbms.schema.IncrementalLiquibaseExecutor.getLiquibaseFromModel;
import static hu.blackbelt.judo.rdbms.schema.IncrementalLiquibaseExecutor.loadRdbms;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
@ExtendWith(RdbmsDatasourceSingetonExtension.class)
@Slf4j
public class IncrementalReviewRequiredTest extends AbstractIncrementalTest {

    @Test
    void testIdentical(final RdbmsDatasourceFixture datasourceFixture) throws Exception {
        RdbmsModel rdbmsModel = loadRdbms("test",
                new FileInputStream(new File(TARGET_TEST_CLASSES, "initial_rdbms.model")));

        liquibase = getLiquibaseFromModel(rdbmsModel,
                datasourceFixture.getDialect(),
                datasourceFixture.getDataSource());

        RdbmsModel newRdbmsModel = loadRdbms("test",
                new FileInputStream(new File(TARGET_TEST_CLASSES, "review_required.model")));
        Liquibase newLiquibase = getLiquibaseFromModel(newRdbmsModel,
                datasourceFixture.getDialect(),
                datasourceFixture.getDataSource());
        newLiquibase.getDatabase().close();

        StringBuilder report = new StringBuilder();

        assertFalse(isRdbmsModelIdentical(rdbmsModel,
                newRdbmsModel,
                datasourceFixture.getDialect(),
                report));

        log.warn(report.toString());
    }

    @Test
    void testReviewRequiredAndNotPresented(final RdbmsDatasourceFixture datasourceFixture) throws Exception {
        RdbmsModel rdbmsModel = loadRdbms("test",
                new FileInputStream(new File(TARGET_TEST_CLASSES, "initial_rdbms.model")));

        RdbmsModel newRdbmsModel = loadRdbms("test",
                new FileInputStream(new File(TARGET_TEST_CLASSES, "review_required.model")));

        RdbmsIncrementalGenerator rdbmsIncrementalGenerator =
                RdbmsIncrementalGenerator.createRdbmsIncrementalExecutionContext(RdbmsIncrementalGenerator.RdbmsIncrementalExecutionContextParameter.builder()
                        .baseModel(rdbmsModel)
                        .updatedModel(newRdbmsModel)
                        .schemaScripts(new File(TARGET_TEST_CLASSES))
                        .dialect(datasourceFixture.getDialect())
                );

        File saveDirectory = rdbmsIncrementalGenerator.getSaveDirectory(new File(TARGET_TEST_CLASSES, "review_required_not_presented"));

        rdbmsIncrementalGenerator.save(saveDirectory);

        assertFalse(rdbmsIncrementalGenerator.isApplyable());
    }

    @Test
    void testReviewRequiredAndPresented(final RdbmsDatasourceFixture datasourceFixture) throws Exception {
        RdbmsModel rdbmsModel = loadRdbms("test",
                new FileInputStream(new File(TARGET_TEST_CLASSES, "initial_rdbms.model")));

        RdbmsModel newRdbmsModel = loadRdbms("test",
                new FileInputStream(new File(TARGET_TEST_CLASSES, "review_required.model")));

        RdbmsIncrementalGenerator rdbmsIncrementalGenerator =
                RdbmsIncrementalGenerator.createRdbmsIncrementalExecutionContext(RdbmsIncrementalGenerator.RdbmsIncrementalExecutionContextParameter.builder()
                        .baseModel(rdbmsModel)
                        .updatedModel(newRdbmsModel)
                        .schemaScripts(new File(TARGET_TEST_CLASSES))
                        .reviewResolver(new FileSystemReviewResolver(new File(TARGET_TEST_CLASSES, "review")))
                        .dialect(datasourceFixture.getDialect())
                );

        File saveDirectory = rdbmsIncrementalGenerator.getSaveDirectory(new File(TARGET_TEST_CLASSES, "review_required_presented"));

        rdbmsIncrementalGenerator.save(saveDirectory);

        assertTrue(rdbmsIncrementalGenerator.isApplyable());
    }


}
