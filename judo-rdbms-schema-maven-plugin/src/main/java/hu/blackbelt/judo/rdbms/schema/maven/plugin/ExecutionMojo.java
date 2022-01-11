package hu.blackbelt.judo.rdbms.schema.maven.plugin;

import com.diogonunes.jcolor.Attribute;
import com.vdurmont.semver4j.Semver;
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor;
import liquibase.resource.ClassLoaderResourceAccessor;
import liquibase.resource.FileSystemResourceAccessor;
import liquibase.resource.InputStreamList;
import liquibase.resource.ResourceAccessor;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.*;
import org.osgi.framework.Version;

import javax.sql.DataSource;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.sql.SQLException;
import java.util.Optional;

import static com.diogonunes.jcolor.Ansi.colorize;
import static com.diogonunes.jcolor.Attribute.*;
import static com.diogonunes.jcolor.Attribute.BRIGHT_BLUE_TEXT;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.LoadArguments.liquibaseLoadArgumentsBuilder;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.loadLiquibaseModel;
import static hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor.*;
import static hu.blackbelt.judo.rdbms.schema.incremental.RdbmsIncrementalGenerator.ExecutionPhase.dropBackup;
import static hu.blackbelt.judo.rdbms.schema.modelstore.VersionFactory.createVersion;
import static org.osgi.framework.Version.parseVersion;

@Mojo(name = "execute",
        defaultPhase = LifecyclePhase.GENERATE_RESOURCES,
        requiresDependencyResolution = ResolutionScope.COMPILE)
public final class ExecutionMojo extends AbstractSchemaMojo {

    @Parameter(property = "modelName")
    protected String modelName;

    @Parameter(property = "baseModelVersion")
    protected String baseModelVersion;

    @Parameter(property = "updateModelVersion")
    protected String updateModelVersion;

    @Parameter(property = "incrementalDirectory", defaultValue = "${basedir}/target/classes/schema")
    protected File incrementalDirectory;

    @Override
    public void execute() throws MojoExecutionException, MojoFailureException {
        DataSource dataSource = null;
        try {
            dataSource = createDatasource();
        } catch (SQLException e) {
            throw new MojoExecutionException("Could not get datasource", e);
        }

        Version baseVersionSemver;
        if (baseModelVersion != null) {
            getLog().info(colorize("Base version is defined, using that version", YELLOW_TEXT()));
            baseVersionSemver = createVersion(baseModelVersion);
        } else {
            getLog().info(colorize("Base version is not defined, using latest RDBMS version in DataBase", YELLOW_TEXT()));
            try {
                baseVersionSemver = IncrementalLiquibaseExecutor.getLatestRdbmsVersion(modelName, dataSource).orElseThrow(() -> new IllegalStateException("Could not determinate latest version from database"));
            } catch (SQLException e) {
                throw new MojoExecutionException("SQL Error", e);
            }
        }

        Version updateVersionSemver = createVersion(updateModelVersion);
        String versionPath = (baseVersionSemver + "_to_" + updateVersionSemver).replaceAll("\\.", "_");

        ResourceAccessor resourceAccessor = new ClassLoaderResourceAccessor(this.getClass().getClassLoader()) {
            @Override
            public InputStreamList openStreams(String relativeTo, String streamPath) throws IOException {
                return super.openStreams(versionPath, streamPath);
            }
        };

        if (incrementalDirectory != null) {
            resourceAccessor = new FileSystemResourceAccessor(new File(incrementalDirectory, versionPath));
        }

        String baseModelPath = modelName + "-rdbms_" + baseVersionSemver.toString() + "_" + dbType + ".model";
        String updatedModelPath = modelName + "-rdbms_" + updateVersionSemver.toString() + "_" + dbType + ".model";

        String aggregatedIncrementalLiquibaseModelPath =
                "00_" + modelName + "_incremental_" + dbType + ".changeset.xml";
        String dropBackupLiquibaseModelPath = dropBackup.executionScriptName() + "_" + dbType + ".changeset.xml";

        getLog().info("\n" +
                colorize("=========================================================================", new Attribute[]{RED_TEXT(), YELLOW_BACK(), BOLD()}) + "\n" +
                colorize("Version path: ", BRIGHT_BLUE_TEXT()) + colorize(versionPath, RED_TEXT()) + "\n" +
                colorize("Base RDBMS model path: ", BRIGHT_BLUE_TEXT()) + colorize(baseModelPath, RED_TEXT()) + "\n" +
                colorize("Updated RDBMS model path: ", BRIGHT_BLUE_TEXT()) + colorize(updatedModelPath, RED_TEXT()) + "\n" +
                colorize("Aggregated Incremental Liquibase Model Path: ", BRIGHT_BLUE_TEXT()) + colorize(aggregatedIncrementalLiquibaseModelPath, RED_TEXT()) + "\n" +
                colorize("Drop Backup Liquibase Model Path: ", BRIGHT_BLUE_TEXT()) + colorize(dropBackupLiquibaseModelPath, RED_TEXT()) + "\n" +
                colorize("=========================================================================", new Attribute[]{RED_TEXT(), YELLOW_BACK(), BOLD()}) + "\n");

        try {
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

            RdbmsModel rdbmsModel = loadRdbms(modelName, baseModelStream);
            RdbmsModel updatedModel = loadRdbms(modelName, updatedModelStream);

            LiquibaseModel liquibaseModel = loadLiquibaseModel(liquibaseLoadArgumentsBuilder()
                    .name("00_" + rdbmsModel.getName() + "_incremental")
                    .inputStream(aggregatedIncrementalLiquibaseModelStream));
            LiquibaseModel dropBackupTablesLiquibaseModel = loadLiquibaseModel(liquibaseLoadArgumentsBuilder()
                    .name(dropBackup.executionScriptName())
                    .inputStream(dropBackupLiquibaseModelStream));

            IncrementalLiquibaseExecutor.executeIncremental(rdbmsModel, updatedModel, resourceAccessor,
                    dataSource, dbType.toString(), baseVersionSemver, updateVersionSemver, liquibaseModel, dropBackupTablesLiquibaseModel);
        } catch (Exception e) {
            throw new MojoExecutionException("Error on execution", e);
        }
    }
}

