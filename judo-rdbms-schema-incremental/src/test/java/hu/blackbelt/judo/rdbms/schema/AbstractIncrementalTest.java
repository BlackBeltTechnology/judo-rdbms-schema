package hu.blackbelt.judo.rdbms.schema;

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

import com.google.common.collect.ImmutableMap;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.rdbms.schema.incremental.RdbmsModelStreamProvider;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelStoreRepository;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelVersion;
import hu.blackbelt.judo.rdbms.schema.test.fixtures.RdbmsDatasourceFixture;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.exception.DatabaseException;
import liquibase.exception.LiquibaseException;
import liquibase.exception.LockException;
import liquibase.resource.ClassLoaderResourceAccessor;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.osgi.framework.Version;

import java.sql.SQLException;

import static hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor.*;
import static hu.blackbelt.judo.rdbms.schema.incremental.LiquibaseVersionUpdate.executeLiquibase;
import static hu.blackbelt.judo.rdbms.schema.modelstore.VersionFactory.createVersion;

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

//    @AfterAll
//    public static void killDb(final RdbmsDatasourceFixture datasourceFixture) throws Exception {
//        datasourceFixture.dropSchema();
//        datasourceFixture.teardownDatasource();
//    }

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
                        .version(createVersion(rdbmsModel.getVersion()))
                        .addEntry(ModelVersion.ModelEntry.buildEntry()
                                .modelType(RDBMS_MODEL_TYPE)
                                .data(RdbmsModelStreamProvider.getStreamsFromRdbmsModel(rdbmsModel))
                                .build())
                        .build()
        );

    }
}
