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

import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel;
import hu.blackbelt.osgi.liquibase.LiquibaseExecutor;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.exception.LiquibaseException;
import liquibase.resource.ClassLoaderResourceAccessor;
import liquibase.resource.InputStreamList;
import lombok.extern.slf4j.Slf4j;

import javax.sql.DataSource;
import java.io.IOException;
import java.net.URI;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModelStreamProvider.getStreamFromLiquibaseModel;

@Slf4j
public class LiquibaseVersionUpdate {
    public static final String INIT_CHANGELOG_XML = "init.changelog.xml";
    private static final Pattern standardUrlPattern = Pattern.compile("www.liquibase.org/xml/ns/dbchangelog/(dbchangelog-[\\d\\.]+.xsd)");

    public static void executeModel(LiquibaseModel liquibaseModel, Database database) throws SQLException {
        try {
            Liquibase liquibase = new Liquibase(INIT_CHANGELOG_XML,
                    new ClassLoaderResourceAccessor() {
                        @Override
                        public InputStreamList openStreams(String relativeTo, String streamPath) throws IOException {
                            Matcher matcher = standardUrlPattern.matcher(streamPath);
                            if (matcher.matches()) {
                                return new InputStreamList(URI.create(streamPath),
                                        LiquibaseExecutor.class.getClassLoader().getResource(streamPath).openStream());
                            } else if (streamPath.equals(INIT_CHANGELOG_XML)) {
                                return new InputStreamList(URI.create(streamPath), getStreamFromLiquibaseModel(liquibaseModel));
                            } else {
                                return super.openStreams(relativeTo, streamPath);
                            }
                        }
                    }, database);
            log.info("Executing liquibase: " + liquibaseModel.getName());
            liquibase.update((String) null);
        } catch (LiquibaseException e) {
            throw new SQLException("Execute liquibase failed", e);
        }
    }


    public static void executeModel(LiquibaseModel liquibaseModel, Connection connection) throws SQLException {
        try {
            JdbcConnection jdbcConnection = new JdbcConnection(connection);
            Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(jdbcConnection);
            database.setConnection(jdbcConnection);
            executeModel(liquibaseModel, database);
        } catch (LiquibaseException e) {
            throw new SQLException("Execute liquibase failed", e);
        }
    }

    public static void executeModel(LiquibaseModel liquibaseModel, DataSource dataSource) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {

            synchronized (dataSource) {
                executeModel(liquibaseModel, connection);
            }
        }
    }

    public static void executeLiquibase(String name, Liquibase liquibase, Database database) throws SQLException {
        try {
            log.info("Executing liquibase: " + name);
            synchronized (database) {
                liquibase.update((String) null);
            }

        } catch (LiquibaseException e) {
            throw new SQLException("Execute liquibase failed", e);
        }
    }

}
