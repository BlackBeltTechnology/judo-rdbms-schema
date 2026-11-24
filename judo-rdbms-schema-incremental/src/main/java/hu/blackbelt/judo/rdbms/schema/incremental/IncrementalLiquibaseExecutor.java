package hu.blackbelt.judo.rdbms.schema.incremental;

/*-
 * #%L
 * Judo :: RDBMS :: Schema :: Maven :: Incremental
 * %%
 * Copyright (C) 2018 - 2023 BlackBelt Technology
 * %%
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0.
 *
 * This Source Code may also be made available under the following Secondary
 * Licenses when the conditions for such availability set forth in the Eclipse
 * Public License, v. 2.0 are satisfied: GNU General Public License, version 2
 * with the GNU Classpath Exception which is
 * available at https://www.gnu.org/software/classpath/license.html.
 *
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 * #L%
 */

import com.diogonunes.jcolor.Attribute;
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModelStreamProvider;
import hu.blackbelt.judo.meta.rdbms.support.RdbmsModelResourceSupport;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelStoreRepository;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelVersion;
import hu.blackbelt.judo.tatami.core.TransformationMode;
import hu.blackbelt.judo.tatami.core.etl.EtlEngineRegistry;
import hu.blackbelt.judo.tatami.rdbms2liquibase.Rdbms2LiquibaseEtlEngine;
import hu.blackbelt.judo.tatami.rdbms2liquibase.zeta.Rdbms2LiquibaseZetaTransformation;
import hu.blackbelt.osgi.liquibase.StreamResourceAccessor;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.exception.DatabaseException;
import liquibase.resource.ResourceAccessor;
import lombok.extern.slf4j.Slf4j;
import org.osgi.framework.Version;

import javax.sql.DataSource;
import java.io.*;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Collections;
import java.util.Optional;

import static com.diogonunes.jcolor.Ansi.colorize;
import static com.diogonunes.jcolor.Attribute.*;
import static com.diogonunes.jcolor.Attribute.BRIGHT_BLACK_TEXT;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.SaveArguments.liquibaseSaveArgumentsBuilder;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.buildLiquibaseModel;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseNamespaceFixUriHandler.fixUriOutputStream;
import static hu.blackbelt.judo.meta.rdbms.runtime.CheckRdbmsModelCompatibility.isRdbmsModelIdentical;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsCloneUtil.cloneRdbms;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel.LoadArguments.rdbmsLoadArgumentsBuilder;
import static hu.blackbelt.judo.meta.rdbmsDataTypes.support.RdbmsDataTypesModelResourceSupport.registerRdbmsDataTypesMetamodel;
import static hu.blackbelt.judo.meta.rdbmsNameMapping.support.RdbmsNameMappingModelResourceSupport.registerRdbmsNameMappingMetamodel;
import static hu.blackbelt.judo.meta.rdbmsRules.support.RdbmsTableMappingRulesModelResourceSupport.registerRdbmsTableMappingRulesMetamodel;
import static hu.blackbelt.judo.rdbms.schema.incremental.RdbmsIncrementalGenerator.createRdbmsIncrementalExecutionContext;
import static hu.blackbelt.judo.rdbms.schema.modelstore.VersionFactory.createVersion;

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
        return getLiquibaseFromModel(rdbmsModel, dialect, database, TransformationMode.ZETA);
    }

    /**
     * Builds a Liquibase instance for the full schema of {@code rdbmsModel}.
     *
     * @param transformationMode {@code ZETA} (Java engine, default) or {@code ETL} (needs the optional
     *                           {@code judo-tatami-rdbms2liquibase-etl} add-on; without it the call fails naming
     *                           {@link Rdbms2LiquibaseEtlEngine#ARTIFACT_COORDINATES})
     * See change: rdbms-incremental-without-epsilon.
     */
    public static Liquibase getLiquibaseFromModel(RdbmsModel rdbmsModel, String dialect, Database database,
                                                  TransformationMode transformationMode) {
        try {
            LiquibaseModel liquibaseModel = buildLiquibaseModel().name(rdbmsModel.getName()).build();

            if (transformationMode == null || transformationMode.isZeta()) {
                registerRdbmsNameMappingMetamodel(rdbmsModel.getResourceSet());
                registerRdbmsDataTypesMetamodel(rdbmsModel.getResourceSet());
                registerRdbmsTableMappingRulesMetamodel(rdbmsModel.getResourceSet());
                Rdbms2LiquibaseZetaTransformation.builder()
                        .rdbmsModel(rdbmsModel)
                        .liquibaseModel(liquibaseModel)
                        .dialect(dialect)
                        .build()
                        .execute();
            } else {
                EtlEngineRegistry.require(Rdbms2LiquibaseEtlEngine.class, Rdbms2LiquibaseEtlEngine.ARTIFACT_COORDINATES)
                        .execute(rdbmsModel, liquibaseModel, dialect, null, false, true, true);
            }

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

    public static RdbmsModel loadRdbms(InputStream stream) throws RdbmsModel.RdbmsValidationException, IOException {
        RdbmsModel rdbmsModel = RdbmsModel.buildRdbmsModel()
                .build();

        // The RDBMS model resourceset have to know the mapping models
        registerRdbmsNameMappingMetamodel(rdbmsModel.getResourceSet());
        registerRdbmsDataTypesMetamodel(rdbmsModel.getResourceSet());
        registerRdbmsTableMappingRulesMetamodel(rdbmsModel.getResourceSet());

        rdbmsModel.loadResource(rdbmsLoadArgumentsBuilder()
                .inputStream(stream)
                .build());

        RdbmsModelResourceSupport rdbmsModelResourceSupport = RdbmsModelResourceSupport.rdbmsModelResourceSupportBuilder()
                .resourceSet(rdbmsModel.getResourceSet())
                .build();
        String modelVersion = rdbmsModelResourceSupport.getStreamOfRdbmsRdbmsModel().findFirst().get().getVersion();

        RdbmsModel ret = RdbmsModel.buildRdbmsModel()
                .resourceSet(rdbmsModel.getResourceSet())
                .build();

        return ret;
    }

    public static String getLiquibaseFileName(final LiquibaseModel liquibaseModel, String dialect) {
        return liquibaseModel.getName() + "_" + dialect + ".changeset.xml";
    }

    public static String getRdbmsFileName(final RdbmsModel rdbmsModel, String dialect) {
        return rdbmsModel.getName() + "-rdbms_" + rdbmsModel.getVersion() + "_" + dialect + ".model";
    }

    public static ModelVersion getLatestRdbmsModelVersion(String modelName, DataSource dataSource) throws SQLException {
        ModelStoreRepository modelStoreRepository = new ModelStoreRepository(dataSource, JUDO_MODEL_VERSIONS);
        ModelVersion modelVersion =
                modelStoreRepository.getLatestModelVersion(modelName).orElseThrow(() ->
                        new IllegalStateException("No version is loaded to database"));
        return modelVersion;
    }

    public static Optional<Version> getLatestRdbmsVersion(String modelName, DataSource dataSource) throws SQLException {
        ModelStoreRepository modelStoreRepository = new ModelStoreRepository(dataSource, JUDO_MODEL_VERSIONS);
        return modelStoreRepository.getLatestVersion(modelName);
    }


    public static RdbmsModel getRdbmsModelFromModelVersion(ModelVersion modelVersion) throws
            RdbmsModel.RdbmsValidationException, IOException {

        RdbmsModel rdbmsModel = RdbmsModel.buildRdbmsModel()
                .build();

        // The RDBMS model resourceset have to know the mapping models
        registerRdbmsNameMappingMetamodel(rdbmsModel.getResourceSet());
        registerRdbmsDataTypesMetamodel(rdbmsModel.getResourceSet());
        registerRdbmsTableMappingRulesMetamodel(rdbmsModel.getResourceSet());

        rdbmsModel.loadResource(rdbmsLoadArgumentsBuilder()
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
                        .version(createVersion(rdbmsModel.getVersion()))
                        .addEntry(ModelVersion.ModelEntry.buildEntry()
                                .modelType(RDBMS_MODEL_TYPE)
                                .data(RdbmsModelStreamProvider.getStreamsFromRdbmsModel(rdbmsModel))
                                .build())
                        .build()
        );
    }

    public static void executeIncremental(RdbmsModel baseModel, RdbmsModel updatedModel, ResourceAccessor resourceAccessor,
                                          DataSource dataSource, String dialect, Version baseVersion, Version updatedVersion,
                                          LiquibaseModel executedModel, LiquibaseModel dropBackupModel, boolean useXmiId, boolean ignoreReview) throws Exception {
        executeIncremental(baseModel, updatedModel, resourceAccessor, dataSource, dialect, baseVersion, updatedVersion,
                executedModel, dropBackupModel, useXmiId, ignoreReview, TransformationMode.ZETA);
    }

    public static void executeIncremental(RdbmsModel baseModel, RdbmsModel updatedModel, ResourceAccessor resourceAccessor,
                                          DataSource dataSource, String dialect, Version baseVersion, Version updatedVersion,
                                          LiquibaseModel executedModel, LiquibaseModel dropBackupModel, boolean useXmiId, boolean ignoreReview,
                                          TransformationMode transformationMode) throws Exception {

        synchronized (dataSource) {

            try (Connection connection = dataSource.getConnection()) {

                ModelVersion modelVersion = getLatestRdbmsModelVersion(baseModel.getName(), dataSource);
                RdbmsModel databaseModel = cloneRdbms(getRdbmsModelFromModelVersion(modelVersion), null, useXmiId);

                StringBuilder report = new StringBuilder();
                if (!isRdbmsModelIdentical(
                        databaseModel,
                        baseModel, dialect, report, useXmiId)) {
                    throw new IllegalStateException("Model in DataBase not compatible with the Incremental's base model: \n" + colorize(report.toString(), RED_TEXT()));
                }

                log.info("\n" +
                        colorize("=========================================================================", new Attribute[]{RED_TEXT(), YELLOW_BACK(), BOLD()}) + "\n" +
                        colorize("Version in database: ", BRIGHT_BLACK_TEXT()) + colorize(modelVersion.getVersion().toString(), RED_TEXT()) + "\n" +
                        colorize("Base model version: ", BRIGHT_BLACK_TEXT()) + colorize(baseVersion.toString(), RED_TEXT()) + "\n" +
                        colorize("Update model version: ", BRIGHT_BLACK_TEXT()) + colorize(updatedVersion.toString(), RED_TEXT()) + "\n" +
                        colorize("=========================================================================", new Attribute[]{RED_TEXT(), YELLOW_BACK(), BOLD()}) + "\n");


                RdbmsIncrementalGenerator rdbmsIncrementalGenerator =
                        createRdbmsIncrementalExecutionContext(RdbmsIncrementalGenerator.RdbmsIncrementalExecutionContextParameter.builder()
                                .baseModel(cloneRdbms(baseModel, null, useXmiId))
                                .updatedModel(cloneRdbms(updatedModel, null, useXmiId))
                                .dialect(dialect)
                                .useXmiId(useXmiId)
                                .ignoreReview(ignoreReview)
                                .transformationMode(transformationMode)
                                .reviewResolver(new ResourceAccessorReviewResolver(resourceAccessor))
                        );

                StringBuilder missing = new StringBuilder();
                rdbmsIncrementalGenerator.getMissingSqlScripts().forEach((name, message) -> {
                    if (missing.toString().length() == 0) {
                        missing.append("\n\nMissing scripts: \n\n");
                    }
                    missing.append(name + " - " + message + "\n");
                });
                if (missing.toString().length() > 0) {
                    throw new IllegalStateException(missing.toString());
                }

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
