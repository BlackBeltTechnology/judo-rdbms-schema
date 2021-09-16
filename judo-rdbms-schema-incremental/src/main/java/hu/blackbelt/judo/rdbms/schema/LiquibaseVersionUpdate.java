package hu.blackbelt.judo.rdbms.schema;

import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel;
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
import java.util.regex.Pattern;

import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModelStreamProvider.getStreamFromLiquibaseModel;

@Slf4j
public class LiquibaseVersionUpdate {
    public static final String INIT_CHANGELOG_XML = "init.changelog.xml";
    private static final Pattern standardUrlPattern = Pattern.compile("liquibase/parser/core/xml/(dbchangelog-[\\d\\.]+.xsd)");

    public static void executeModel(LiquibaseModel liquibaseModel, DataSource dataSource) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {

            JdbcConnection jdbcConnection = new JdbcConnection(connection);
            Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(jdbcConnection);
            database.setConnection(jdbcConnection);

            Liquibase liquibase = new Liquibase(INIT_CHANGELOG_XML,
                    new ClassLoaderResourceAccessor() {
                        @Override
                        public InputStreamList openStreams(String relativeTo, String streamPath) throws IOException {
                            if (streamPath.equals(INIT_CHANGELOG_XML)) {
                                return new InputStreamList(URI.create(streamPath), getStreamFromLiquibaseModel(liquibaseModel));
                            } else {
                                return super.openStreams(relativeTo, streamPath);
                            }
                        }
                    }, database);

            log.info("Executing liquibase: " + liquibaseModel.getName());
            synchronized (dataSource) {
                liquibase.update((String) null);
            }

        } catch (LiquibaseException e) {
            log.error("Error on liquibase execution: " + liquibaseModel.getName());
            throw new SQLException("Execute liquibase failed", e);
        }
    }

    public static void executeLiquibase(String name, Liquibase liquibase, DataSource dataSource) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {

            JdbcConnection jdbcConnection = new JdbcConnection(connection);
            Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(jdbcConnection);
            database.setConnection(jdbcConnection);

            log.info("Executing liquibase: " + name);
            synchronized (dataSource) {
                liquibase.update((String) null);
            }

        } catch (LiquibaseException e) {
            log.error("Error on liquibase execution: " + name);
            throw new SQLException("Execute liquibase failed", e);
        }
    }

}
