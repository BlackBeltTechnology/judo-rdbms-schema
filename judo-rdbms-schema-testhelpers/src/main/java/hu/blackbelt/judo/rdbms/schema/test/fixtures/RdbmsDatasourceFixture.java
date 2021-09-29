package hu.blackbelt.judo.rdbms.schema.test.fixtures;


import com.atomikos.icatch.jta.UserTransactionManager;
import com.atomikos.jdbc.AtomikosNonXADataSourceBean;
import lombok.Getter;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import net.ttddyy.dsproxy.listener.logging.DefaultQueryLogEntryCreator;
import net.ttddyy.dsproxy.listener.logging.SLF4JQueryLoggingListener;
import net.ttddyy.dsproxy.support.ProxyDataSourceBuilder;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.function.Executable;
import org.testcontainers.containers.JdbcDatabaseContainer;
import org.testcontainers.containers.PostgreSQLContainer;

import javax.sql.DataSource;
import javax.transaction.*;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.UUID;
import java.util.function.Supplier;

@Slf4j
public class RdbmsDatasourceFixture {

    public static final String CONTAINER_NONE = "none";
    public static final String CONTAINER_POSTGRESQL = "postgresql";
    public static final String CONTAINER_YUGABYTEDB = "yugabytedb";

    public static final String DIALECT_HSQLDB = "hsqldb";
    public static final String DIALECT_POSTGRESQL = "postgresql";
    public static final String DIALECT_ORACLE = "oracle";

    @Getter
    protected String dialect = System.getProperty("dialect", DIALECT_HSQLDB);

    @Getter
    protected String container = System.getProperty("container", CONTAINER_NONE);

    @Getter
    protected DataSource dataSource;

    @Getter
    TransactionManager transactionManager;

    public JdbcDatabaseContainer sqlContainer;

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
    }

    public void dropSchema() {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            if (dialect.equals(DIALECT_POSTGRESQL)) {
                statement.execute("SELECT\n" +
                        "  'DROP TABLE IF EXISTS \"' || tablename || '\" CASCADE;' \n" +
                        "from\n" +
                        "  pg_tables WHERE schemaname = 'public';");
            } else if (dialect.equals(DIALECT_HSQLDB)) {
                statement.execute("DROP SCHEMA PUBLIC CASCADE");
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
            ds.setUniqueResourceName("hsqldb" + UUID.randomUUID());
            ds.setDriverClassName("org.hsqldb.jdbcDriver");
            ds.setUrl("jdbc:hsqldb:mem:memdb");
            ds.setUser("sa");
            ds.setPassword("saPassword");
        } else if (dialect.equals(DIALECT_POSTGRESQL)) {
            sqlContainer.start();
            ds.setDriverClassName(sqlContainer.getDriverClassName());
            ds.setUrl(sqlContainer.getJdbcUrl());
            ds.setUser(sqlContainer.getUsername());
            ds.setPassword(sqlContainer.getPassword());
        } else {
            throw new IllegalStateException("Unsupported dialect: " + dialect);
        }

        SLF4JQueryLoggingListener loggingListener = new SLF4JQueryLoggingListener();
        loggingListener.setQueryLogEntryCreator(new DefaultQueryLogEntryCreator());

        dataSource = ProxyDataSourceBuilder
                .create(ds)
                .name("DATA_SOURCE_PROXY")
                .listener(loggingListener)
                .build();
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
