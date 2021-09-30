package hu.blackbelt.judo.rdbms.schema.cli;

import com.diogonunes.jcolor.Attribute;
import com.lexicalscope.jewel.cli.CliFactory;
import com.vdurmont.semver4j.Semver;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.rdbms.schema.IncrementalLiquibaseExecutor;
import liquibase.exception.LiquibaseException;
import liquibase.resource.ClassLoaderResourceAccessor;
import liquibase.resource.FileSystemResourceAccessor;
import liquibase.resource.InputStreamList;
import liquibase.resource.ResourceAccessor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import javax.sql.DataSource;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.sql.SQLException;
import java.util.Optional;

import static com.diogonunes.jcolor.Ansi.colorize;
import static com.diogonunes.jcolor.Attribute.*;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.LoadArguments.liquibaseLoadArgumentsBuilder;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.loadLiquibaseModel;
import static hu.blackbelt.judo.rdbms.schema.CheckRdbmsModelCompatibility.isRdbmsModelIdentical;
import static hu.blackbelt.judo.rdbms.schema.IncrementalLiquibaseExecutor.loadRdbms;

@Slf4j
public final class IncrementalSchemaCli {

    public static final String COLON = ":";

    private IncrementalSchemaCli() {
    }

    public static void execute(IncrementalSchemeCliParameters params, DataSource dataSource) throws SQLException, IOException, LiquibaseModel.LiquibaseValidationException, RdbmsModel.RdbmsValidationException, LiquibaseException {
        Semver baseVersion = new Semver(params.baseVersion());
        Semver updateVersion = new Semver(params.updateVersion());

        String versionPath = (baseVersion + "_to_" + updateVersion).replaceAll("\\.", "_");

        ResourceAccessor resourceAccessor = new ClassLoaderResourceAccessor(IncrementalSchemaCli.class.getClassLoader()) {
            @Override
            public InputStreamList openStreams(String relativeTo, String streamPath) throws IOException {
                return super.openStreams(versionPath, streamPath);
            }
        };

        if (params.directory() != null && !params.directory().trim().equals("")) {
            resourceAccessor = new FileSystemResourceAccessor(new File(params.directory(), versionPath));
        }

        Attribute[] VERSION_LAVBEL_COLOR = new Attribute[]{BRIGHT_BLUE_TEXT(), NONE(), BOLD()};
        Attribute[] VERSION_VALUE = new Attribute[]{RED_TEXT(), NONE(), NONE()};
        Attribute[] DECORATOR = new Attribute[]{RED_TEXT(), YELLOW_BACK(), BOLD()};

        String baseModelPath = params.modelName() + "-rdbms_" + baseVersion.toString() + "_" + params.dbType() + ".model";
        String updatedModelPath = params.modelName() + "-rdbms_" + updateVersion.toString() + "_" + params.dbType() + ".model";

        String aggregatedIncrementalLiquibaseModelPath =
                "00_" + params.modelName() + "_incremental_" + params.dbType() + ".changeset.xml";
        String dropBackupLiquibaseModelPath =
                "08_dropBackup_" + params.dbType() + ".changeset.xml";

        log.info("\n" +
                colorize("=========================================================================", DECORATOR) + "\n" +
                colorize("Version path: ", VERSION_LAVBEL_COLOR) + colorize(versionPath, VERSION_VALUE) + "\n" +
                colorize("Base RDBMS model path: ", VERSION_LAVBEL_COLOR) + colorize(baseModelPath, VERSION_VALUE) + "\n" +
                colorize("Updated RDBMS model path: ", VERSION_LAVBEL_COLOR) + colorize(updatedModelPath, VERSION_VALUE) + "\n" +
                colorize("Aggregated Incremental Liquibase Model Path: ", VERSION_LAVBEL_COLOR) + colorize(aggregatedIncrementalLiquibaseModelPath, VERSION_VALUE) + "\n" +
                colorize("Drop Backup Liquibase Model Path: ", VERSION_LAVBEL_COLOR) + colorize(dropBackupLiquibaseModelPath, VERSION_VALUE) + "\n" +
                colorize("=========================================================================", DECORATOR) + "\n");

        InputStream baseModelStream = Optional.ofNullable(resourceAccessor.openStream(null, baseModelPath))
                .orElseThrow(() -> new IllegalStateException("Could not open: " + baseModelPath));

        InputStream updatedModelStream = Optional.ofNullable(resourceAccessor.openStream(null, updatedModelPath))
                .orElseThrow(() -> new IllegalStateException("Could not open: " + updatedModelPath));

        InputStream aggregatedIncrementalLiquibaseModelStream = Optional.ofNullable(resourceAccessor.openStream(null,
                aggregatedIncrementalLiquibaseModelPath))
                .orElseThrow(() -> new IllegalStateException("Could not open: " + aggregatedIncrementalLiquibaseModelPath));
        InputStream dropBackupLiquibaseModelStream = Optional.ofNullable(resourceAccessor.openStream(null,
                dropBackupLiquibaseModelPath))
                .orElseThrow(() -> new IllegalStateException("Could not open: " + dropBackupLiquibaseModelPath));

        RdbmsModel rdbmsModel = loadRdbms(params.modelName(), baseModelStream);
        RdbmsModel updatedModel = loadRdbms(params.modelName(), updatedModelStream);

        LiquibaseModel liquibaseModel = loadLiquibaseModel(liquibaseLoadArgumentsBuilder()
                .name("00_" + rdbmsModel.getName() + "_incremental")
                .inputStream(aggregatedIncrementalLiquibaseModelStream));
        LiquibaseModel dropBackupTablesLiquibaseModel = loadLiquibaseModel(liquibaseLoadArgumentsBuilder()
                .name("08_dropBackup")
                .inputStream(dropBackupLiquibaseModelStream));

        IncrementalLiquibaseExecutor.executeIncremental(rdbmsModel, updatedModel, resourceAccessor,
                dataSource, params.dbType(), baseVersion, updateVersion, liquibaseModel, dropBackupTablesLiquibaseModel);

    }

    public static void main(String [] args) throws SQLException {
        IncrementalSchemeCliParameters params = CliFactory.parseArguments(IncrementalSchemeCliParameters.class, args);
        DataSource dataSource = resolveDbType(params);
        try {
            execute(params, dataSource);
        } catch (Exception e) {
            log.error(e.getMessage(), e);
            System.exit(3);
        }
    }

        @SuppressWarnings("checkstyle:illegalcatch")
    public static DataSource resolveDbType(IncrementalSchemeCliParameters params) throws SQLException {
        try {
            Class.forName("org.hsqldb.jdbcDriver");
            Class.forName("org.postgresql.Driver");
        } catch (Exception e) {
            throw new SQLException("ERROR: failed to load JDBC driver.", e);
        }

        HikariConfig config = new HikariConfig();
        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");

        if ("hsqldb".equals(params.dbType())) {

            if (params.dbHost() != null && !params.dbHost().trim().equals("")) {
                String user = "sa";
                String password = "";
                if (params.dbUser() != null && !params.dbUser().trim().equals("")) {
                    user = params.dbUser();
                }
                if (params.dbPassword() != null && !params.dbPassword().trim().equals("")) {
                    password = params.dbPassword();
                }
                config.setJdbcUrl("jdbc:hsqldb:" + "hsql://" +
                        params.dbHost() + ":" + params.dbPort() + "/" + params.dbName());
                config.setUsername(user);
                config.setPassword(password);
            } else {
                config.setJdbcUrl("jdbc:hsqldb:mem:testdn");
                config.setUsername("sa");
                config.setPassword("");
            }
        } else if ("postgresql".equals(params.dbType())) {
                config.setJdbcUrl("jdbc:postgresql://" + params.dbHost() + COLON + params.dbPort() + "/" + params.dbName());
                config.setUsername(params.dbUser());
                config.setPassword(params.dbPassword());
        } else {
            throw new SQLException("Unknown dbType: " + params.dbType());
        }
        return new HikariDataSource(config);
    }


}

