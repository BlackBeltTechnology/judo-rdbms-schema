package hu.blackbelt.judo.rdbms.schema.test.fixtures;

/*-
 * #%L
 * Judo :: RDBMS :: Schema :: Maven :: Testhelpers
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


import com.atomikos.icatch.jta.UserTransactionManager;
import com.atomikos.jdbc.AtomikosNonXADataSourceBean;
import lombok.Getter;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import net.ttddyy.dsproxy.listener.logging.DefaultQueryLogEntryCreator;
import net.ttddyy.dsproxy.listener.logging.SLF4JQueryLoggingListener;
import org.hsqldb.Server;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.function.Executable;
import org.testcontainers.containers.JdbcDatabaseContainer;
import org.testcontainers.containers.PostgreSQLContainer;

import javax.sql.DataSource;
import javax.transaction.*;
import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.UUID;
import java.util.function.Supplier;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.fail;

@Slf4j
public class RdbmsDatasourceFixture {
    public static final String TARGET_TEST_CLASSES = "target/test-classes";

    public static final String CONTAINER_NONE = "none";
    public static final String CONTAINER_POSTGRESQL = "postgresql";
    public static final String CONTAINER_YUGABYTEDB = "yugabytedb";

    public static final String DIALECT_HSQLDB = "hsqldb";
    public static final String DIALECT_POSTGRESQL = "postgresql";
    public static final String DIALECT_ORACLE = "oracle";

    private static final String HSQLDB_HOST = "localhost";

    @Getter
    protected String dialect = System.getProperty("dialect", DIALECT_HSQLDB);

    @Getter
    protected String container = System.getProperty("container", CONTAINER_NONE);

    @Getter
    protected DataSource dataSource;

    @Getter
    TransactionManager transactionManager;

    @Getter
    String jdbcUrl;

    @Getter
    String userName;

    @Getter
    String password;

    public JdbcDatabaseContainer sqlContainer;
    private Server server = null;

    public void setupDatasource() {
        if (dialect.equals(DIALECT_POSTGRESQL)) {
            if (container.equals(CONTAINER_NONE) || container.equals(CONTAINER_POSTGRESQL)) {
                sqlContainer =
                        (PostgreSQLContainer) new PostgreSQLContainer("postgres:latest").withStartupTimeout(Duration.ofSeconds(600));
            } else if (container.equals(CONTAINER_YUGABYTEDB)) {
                sqlContainer =
                        (YugabytedbSQLContainer) new YugabytedbSQLContainer().withStartupTimeout(Duration.ofSeconds(600));
            }
        }
    }

    public void teardownDatasource() throws Exception {
        if (sqlContainer != null && sqlContainer.isRunning()) {
            sqlContainer.stop();
        }
        if (server != null && !server.isNotRunning()) {
            server.stop();
        }
    }

    public void dropSchema() {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            if (dialect.equals(DIALECT_POSTGRESQL)) {
                statement.execute("select 'drop table \"' || tablename || '\" cascade;' from pg_tables;");
            } else if (dialect.equals(DIALECT_HSQLDB)) {
                statement.execute("TRUNCATE SCHEMA PUBLIC RESTART IDENTITY AND COMMIT NO CHECK");
                //statement.execute("DROP SCHEMA PUBLIC CASCADE");
            }
        } catch (SQLException throwables) {
            throw new RuntimeException("Could not drop schema", throwables);
        }

    }

    @SneakyThrows
    public void prepareDatasources() {
        transactionManager = new UserTransactionManager();

        System.setProperty("com.atomikos.icatch.registered", "true");
        UUID uuid = UUID.randomUUID();
        System.setProperty("com.atomikos.icatch.output_dir", "target/test-classes/tm/data/logs/" + uuid  + "/ ");
        System.setProperty("com.atomikos.icatch.log_base_dir", "target/test-classes/tm/data/logs/"  + uuid + "/");
        AtomikosNonXADataSourceBean ds = new AtomikosNonXADataSourceBean();
        ds.setPoolSize(10);
        ds.setLocalTransactionMode(true);
        ds.setUniqueResourceName("db" + UUID.randomUUID());

        if (dialect.equals(DIALECT_HSQLDB)) {
            String databaseName;
            int port = 0;
            // Probe and bind the address the JDBC URL uses: a wildcard bind also succeeds on a port that
            // another process holds on the loopback address, and clients would then reach that process.
            try (ServerSocket serverSocket = new ServerSocket(0, 0, InetAddress.getByName(HSQLDB_HOST))) {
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
            server.setAddress(HSQLDB_HOST);
            server.setPort(port);
            server.setNoSystemExit(true);
            server.start();

            jdbcUrl = "jdbc:hsqldb:" + "hsql://" +
                    HSQLDB_HOST + ":" + Integer.toString(port) + "/" + databaseName;

            ds.setUniqueResourceName("hsqldb" + UUID.randomUUID());
            ds.setDriverClassName("org.hsqldb.jdbcDriver");
            // ds.setUrl("jdbc:hsqldb:mem:memdb");
            ds.setUrl(jdbcUrl);
            ds.setUser("sa");
            ds.setPassword("");

            userName = "sa";
            password = "";

        } else if (dialect.equals(DIALECT_POSTGRESQL)) {
            sqlContainer.start();
            ds.setDriverClassName(sqlContainer.getDriverClassName());
            ds.setUrl(sqlContainer.getJdbcUrl());
            ds.setUser(sqlContainer.getUsername());
            ds.setPassword(sqlContainer.getPassword());
            jdbcUrl = sqlContainer.getJdbcUrl();
            userName = sqlContainer.getUsername();
            password = sqlContainer.getPassword();

        } else {
            throw new IllegalStateException("Unsupported dialect: " + dialect);
        }

        SLF4JQueryLoggingListener loggingListener = new SLF4JQueryLoggingListener();
        loggingListener.setQueryLogEntryCreator(new DefaultQueryLogEntryCreator());

        /*
        dataSource = ProxyDataSourceBuilder
                .create(ds)
                .name("DATA_SOURCE_PROXY")
                .listener(loggingListener)
                .build(); */
        dataSource = ds;
    }


    public <T extends Throwable> T assertThrowsInTransaction(final Class<T> expectedType, final Executable executable) {
            return Assertions.assertThrows(expectedType, () -> {
                getTransactionManager().begin();
                try {
                    executable.execute();
                } catch (Exception e) {
                    if (getTransactionManager().getStatus() == Status.STATUS_ACTIVE) {
                        getTransactionManager().rollback();
                    }
                } finally {
                    if (getTransactionManager().getStatus() == Status.STATUS_ACTIVE) {
                        getTransactionManager().commit();
                    }
                }
            });
    }

    @SneakyThrows
    public <R> R runInTransaction(Supplier<R> executable) {
        getTransactionManager().begin();
        try {
            return executable.get();
        } catch (Exception e) {
            if (getTransactionManager().getStatus() == Status.STATUS_ACTIVE) {
                getTransactionManager().rollback();
            }
        } finally {
            if (getTransactionManager().getStatus() == Status.STATUS_ACTIVE) {
                getTransactionManager().commit();
            }
        }
        return null;
    }

}
