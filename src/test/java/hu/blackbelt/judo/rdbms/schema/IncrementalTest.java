package hu.blackbelt.judo.rdbms.schema;

import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.rdbms.schema.fixtures.RdbmsDatasourceFixture;
import hu.blackbelt.judo.rdbms.schema.fixtures.RdbmsDatasourceSingetonExtension;
import liquibase.Liquibase;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.File;
import java.io.IOException;

import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsIncremental.transformRdbmsIncrementalModel;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel.LoadArguments.rdbmsLoadArgumentsBuilder;
import static hu.blackbelt.judo.meta.rdbmsDataTypes.support.RdbmsDataTypesModelResourceSupport.registerRdbmsDataTypesMetamodel;
import static hu.blackbelt.judo.meta.rdbmsNameMapping.support.RdbmsNameMappingModelResourceSupport.registerRdbmsNameMappingMetamodel;
import static hu.blackbelt.judo.meta.rdbmsRules.support.RdbmsTableMappingRulesModelResourceSupport.registerRdbmsTableMappingRulesMetamodel;
import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(MockitoExtension.class)
@ExtendWith(RdbmsDatasourceSingetonExtension.class)
@Slf4j
public class IncrementalTest {

    /*
    @BeforeEach
    public void insertDb(RdbmsDatasourceFixture datasourceFixture) {
        datasourceFixture
    }
    */

    Liquibase liquibase;

    @AfterEach
    public void purgeDb(final RdbmsDatasourceFixture datasourceFixture) {
        datasourceFixture.dropDatabase(liquibase);
    }

    @AfterAll
    public static void killDb(final RdbmsDatasourceFixture datasourceFixture) throws Exception {
        datasourceFixture.teardownDatasource();
    }

    @Test
    void testInitialState(final RdbmsDatasourceFixture datasourceFixture) throws RdbmsModel.RdbmsValidationException, IOException {
        RdbmsModel rdbmsModel = load(new File(targetDir(), "test-classes/initial_rdbms.model"));

        liquibase = datasourceFixture.getLiquibaseFromModel(rdbmsModel);
    }

    @Test
    void testIdentical(final RdbmsDatasourceFixture datasourceFixture) throws Exception {
        RdbmsModel rdbmsModel = load(new File(targetDir(), "test-classes/initial_rdbms.model"));

        liquibase = datasourceFixture.getLiquibaseFromModel(rdbmsModel);

        RdbmsModel newRdbmsModel = load(new File(targetDir(), "test-classes/initial_rdbms.model"));
        Liquibase newLiquibase = datasourceFixture.getLiquibaseFromModel(newRdbmsModel);

        //RdbmsModel incrementalModel = buildRdbmsModel().name("IncrementalModel").build();
        //transformRdbmsIncrementalModel(rdbmsModel, newRdbmsModel, incrementalModel, datasourceFixture.getDialect(), true);

        StringBuilder report = new StringBuilder();
        assertEquals(true, CheckRdbmsModelCompatibility.isRdbmsModelIdentical(rdbmsModel, newRdbmsModel, datasourceFixture.getDialect(), report));
    }

    @Test
    void testApplayable(final RdbmsDatasourceFixture datasourceFixture) throws Exception {
        RdbmsModel rdbmsModel = load(new File(targetDir(), "test-classes/initial_rdbms.model"));

        liquibase = datasourceFixture.getLiquibaseFromModel(rdbmsModel);

        RdbmsModel newRdbmsModel = load(new File(targetDir(), "test-classes/auto_applyable.model"));
        Liquibase newLiquibase = datasourceFixture.getLiquibaseFromModel(newRdbmsModel);

        StringBuilder report = new StringBuilder();
        assertEquals(false, CheckRdbmsModelCompatibility.isRdbmsModelIdentical(rdbmsModel, newRdbmsModel, datasourceFixture.getDialect(), report));
        log.info(report.toString());


        //RdbmsModel incrementalModel = buildRdbmsModel().name("IncrementalModel").build();
        //transformRdbmsIncrementalModel(rdbmsModel, newRdbmsModel, incrementalModel, datasourceFixture.getDialect(), true);

    }



    public File targetDir(){
        String relPath = getClass().getProtectionDomain().getCodeSource().getLocation().getFile();
        File targetDir = new File(relPath+"../../target");
        if(!targetDir.exists()) {
            targetDir.mkdir();
        }
        return targetDir;
    }

    public RdbmsModel load(File file) throws RdbmsModel.RdbmsValidationException, IOException {
        RdbmsModel rdbmsModel = RdbmsModel.buildRdbmsModel()
                .name("test")
                .build();

        // The RDBMS model resourceset have to know the mapping models
        registerRdbmsNameMappingMetamodel(rdbmsModel.getResourceSet());
        registerRdbmsDataTypesMetamodel(rdbmsModel.getResourceSet());
        registerRdbmsTableMappingRulesMetamodel(rdbmsModel.getResourceSet());

        rdbmsModel.loadResource(rdbmsLoadArgumentsBuilder()
                .file(file)
                .name("test")
                .build());

        return rdbmsModel;
    }
}
