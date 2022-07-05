package hu.blackbelt.judo.rdbms.schema.incremental;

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
