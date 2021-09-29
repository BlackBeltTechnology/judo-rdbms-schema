package hu.blackbelt.judo.rdbms.schema;

import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.tatami.rdbms2liquibase.Rdbms2Liquibase;
import hu.blackbelt.osgi.liquibase.StreamResourceAccessor;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.exception.DatabaseException;
import lombok.extern.slf4j.Slf4j;

import javax.sql.DataSource;
import java.io.*;
import java.sql.Connection;
import java.util.Collections;

import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.SaveArguments.liquibaseSaveArgumentsBuilder;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.buildLiquibaseModel;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseNamespaceFixUriHandler.fixUriOutputStream;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel.LoadArguments.rdbmsLoadArgumentsBuilder;
import static hu.blackbelt.judo.meta.rdbmsDataTypes.support.RdbmsDataTypesModelResourceSupport.registerRdbmsDataTypesMetamodel;
import static hu.blackbelt.judo.meta.rdbmsNameMapping.support.RdbmsNameMappingModelResourceSupport.registerRdbmsNameMappingMetamodel;
import static hu.blackbelt.judo.meta.rdbmsRules.support.RdbmsTableMappingRulesModelResourceSupport.registerRdbmsTableMappingRulesMetamodel;

@Slf4j
public class IncrementalLiquibaseExecutor {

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

        return rdbmsModel;
    }

}
