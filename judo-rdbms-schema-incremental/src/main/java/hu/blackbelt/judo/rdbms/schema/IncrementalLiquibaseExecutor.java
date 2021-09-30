package hu.blackbelt.judo.rdbms.schema;

import com.diogonunes.jcolor.Attribute;
import com.vdurmont.semver4j.Semver;
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.meta.rdbms.support.RdbmsModelResourceSupport;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelStoreRepository;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelVersion;
import hu.blackbelt.judo.tatami.rdbms2liquibase.Rdbms2Liquibase;
import hu.blackbelt.osgi.liquibase.StreamResourceAccessor;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.exception.DatabaseException;
import liquibase.exception.LiquibaseException;
import liquibase.resource.ResourceAccessor;
import lombok.extern.slf4j.Slf4j;

import javax.sql.DataSource;
import java.io.*;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Collections;

import static com.diogonunes.jcolor.Ansi.colorize;
import static com.diogonunes.jcolor.Attribute.*;
import static com.diogonunes.jcolor.Attribute.BOLD;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.SaveArguments.liquibaseSaveArgumentsBuilder;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.buildLiquibaseModel;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseNamespaceFixUriHandler.fixUriOutputStream;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel.LoadArguments.rdbmsLoadArgumentsBuilder;
import static hu.blackbelt.judo.meta.rdbmsDataTypes.support.RdbmsDataTypesModelResourceSupport.registerRdbmsDataTypesMetamodel;
import static hu.blackbelt.judo.meta.rdbmsNameMapping.support.RdbmsNameMappingModelResourceSupport.registerRdbmsNameMappingMetamodel;
import static hu.blackbelt.judo.meta.rdbmsRules.support.RdbmsTableMappingRulesModelResourceSupport.registerRdbmsTableMappingRulesMetamodel;
import static hu.blackbelt.judo.rdbms.schema.CheckRdbmsModelCompatibility.isRdbmsModelIdentical;

@Slf4j
public class IncrementalLiquibaseExecutor {

    public static final String JUDO_MODEL_VERSIONS = "JUDO_MODEL_VERSIONS";
    public static final String RDBMS_MODEL_TYPE = "rdbms";

    private IncrementalLiquibaseExecutor() {
    }

    public static Database getDatabase(DataSource dataSource) {
        Database liquibaseDb = null;
        try {
            Connection connection = dataSource.getConnection();
            JdbcConnection jdbcConnection = new JdbcConnection(connection);
            liquibaseDb = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(jdbcConnection);
            return liquibaseDb;
        } catch (Exception e) {
            if (liquibaseDb != null) {
                log.error("DROP DATABASE", e);
                try {
                    liquibaseDb.close();
                } catch (DatabaseException e2) {
                    throw new RuntimeException(e2);
                }
            }
            throw new RuntimeException(e);
        }
    }

    public static Liquibase getLiquibaseFromModel(RdbmsModel rdbmsModel, String dialect, Database database) {
        try {
            LiquibaseModel liquibaseModel = buildLiquibaseModel().name(rdbmsModel.getName()).build();

            Rdbms2Liquibase.executeRdbms2LiquibaseTransformation(rdbmsModel, liquibaseModel, dialect);

            ByteArrayOutputStream liquibaseStream = new ByteArrayOutputStream();
            liquibaseModel.saveLiquibaseModel(liquibaseSaveArgumentsBuilder()
                    .outputStream(fixUriOutputStream(liquibaseStream)));

            final Liquibase liquibase = new Liquibase(rdbmsModel.getName() + ".changelog.xml",
                    new StreamResourceAccessor(Collections.singletonMap(rdbmsModel.getName() + ".changelog.xml",
                            new ByteArrayInputStream(liquibaseStream.toByteArray()))), database);
            return liquibase;
        } catch (Exception e) {
            if (database != null) {
                log.error("DROP DATABASE", e);
                try {
                    database.close();
                } catch (DatabaseException e2) {
                    throw new RuntimeException(e2);
                }
            }
            throw new RuntimeException(e);
        }
    }

    public static RdbmsModel loadRdbms(String name, InputStream stream) throws RdbmsModel.RdbmsValidationException, IOException {
        RdbmsModel rdbmsModel = RdbmsModel.buildRdbmsModel()
                .name(name)
                .build();

        // The RDBMS model resourceset have to know the mapping models
        registerRdbmsNameMappingMetamodel(rdbmsModel.getResourceSet());
        registerRdbmsDataTypesMetamodel(rdbmsModel.getResourceSet());
        registerRdbmsTableMappingRulesMetamodel(rdbmsModel.getResourceSet());

        rdbmsModel.loadResource(rdbmsLoadArgumentsBuilder()
                .inputStream(stream)
                .name(name)
                .build());

        RdbmsModelResourceSupport rdbmsModelResourceSupport = RdbmsModelResourceSupport.rdbmsModelResourceSupportBuilder()
                .resourceSet(rdbmsModel.getResourceSet())
                .build();
        String modelVersion = rdbmsModelResourceSupport.getStreamOfRdbmsRdbmsModel().findFirst().get().getVersion();
        
        RdbmsModel ret = RdbmsModel.buildRdbmsModel()
                .name(name)
                .resourceSet(rdbmsModel.getResourceSet())
                .version(modelVersion)
                .build();

        return ret;
    }

    public static String getLiquibaseFileName(final LiquibaseModel liquibaseModel, String dialect) {
        return liquibaseModel.getName() + "_" + dialect + ".changeset.xml";
    }

    public static String getRdbmsFileName(final RdbmsModel rdbmsModel, String dialect) {
        return rdbmsModel.getName() + "-rdbms_" + rdbmsModel.getVersion() + "_" + dialect + ".model";
    }

    public static ModelVersion getCurrentRdbmsModelVersion(String modelName, DataSource dataSource) throws SQLException {
        ModelStoreRepository modelStoreRepository = new ModelStoreRepository(dataSource, JUDO_MODEL_VERSIONS);
        ModelVersion modelVersion =
                modelStoreRepository.getLatestVersion(modelName).orElseThrow(() ->
                        new IllegalStateException("No version is loaded to database"));
        return modelVersion;
    }


    public static RdbmsModel getRdbmsModelFromModelVersion(ModelVersion modelVersion) throws
            RdbmsModel.RdbmsValidationException, IOException {

        RdbmsModel rdbmsModel = RdbmsModel.loadRdbmsModel(RdbmsModel.LoadArguments.rdbmsLoadArgumentsBuilder()
                .name(modelVersion.getModelName())
                .inputStream(modelVersion.getEntryByModelType(RDBMS_MODEL_TYPE).getData())
                .uri(org.eclipse.emf.common.util.URI.createURI("base"))
                .build());
        return rdbmsModel;
    }

    public static void addNewModelVersion(RdbmsModel rdbmsModel, DataSource dataSource) {
        ModelStoreRepository modelStoreRepository = new ModelStoreRepository(dataSource, JUDO_MODEL_VERSIONS);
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

    public static void executeIncremental(RdbmsModel baseModel, RdbmsModel updatedModel, ResourceAccessor resourceAccessor,
                                          DataSource dataSource, String dialect, Semver baseVersion, Semver updatedVersion,
                                          LiquibaseModel executedModel, LiquibaseModel dropBackupModel) throws SQLException,
            RdbmsModel.RdbmsValidationException, IOException, LiquibaseException {

        synchronized (dataSource) {

            try (Connection connection = dataSource.getConnection()) {

                ModelVersion modelVersion = getCurrentRdbmsModelVersion(baseModel.getName(), dataSource);
                RdbmsModel databaseModel = getRdbmsModelFromModelVersion(modelVersion);
                Attribute[] VERSION_LAVBEL_COLOR = new Attribute[]{BRIGHT_BLUE_TEXT(), NONE(), BOLD()};
                Attribute[] VERSION_VALUE = new Attribute[]{RED_TEXT(), NONE(), NONE()};
                Attribute[] DECORATOR = new Attribute[]{RED_TEXT(), YELLOW_BACK(), BOLD()};

                StringBuilder report = new StringBuilder();
                if (!isRdbmsModelIdentical(databaseModel, baseModel, dialect, report)) {
                    throw new IllegalStateException("Model in DataBase not compatible with the Incremental's base model: \n" + colorize(report.toString(), VERSION_VALUE));
                }

                log.info("\n" +
                        colorize("=========================================================================", DECORATOR) + "\n" +
                        colorize("Version in database: ", VERSION_LAVBEL_COLOR) + colorize(modelVersion.getVersion(), VERSION_VALUE) + "\n" +
                        colorize("Base model version: ", VERSION_LAVBEL_COLOR) + colorize(baseVersion.toString(), VERSION_VALUE) + "\n" +
                        colorize("Update model version: ", VERSION_LAVBEL_COLOR) + colorize(updatedVersion.toString(), VERSION_VALUE) + "\n" +
                        colorize("=========================================================================", DECORATOR) + "\n");

                JdbcConnection jdbcConnection = new JdbcConnection(connection);
                Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(jdbcConnection);
                database.setConnection(jdbcConnection);

                Liquibase liquibase = new Liquibase(getLiquibaseFileName(executedModel, dialect), resourceAccessor, database);
                log.info("Executing liquibase: " + baseModel.getName());
                liquibase.update((String) null);

                Liquibase dropBackup = new Liquibase(getLiquibaseFileName(dropBackupModel, dialect), resourceAccessor, database);
                log.info("Executing liquibase: " + baseModel.getName());
                dropBackup.update((String) null);

                addNewModelVersion(updatedModel, dataSource);

            }
        }
    }

}
