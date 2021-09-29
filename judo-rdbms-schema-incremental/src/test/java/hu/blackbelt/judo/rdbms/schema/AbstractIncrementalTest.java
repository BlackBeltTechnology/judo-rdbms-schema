package hu.blackbelt.judo.rdbms.schema;

import com.google.common.collect.ImmutableMap;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.meta.rdbms.support.RdbmsModelResourceSupport;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelStoreRepository;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelVersion;
import hu.blackbelt.judo.rdbms.schema.test.fixtures.RdbmsDatasourceFixture;
import hu.blackbelt.judo.rdbms.schema.test.fixtures.RdbmsDatasourceSingetonExtension;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.exception.DatabaseException;
import liquibase.exception.LiquibaseException;
import liquibase.exception.LockException;
import liquibase.resource.ClassLoaderResourceAccessor;
import liquibase.resource.FileSystemResourceAccessor;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;

import static hu.blackbelt.judo.rdbms.schema.CheckRdbmsModelCompatibility.isRdbmsModelIdentical;
import static hu.blackbelt.judo.rdbms.schema.IncrementalLiquibaseExecutor.*;
import static hu.blackbelt.judo.rdbms.schema.LiquibaseVersionUpdate.executeLiquibase;
import static hu.blackbelt.judo.rdbms.schema.RdbmsIncrementalGenerator.JUDO_MODEL_VERSIONS;
import static hu.blackbelt.judo.rdbms.schema.RdbmsIncrementalGenerator.RDBMS_MODEL_TYPE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Slf4j
public abstract class AbstractIncrementalTest {
    public static final String TARGET_TEST_CLASSES = "target/test-classes";

    Liquibase liquibase;
    Liquibase store;
    Database database;
    ModelStoreRepository modelStoreRepository;

    @BeforeEach
    public void initLiquibaseDatabase(final RdbmsDatasourceFixture datasourceFixture) throws LiquibaseException {
        database = getDatabase(datasourceFixture.getDataSource());
        database.getConnection().setAutoCommit(false);
        modelStoreRepository = new ModelStoreRepository(datasourceFixture.getDataSource(), JUDO_MODEL_VERSIONS);
        store = new Liquibase("liquibase/" + datasourceFixture.getDialect() + "-model-store-changelog.xml",
                new ClassLoaderResourceAccessor(this.getClass().getClassLoader()), database);
        ImmutableMap.of("table-name", JUDO_MODEL_VERSIONS).entrySet().stream().forEach(e ->
                store.setChangeLogParameter(e.getKey(), e.getValue()));

        store.update((String) null);

    }

    @AfterEach
    public void purgeDb(final RdbmsDatasourceFixture datasourceFixture) throws LockException, DatabaseException {
        if (liquibase != null) {
            liquibase.dropAll();
        }
        if (store != null) {
            store.dropAll();
        }
        if (database != null) {
            database.commit();
        }
        datasourceFixture.dropSchema();
        if (database != null && !database.getConnection().isClosed()) {
            database.close();
        }
    }

    @AfterAll
    public static void killDb(final RdbmsDatasourceFixture datasourceFixture) throws Exception {
        datasourceFixture.dropSchema();
        datasourceFixture.teardownDatasource();
    }

    /*
    @Test
    void testInitialState(final RdbmsDatasourceFixture datasourceFixture) throws RdbmsModel.RdbmsValidationException, IOException, DatabaseException {
        RdbmsModel rdbmsModel = loadRdbms("test", new FileInputStream(new File(TARGET_TEST_CLASSES, "initial_rdbms.model")));

        liquibase = getLiquibaseFromModel(rdbmsModel,
                datasourceFixture.getDialect(),
                datasourceFixture.getDataSource());
    } */

    protected void executeInitState(final RdbmsDatasourceFixture datasourceFixture, RdbmsModel rdbmsModel) throws SQLException, LiquibaseException {
        liquibase = getLiquibaseFromModel(rdbmsModel,
                datasourceFixture.getDialect(),
                database);

        executeLiquibase("initial",
                liquibase,
                database);

        modelStoreRepository.addVersion(
                ModelVersion.buildVersion()
                        .modelName(rdbmsModel.getName())
                        .version(rdbmsModel.getVersion())
                        .addEntry(ModelVersion.ModelEntry.buildEntry()
                                .modelType(RDBMS_MODEL_TYPE)
                                .data(RdbmsModelStreamProvider.getStreamsFromRdbmsModel(rdbmsModel))
                                .build())
                        .build()
        );

    }
}
