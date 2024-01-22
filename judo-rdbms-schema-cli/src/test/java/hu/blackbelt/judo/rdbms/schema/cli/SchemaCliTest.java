package hu.blackbelt.judo.rdbms.schema.cli;

/*-
 * #%L
 * Judo :: RDBMS :: Schema :: Maven :: CLI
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

import com.google.common.collect.ImmutableMap;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.rdbms.schema.incremental.RdbmsModelStreamProvider;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelStoreRepository;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelVersion;
import hu.blackbelt.judo.rdbms.schema.test.fixtures.RdbmsDatasourceByTestCaseExtension;
import hu.blackbelt.judo.rdbms.schema.test.fixtures.RdbmsDatasourceFixture;
import liquibase.Liquibase;
import liquibase.exception.LiquibaseException;
import liquibase.resource.ClassLoaderResourceAccessor;
import liquibase.resource.FileSystemResourceAccessor;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.osgi.framework.Version;

import java.io.*;
import java.sql.SQLException;

import static hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor.*;
import static hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor.RDBMS_MODEL_TYPE;
import static hu.blackbelt.judo.rdbms.schema.incremental.LiquibaseVersionUpdate.executeLiquibase;
import static hu.blackbelt.judo.rdbms.schema.modelstore.VersionFactory.createVersion;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.osgi.framework.Version.parseVersion;

@ExtendWith(MockitoExtension.class)
@ExtendWith(RdbmsDatasourceByTestCaseExtension.class)
@Slf4j
public class SchemaCliTest {
    public static final String TARGET_TEST_CLASSES = "target/test-classes";
    public static final String MODEL_NAME = "TestUpdateAction";
    public static final String BASE_VERSION = "1.0.0";
    public static final String UPDATE_VERSION = "1.0.1";
    public static final String UPDATE_VERSION_2 = "1.0.2";
    public static final String TEST_EXECUTION_FROM_LOCAL_DIRECTORY = "testExecutionFromLocalDirectory";

    public static final String TEST_EXECUTION_FROM_DB_AND_LOCAL_DIRECTORY = "testExecutionFromDbAndLocalDirectory";
    public static final String TEST_APPLY_FROM_DB_AND_LOCAL_DIRECTORY = "testApplyFromDbAndLocalDirectory";

    public static final String REVIEW_SCRIPTS = "review-scripts";

    Liquibase liquibase;
    Liquibase store;
    Liquibase data;

    liquibase.database.Database database;
    ModelStoreRepository modelStoreRepository;
    File baseModelFile;
    File updateModelFile;
    File updateModelFile2;

    @BeforeEach
    void setup(final RdbmsDatasourceFixture datasourceFixture) throws LiquibaseException, IOException, RdbmsModel.RdbmsValidationException, SQLException {

        database = getDatabase(datasourceFixture.getDataSource());
        modelStoreRepository = new ModelStoreRepository(datasourceFixture.getDataSource(), JUDO_MODEL_VERSIONS);
        store = new Liquibase("liquibase/" + datasourceFixture.getDialect() + "-model-store-changelog.xml",
                new ClassLoaderResourceAccessor(this.getClass().getClassLoader()), database);
        ImmutableMap.of("table-name", JUDO_MODEL_VERSIONS).entrySet().stream().forEach(e ->
                store.setChangeLogParameter(e.getKey(), e.getValue()));
        store.update((String) null);

        baseModelFile = new File(TARGET_TEST_CLASSES,
                "models/" + MODEL_NAME + "-rdbms_" + BASE_VERSION + "_" + datasourceFixture.getDialect() + ".model");

        updateModelFile = new File(TARGET_TEST_CLASSES,
                "models/" + MODEL_NAME + "-rdbms_" + UPDATE_VERSION + "_" + datasourceFixture.getDialect() + ".model");

        updateModelFile2 = new File(TARGET_TEST_CLASSES,
                "models/" + MODEL_NAME + "-rdbms_" + UPDATE_VERSION_2 + "_" + datasourceFixture.getDialect() + ".model");

        RdbmsModel rdbmsModel = loadRdbms(new FileInputStream(baseModelFile));
        liquibase = getLiquibaseFromModel(rdbmsModel,
                datasourceFixture.getDialect(),
                database);
        executeLiquibase("initial",
                liquibase,
                database);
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

        data = new Liquibase("initial_data_" + datasourceFixture.getDialect() + ".changelog.xml",
                new FileSystemResourceAccessor(new File(TARGET_TEST_CLASSES, "initial-data")), database);
        data.update((String) null);

    }

    @AfterEach
    void teardown(final RdbmsDatasourceFixture datasourceFixture) {
        datasourceFixture.dropSchema();
    }

    @Test
    void testExecutionFromLocalDirectory(final RdbmsDatasourceFixture datasourceFixture) throws SQLException {
        assertThat(getLatestRdbmsVersion(MODEL_NAME, datasourceFixture.getDataSource()).get(),
                equalTo(createVersion("1.0.0")));

        testGenerationWithLocalBaseModelUpdate1(datasourceFixture, TEST_EXECUTION_FROM_LOCAL_DIRECTORY);
        String[] args = new String[] {
                "execute",
                "--modelName", MODEL_NAME,
                "--baseModelVersion", BASE_VERSION,
                "--updateModelVersion", UPDATE_VERSION,
                "--incrementalDirectory", new File(TARGET_TEST_CLASSES, TEST_EXECUTION_FROM_LOCAL_DIRECTORY).getAbsolutePath(),
                "--dbType", datasourceFixture.getDialect(),
                "--jdbcUrl", datasourceFixture.getJdbcUrl(),
                "--dbUser", datasourceFixture.getUserName(),
                "--dbPassword", datasourceFixture.getPassword()
        };
        SchemaCli.main(args);

        assertThat(getLatestRdbmsVersion(MODEL_NAME, datasourceFixture.getDataSource()).get(),
                equalTo(createVersion("1.0.1")));

        testGenerationWithLocalBaseModelUpdate2(datasourceFixture, TEST_EXECUTION_FROM_LOCAL_DIRECTORY);
        args = new String[] {
                "execute",
                "--modelName", MODEL_NAME,
                "--baseModelVersion", UPDATE_VERSION,
                "--updateModelVersion", UPDATE_VERSION_2,
                "--incrementalDirectory", new File(TARGET_TEST_CLASSES, TEST_EXECUTION_FROM_LOCAL_DIRECTORY).getAbsolutePath(),
                "--dbType", datasourceFixture.getDialect(),
                "--jdbcUrl", datasourceFixture.getJdbcUrl(),
                "--dbUser", datasourceFixture.getUserName(),
                "--dbPassword", datasourceFixture.getPassword()
        };
        SchemaCli.main(args);

        assertThat(getLatestRdbmsVersion(MODEL_NAME, datasourceFixture.getDataSource()).get(),
                equalTo(createVersion("1.0.2")));

    }

    @Test
    void testExecutionFromClassLoader(final RdbmsDatasourceFixture datasourceFixture) throws SQLException {
        assertThat(getLatestRdbmsVersion(MODEL_NAME, datasourceFixture.getDataSource()).get(),
                equalTo(createVersion("1.0.0")));

        String[] args = new String[] {
                "execute",
                "--modelName", MODEL_NAME,
                "--baseModelVersion", BASE_VERSION,
                "--updateModelVersion", UPDATE_VERSION,
                "--dbType", datasourceFixture.getDialect(),
                "--jdbcUrl", datasourceFixture.getJdbcUrl(),
                "--dbUser", datasourceFixture.getUserName(),
                "--dbPassword", datasourceFixture.getPassword()
        };
        SchemaCli.main(args);

        assertThat(getLatestRdbmsVersion(MODEL_NAME, datasourceFixture.getDataSource()).get(),
                equalTo(createVersion("1.0.1")));

    }


    @Test
    void testExecutionFromDbModelAndLocalDirectory(final RdbmsDatasourceFixture datasourceFixture) throws SQLException {
        assertThat(getLatestRdbmsVersion(MODEL_NAME, datasourceFixture.getDataSource()).get(),
                equalTo(createVersion("1.0.0")));

        testGenerationWithDbBaseModelUpdate1(datasourceFixture, TEST_EXECUTION_FROM_DB_AND_LOCAL_DIRECTORY);
        String[] args = new String[] {
                "execute",
                "--modelName", MODEL_NAME,
                "--baseModelVersion", BASE_VERSION,
                "--updateModelVersion", UPDATE_VERSION,
                "--incrementalDirectory", new File(TARGET_TEST_CLASSES, TEST_EXECUTION_FROM_DB_AND_LOCAL_DIRECTORY).getAbsolutePath(),
                "--dbType", datasourceFixture.getDialect(),
                "--jdbcUrl", datasourceFixture.getJdbcUrl(),
                "--dbUser", datasourceFixture.getUserName(),
                "--dbPassword", datasourceFixture.getPassword()
        };
        SchemaCli.main(args);

        assertThat(getLatestRdbmsVersion(MODEL_NAME, datasourceFixture.getDataSource()).get(),
                equalTo(createVersion("1.0.1")));

        testGenerationWithDbBaseModelUpdate2(datasourceFixture, TEST_EXECUTION_FROM_DB_AND_LOCAL_DIRECTORY);
        args = new String[] {
                "execute",
                "--modelName", MODEL_NAME,
                "--baseModelVersion", UPDATE_VERSION,
                "--updateModelVersion", UPDATE_VERSION_2,
                "--incrementalDirectory", new File(TARGET_TEST_CLASSES, TEST_EXECUTION_FROM_DB_AND_LOCAL_DIRECTORY).getAbsolutePath(),
                "--dbType", datasourceFixture.getDialect(),
                "--jdbcUrl", datasourceFixture.getJdbcUrl(),
                "--dbUser", datasourceFixture.getUserName(),
                "--dbPassword", datasourceFixture.getPassword()
        };
        SchemaCli.main(args);

        assertThat(getLatestRdbmsVersion(MODEL_NAME, datasourceFixture.getDataSource()).get(),
                equalTo(createVersion("1.0.2")));

    }

    void testGenerationWithLocalBaseModelUpdate1(final RdbmsDatasourceFixture datasourceFixture, String out) throws SQLException {
        String[] args = new String[] {
                "generate",
                "--modelName", MODEL_NAME,
                "--baseModelFile", baseModelFile.getAbsolutePath(),
                "--updateModelFile", updateModelFile.getAbsolutePath(),
                "--outputDirectory", new File(TARGET_TEST_CLASSES, out).getAbsolutePath(),
                "--reviewScriptDirectory", new File(TARGET_TEST_CLASSES, REVIEW_SCRIPTS).getAbsolutePath(),
                "--dbType", datasourceFixture.getDialect(),
                "--jdbcUrl", datasourceFixture.getJdbcUrl(),
                "--dbUser", datasourceFixture.getUserName(),
                "--dbPassword", datasourceFixture.getPassword()
        };
        SchemaCli.main(args);
    }

    void testGenerationWithLocalBaseModelUpdate2(final RdbmsDatasourceFixture datasourceFixture, String out) throws SQLException {
        String[] args = new String[] {
                "generate",
                "--modelName", MODEL_NAME,
                "--baseModelFile", updateModelFile.getAbsolutePath(),
                "--updateModelFile", updateModelFile2.getAbsolutePath(),
                "--outputDirectory", new File(TARGET_TEST_CLASSES, out).getAbsolutePath(),
                "--reviewScriptDirectory", new File(TARGET_TEST_CLASSES, REVIEW_SCRIPTS).getAbsolutePath(),
                "--dbType", datasourceFixture.getDialect(),
                "--jdbcUrl", datasourceFixture.getJdbcUrl(),
                "--dbUser", datasourceFixture.getUserName(),
                "--dbPassword", datasourceFixture.getPassword()
        };
        SchemaCli.main(args);
    }

    void testGenerationWithDbBaseModelUpdate1(final RdbmsDatasourceFixture datasourceFixture, String out) throws SQLException {
        String[] args = new String[] {
                "generate",
                "--modelName", MODEL_NAME,
                "--updateModelFile", updateModelFile.getAbsolutePath(),
                "--outputDirectory", new File(TARGET_TEST_CLASSES, out).getAbsolutePath(),
                "--reviewScriptDirectory", new File(TARGET_TEST_CLASSES, REVIEW_SCRIPTS).getAbsolutePath(),
                "--dbType", datasourceFixture.getDialect(),
                "--jdbcUrl", datasourceFixture.getJdbcUrl(),
                "--dbUser", datasourceFixture.getUserName(),
                "--dbPassword", datasourceFixture.getPassword()
        };
        SchemaCli.main(args);
    }

    void testGenerationWithDbBaseModelUpdate2(final RdbmsDatasourceFixture datasourceFixture, String out) throws SQLException {
        String[] args = new String[] {
                "generate",
                "--modelName", MODEL_NAME,
                "--updateModelFile", updateModelFile2.getAbsolutePath(),
                "--outputDirectory", new File(TARGET_TEST_CLASSES, out).getAbsolutePath(),
                "--reviewScriptDirectory", new File(TARGET_TEST_CLASSES, REVIEW_SCRIPTS).getAbsolutePath(),
                "--dbType", datasourceFixture.getDialect(),
                "--jdbcUrl", datasourceFixture.getJdbcUrl(),
                "--dbUser", datasourceFixture.getUserName(),
                "--dbPassword", datasourceFixture.getPassword()
        };
        SchemaCli.main(args);
    }
    @Test
    void testApplyFromDB(final RdbmsDatasourceFixture datasourceFixture) throws SQLException {
        assertThat(getLatestRdbmsVersion(MODEL_NAME, datasourceFixture.getDataSource()).get(),
                equalTo(createVersion("1.0.0")));

        String[] args = new String[] {
                "apply",
                "--modelName", MODEL_NAME,
                "--updateModel", updateModelFile.getAbsolutePath(),
                "--reviewScriptDirectory", new File(TARGET_TEST_CLASSES, REVIEW_SCRIPTS).getAbsolutePath(),
                "--outputDirectory", new File(TARGET_TEST_CLASSES, TEST_APPLY_FROM_DB_AND_LOCAL_DIRECTORY).getAbsolutePath(),
                "--dbType", datasourceFixture.getDialect(),
                "--jdbcUrl", datasourceFixture.getJdbcUrl(),
                "--dbUser", datasourceFixture.getUserName(),
                "--dbPassword", datasourceFixture.getPassword()
        };
        SchemaCli.main(args);

        assertThat(getLatestRdbmsVersion(MODEL_NAME, datasourceFixture.getDataSource()).get(),
                equalTo(createVersion("1.0.1")));

        args = new String[] {
                "apply",
                "--modelName", MODEL_NAME,
                "--updateModel", updateModelFile2.getAbsolutePath(),
                "--outputDirectory", new File(TARGET_TEST_CLASSES, TEST_APPLY_FROM_DB_AND_LOCAL_DIRECTORY).getAbsolutePath(),
                "--reviewScriptDirectory", new File(TARGET_TEST_CLASSES, REVIEW_SCRIPTS).getAbsolutePath(),
                "--dbType", datasourceFixture.getDialect(),
                "--jdbcUrl", datasourceFixture.getJdbcUrl(),
                "--dbUser", datasourceFixture.getUserName(),
                "--dbPassword", datasourceFixture.getPassword()
        };
        SchemaCli.main(args);

        assertThat(getLatestRdbmsVersion(MODEL_NAME, datasourceFixture.getDataSource()).get(),
                equalTo(createVersion("1.0.2")));

    }
}
