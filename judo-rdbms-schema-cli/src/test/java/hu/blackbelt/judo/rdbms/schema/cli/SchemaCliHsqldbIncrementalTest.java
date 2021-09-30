package hu.blackbelt.judo.rdbms.schema.cli;

import com.google.common.collect.ImmutableMap;
import com.lexicalscope.jewel.cli.CliFactory;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.rdbms.schema.RdbmsModelStreamProvider;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelStoreRepository;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelVersion;
import liquibase.Liquibase;
import liquibase.exception.DatabaseException;
import liquibase.exception.LiquibaseException;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.hsqldb.Database;
import org.hsqldb.Server;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import javax.sql.DataSource;
import java.io.*;
import java.net.ServerSocket;
import java.sql.SQLException;
import java.util.UUID;

import static hu.blackbelt.judo.rdbms.schema.IncrementalLiquibaseExecutor.*;
import static hu.blackbelt.judo.rdbms.schema.IncrementalLiquibaseExecutor.RDBMS_MODEL_TYPE;
import static hu.blackbelt.judo.rdbms.schema.LiquibaseVersionUpdate.executeLiquibase;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.*;

public class SchemaCliHsqldbIncrementalTest {
    public static final String TARGET_TEST_CLASSES = "target/test-classes";
    public static final String MODEL_NAME = "TestUpdateAction";
    public static final String BASE_VERSION = "1.0.0";
    public static final String UPDATE_VERSION = "1.0.1-eaac34784fdb39e0ea9a84d0d317a80a0094c877";

    private Server server;
    int port = 0;
    String databaseName;

    Liquibase liquibase;
    Liquibase store;
    liquibase.database.Database database;
    ModelStoreRepository modelStoreRepository;
    DataSource dataSource;

    @BeforeEach
    void setup() throws LiquibaseException, IOException, RdbmsModel.RdbmsValidationException, SQLException {
        try (ServerSocket serverSocket = new ServerSocket(0)) {
            assertThat(serverSocket, notNullValue());
            assertThat(serverSocket.getLocalPort(), greaterThan(0));
            port = serverSocket.getLocalPort();
        } catch (IOException e) {
            fail("Port is not available");
        }

        String id = UUID.randomUUID().toString();
        databaseName = "test-" + id;

        server = new Server();
        //server.setLogWriter(new PrintWriter(new LogStream(log, LogStream.Level.INFO)));
        //server.setErrWriter(new PrintWriter(new LogStream(log, LogStream.Level.ERROR)));
        server.setTrace(false);
        server.setSilent(true);
        server.setDatabaseName(0, databaseName);
        server.setDatabasePath(0, new File(TARGET_TEST_CLASSES, databaseName).getAbsolutePath());
        server.setPort(port);
        server.setNoSystemExit(true);
        server.start();

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:hsqldb:" + "hsql://" +
                "localhost" + ":" + Integer.toString(port) + "/" + databaseName);
        config.setUsername("sa");
        config.setPassword("");
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");


        dataSource = new HikariDataSource(config);
        database = getDatabase(dataSource);
        database.getConnection().setAutoCommit(false);
        modelStoreRepository = new ModelStoreRepository(dataSource, JUDO_MODEL_VERSIONS);
        store = new Liquibase("liquibase/hsqldb-model-store-changelog.xml",
                new ClassLoaderResourceAccessor(this.getClass().getClassLoader()), database);
        ImmutableMap.of("table-name", JUDO_MODEL_VERSIONS).entrySet().stream().forEach(e ->
                store.setChangeLogParameter(e.getKey(), e.getValue()));
        store.update((String) null);


        RdbmsModel rdbmsModel = loadRdbms(MODEL_NAME, new FileInputStream(new File(TARGET_TEST_CLASSES,
                (BASE_VERSION + "_to_" + UPDATE_VERSION).replaceAll("\\.", "_") +
                        "/" + MODEL_NAME + "-rdbms_" + BASE_VERSION + "_hsqldb.model")));
        liquibase = getLiquibaseFromModel(rdbmsModel,
                "hsqldb",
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

    @AfterEach
    void teardown() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void testHsqldbFromLocalDirectory() throws SQLException, RdbmsModel.RdbmsValidationException, IOException, LiquibaseException, LiquibaseModel.LiquibaseValidationException {
        String[] args = new String[] {
                "--modelName", MODEL_NAME,
                "--baseVersion", BASE_VERSION,
                "--updateVersion", UPDATE_VERSION,
                "--directory", new File(TARGET_TEST_CLASSES).getAbsolutePath(),
                "--dbType", "hsqldb",
                "--dbHost", "localhost",
                "--dbPort", Integer.toString(port),
                "--dbName", databaseName
        };
        IncrementalSchemeCliParameters params = CliFactory.parseArguments(IncrementalSchemeCliParameters.class, args);
        IncrementalSchemaCli.execute(params, dataSource);
    }

    @Test
    void testHsqldbFromClassLoader() throws SQLException, RdbmsModel.RdbmsValidationException, IOException, LiquibaseException, LiquibaseModel.LiquibaseValidationException {
        String[] args = new String[] {
                "--modelName", MODEL_NAME,
                "--baseVersion", BASE_VERSION,
                "--updateVersion", UPDATE_VERSION,
                "--dbType", "hsqldb",
                "--dbHost", "localhost",
                "--dbPort", Integer.toString(port),
                "--dbName", databaseName
        };
        IncrementalSchemeCliParameters params = CliFactory.parseArguments(IncrementalSchemeCliParameters.class, args);
        IncrementalSchemaCli.execute(params, dataSource);
    }
}