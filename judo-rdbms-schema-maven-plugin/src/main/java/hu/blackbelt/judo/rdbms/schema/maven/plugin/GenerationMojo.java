package hu.blackbelt.judo.rdbms.schema.maven.plugin;

import com.diogonunes.jcolor.Attribute;
import com.vdurmont.semver4j.Semver;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.rdbms.schema.incremental.RdbmsIncrementalGenerator;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelVersion;
import hu.blackbelt.judo.tatami.rdbms2liquibase.FileSystemReviewResolver;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.*;
import org.osgi.framework.Version;

import javax.sql.DataSource;
import java.io.File;
import java.io.FileInputStream;
import java.sql.SQLException;

import static com.diogonunes.jcolor.Ansi.colorize;
import static com.diogonunes.jcolor.Attribute.*;
import static com.diogonunes.jcolor.Attribute.BRIGHT_BLUE_TEXT;
import static hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor.*;
import static hu.blackbelt.judo.rdbms.schema.modelstore.VersionFactory.createVersion;
import static org.osgi.framework.Version.parseVersion;

@Mojo(name = "generate",
        defaultPhase = LifecyclePhase.GENERATE_RESOURCES,
        requiresDependencyResolution = ResolutionScope.COMPILE)
public final class GenerationMojo extends AbstractSchemaMojo {

    @Parameter(property = "modelName")
    protected String modelName;

    @Parameter(property = "baseModel")
    protected String baseModel;

    @Parameter(property = "baseModelVersion")
    protected String baseModelVersion;

    @Parameter(property = "updateModel")
    protected String updateModel;

    @Parameter(property = "updateModelVersion")
    protected String updateModelVersion;

    @Parameter(property = "reviewScriptDirectory")
    protected File reviewScriptDirectory;

    @Parameter(property = "outputDirectory", defaultValue = "${project.basedir}/target/classes/schema")
    protected File outputDirectory;

    @Override
    public void execute() throws MojoExecutionException, MojoFailureException {

        File baseModelFile = null;
        if (baseModel != null && !baseModel.equals("")) {
            baseModelFile = getArtifact(baseModel);
        }

        File updateModelFile = null;
        if (updateModel != null && !updateModel.equals("")) {
            updateModelFile = getArtifact(updateModel);
        } else {
            throw new IllegalArgumentException("Update model is not defined");
        }

        if (baseModelFile == null && (dbType == null || jdbcUrl == null || jdbcUrl.equals(""))) {
            throw new IllegalArgumentException("When base mode file or database parameters have to be defined.");
        }
        if (baseModelFile != null && !baseModelFile.exists()) {
            throw new IllegalArgumentException("File does not exists: " + baseModelFile.getAbsolutePath());
        }
        if (!updateModelFile.exists()) {
            throw new IllegalArgumentException("File does not exists: " + updateModelFile.getAbsolutePath());
        }
        if (reviewScriptDirectory != null && !reviewScriptDirectory.exists()) {
            throw new IllegalArgumentException("Review script directory does not exists: " + reviewScriptDirectory.getAbsolutePath());
        }
        if (dbType == null) {
            throw new IllegalArgumentException("Dbtype is mandatory");
        }
        outputDirectory.mkdirs();

        RdbmsModel baseRdbmsModel;

        try {
            if (baseModelFile != null) {
                baseRdbmsModel = loadRdbms(modelName, new FileInputStream(baseModelFile));
            } else {
                DataSource dataSource = null;
                try {
                    dataSource = createDatasource();
                } catch (SQLException e) {
                    throw new MojoExecutionException("Could not get datasource", e);
                }

                ModelVersion modelVersionFromDatabase = getLatestRdbmsModelVersion(modelName, dataSource);
                baseRdbmsModel = getRdbmsModelFromModelVersion(modelVersionFromDatabase);
            }

            RdbmsModel updateRdbmsModel = loadRdbms(modelName, new FileInputStream(updateModelFile));

            if (baseModelVersion != null && !"".equals(baseModelVersion.trim())) {
                baseRdbmsModel = RdbmsModel.buildRdbmsModel()
                        .name(baseRdbmsModel.getName())
                        .resourceSet(baseRdbmsModel.getResourceSet())
                        .version(baseModelVersion)
                        .build();
            }

            if (updateModelVersion != null && !"".equals(updateModelVersion.trim())) {
                updateRdbmsModel = RdbmsModel.buildRdbmsModel()
                        .name(updateRdbmsModel.getName())
                        .resourceSet(updateRdbmsModel.getResourceSet())
                        .version(updateModelVersion)
                        .build();
            }

            Version baseVersion = createVersion(baseRdbmsModel.getVersion());
            // Semver updateVersion = new Semver(updateRdbmsModel.getVersion());

            getLog().info("\n" +
                    colorize("=========================================================================", new Attribute[]{RED_TEXT(), YELLOW_BACK(), BOLD()}) + "\n" +
                    colorize("Output directory: ", BRIGHT_BLUE_TEXT()) + colorize(outputDirectory.getAbsolutePath(), RED_TEXT()) + "\n" +
                    colorize("Base RDBMS model version: ", BRIGHT_BLUE_TEXT()) + colorize(baseVersion.toString(), RED_TEXT()) + "\n" +
                    colorize("Updated RDBMS model version: ", BRIGHT_BLUE_TEXT()) + colorize(updateRdbmsModel.getVersion(), RED_TEXT()) + "\n" +
                    colorize("Output Directory: ", BRIGHT_BLUE_TEXT()) + colorize(outputDirectory.getAbsolutePath(), RED_TEXT()) + "\n" +
                    (reviewScriptDirectory == null ? "" : (colorize("Review Script Directory: ", BRIGHT_BLUE_TEXT()) + colorize(reviewScriptDirectory.getAbsolutePath(), RED_TEXT()) + "\n")) +
                    colorize("=========================================================================", new Attribute[]{RED_TEXT(), YELLOW_BACK(), BOLD()}) + "\n");


            FileSystemReviewResolver fileSystemReviewResolver = null;
            if (reviewScriptDirectory != null) {
                fileSystemReviewResolver = new FileSystemReviewResolver(reviewScriptDirectory);
            }
            RdbmsIncrementalGenerator rdbmsIncrementalGenerator =
                    RdbmsIncrementalGenerator.createRdbmsIncrementalExecutionContext(RdbmsIncrementalGenerator.RdbmsIncrementalExecutionContextParameter.builder()
                            .baseModel(baseRdbmsModel)
                            .updatedModel(updateRdbmsModel)
                            .schemaScripts(outputDirectory)
                            .dialect(dbType.toString())
                            .reviewResolver(fileSystemReviewResolver)
                    );

            File saveDirectory = rdbmsIncrementalGenerator.getSaveDirectory(outputDirectory);

            rdbmsIncrementalGenerator.save(saveDirectory);
        } catch (Exception e) {
            throw new MojoExecutionException("Could not generate model", e);
        }

    }
}

