package hu.blackbelt.judo.rdbms.schema;

import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.rdbms.schema.incremental.RdbmsIncrementalGenerator;
import hu.blackbelt.judo.rdbms.schema.test.fixtures.RdbmsDatasourceByTestCaseExtension;
import hu.blackbelt.judo.rdbms.schema.test.fixtures.RdbmsDatasourceFixture;
import hu.blackbelt.judo.tatami.rdbms2liquibase.FileSystemReviewResolver;
import liquibase.resource.FileSystemResourceAccessor;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.File;
import java.io.FileInputStream;

import static hu.blackbelt.judo.rdbms.schema.incremental.CheckRdbmsModelCompatibility.isRdbmsModelIdentical;
import static hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
@ExtendWith(RdbmsDatasourceByTestCaseExtension.class)
@Slf4j
public class IncrementalReviewRequiredTest extends AbstractIncrementalTest {

    public static final String MODEL_NAME = "TestUpdateAction";
    public static final String INITIAL_RDBMS = "initial-rdbms_";
    public static final String REVIEWABLE_RDBMS = "reviewable-rdbms_";
    public static final String MODEL = ".model";
    public static final String REVIEW_REQUIRED_NOT_PRESENTED = "review_required_not_presented";
    public static final String REVIEW_REQUIRED_PRESENTED = "review_required_presented";

    @Test
    void testIdentical(final RdbmsDatasourceFixture datasourceFixture) throws Exception {
        RdbmsModel rdbmsModel = loadRdbms(MODEL_NAME,
                new FileInputStream(new File(TARGET_TEST_CLASSES, INITIAL_RDBMS + datasourceFixture.getDialect() + MODEL)));

        RdbmsModel newRdbmsModel = loadRdbms(MODEL_NAME,
                new FileInputStream(new File(TARGET_TEST_CLASSES, REVIEWABLE_RDBMS + datasourceFixture.getDialect() + MODEL)));

        StringBuilder report = new StringBuilder();

        assertFalse(isRdbmsModelIdentical(rdbmsModel,
                newRdbmsModel,
                datasourceFixture.getDialect(),
                report));

        log.warn(report.toString());
    }

    @Test
    void testReviewRequiredAndNotPresented(final RdbmsDatasourceFixture datasourceFixture) throws Exception {
        RdbmsModel rdbmsModel = loadRdbms(MODEL_NAME,
                new FileInputStream(new File(TARGET_TEST_CLASSES, INITIAL_RDBMS + datasourceFixture.getDialect() + MODEL)));

        RdbmsModel newRdbmsModel = loadRdbms(MODEL_NAME,
                new FileInputStream(new File(TARGET_TEST_CLASSES, REVIEWABLE_RDBMS + datasourceFixture.getDialect() + MODEL)));

        RdbmsIncrementalGenerator rdbmsIncrementalGenerator =
                RdbmsIncrementalGenerator.createRdbmsIncrementalExecutionContext(RdbmsIncrementalGenerator.RdbmsIncrementalExecutionContextParameter.builder()
                        .baseModel(rdbmsModel)
                        .updatedModel(newRdbmsModel)
                        .schemaScripts(new File(TARGET_TEST_CLASSES))
                        .dialect(datasourceFixture.getDialect())
                );

        File saveDirectory = rdbmsIncrementalGenerator.getSaveDirectory(new File(TARGET_TEST_CLASSES, REVIEW_REQUIRED_NOT_PRESENTED));

        rdbmsIncrementalGenerator.save(saveDirectory);

        assertFalse(rdbmsIncrementalGenerator.isApplyable());
    }

    @Test
    void testReviewRequiredAndPresented(final RdbmsDatasourceFixture datasourceFixture) throws Exception {
        RdbmsModel rdbmsModel = loadRdbms(MODEL_NAME,
                new FileInputStream(new File(TARGET_TEST_CLASSES, INITIAL_RDBMS + datasourceFixture.getDialect() + MODEL)));

        RdbmsModel newRdbmsModel = loadRdbms(MODEL_NAME,
                new FileInputStream(new File(TARGET_TEST_CLASSES, REVIEWABLE_RDBMS + datasourceFixture.getDialect() + MODEL)));

        RdbmsIncrementalGenerator rdbmsIncrementalGenerator =
                RdbmsIncrementalGenerator.createRdbmsIncrementalExecutionContext(RdbmsIncrementalGenerator.RdbmsIncrementalExecutionContextParameter.builder()
                        .baseModel(rdbmsModel)
                        .updatedModel(newRdbmsModel)
                        .schemaScripts(new File(TARGET_TEST_CLASSES))
                        .reviewResolver(new FileSystemReviewResolver(new File(TARGET_TEST_CLASSES, "review")))
                        .dialect(datasourceFixture.getDialect())
                );

        File saveDirectory = rdbmsIncrementalGenerator.getSaveDirectory(new File(TARGET_TEST_CLASSES, REVIEW_REQUIRED_PRESENTED));

        rdbmsIncrementalGenerator.save(saveDirectory);

        assertTrue(rdbmsIncrementalGenerator.isApplyable());

        executeInitState(datasourceFixture, rdbmsModel);

        rdbmsIncrementalGenerator.executeIncremental(
                new FileSystemResourceAccessor(saveDirectory),
                datasourceFixture.getDataSource());

    }


}
