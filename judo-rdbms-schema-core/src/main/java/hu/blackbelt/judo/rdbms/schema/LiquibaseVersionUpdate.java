package hu.blackbelt.judo.rdbms.schema;

import com.google.common.collect.ImmutableSet;
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel;
import hu.blackbelt.osgi.liquibase.LiquibaseExecutor;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.exception.LiquibaseException;
import liquibase.resource.AbstractResourceAccessor;
import lombok.extern.slf4j.Slf4j;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static hu.blackbelt.judo.rdbms.schema.LiquibaseModelStreamProvider.getStreamFromLiquibaseModel;

@Slf4j
public class LiquibaseVersionUpdate {
    public static final String INIT_CHANGELOG_XML = "init.changelog.xml";
    private final Pattern standardUrlPattern = Pattern.compile("liquibase/parser/core/xml/(dbchangelog-[\\d\\.]+.xsd)");

    final LiquibaseModel liquibaseModel;

    public LiquibaseVersionUpdate(LiquibaseModel liquibaseModel) {
        this.liquibaseModel = liquibaseModel;
    }

    public void executeInitialVersion(DataSource dataSource) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {

            JdbcConnection jdbcConnection = new JdbcConnection(connection);
            Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(jdbcConnection);
            database.setConnection(jdbcConnection);

            Liquibase liquibase = new Liquibase(INIT_CHANGELOG_XML,
                    new AbstractResourceAccessor() {
                        @Override
                        public Set<InputStream> getResourcesAsStream(String fileName) throws IOException {
                            Matcher matcher = standardUrlPattern.matcher(fileName);
                            if (matcher.matches()) {
                                return ImmutableSet.of(LiquibaseExecutor.class.getClassLoader().getResource(fileName).openStream());
                            } if (fileName.equals(INIT_CHANGELOG_XML)) {
                                return ImmutableSet.of(getStreamFromLiquibaseModel(liquibaseModel));
                            } else {
                                return ImmutableSet.of(this.getClass().getClassLoader().getResourceAsStream(fileName));
                            }
                        }

                        @Override
                        public Set<String> list(String s, String s1, boolean b, boolean b1, boolean b2) throws IOException {
                            return ImmutableSet.of();
                        }

                        @Override
                        public ClassLoader toClassLoader() {
                            return this.getClass().getClassLoader();
                        }
                    }, database);

            log.info("Executing liquibase: " + liquibaseModel.getName());
            synchronized (dataSource) {
                liquibase.update((String) null);
            }

        } catch (LiquibaseException e) {
            log.error("Error on liquibase execution: " + liquibaseModel.getName());
            throw new SQLException("Pre hook failed", e);
        }
    }

}
