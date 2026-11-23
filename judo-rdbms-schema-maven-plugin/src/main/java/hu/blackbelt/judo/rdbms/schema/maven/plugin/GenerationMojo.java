package hu.blackbelt.judo.rdbms.schema.maven.plugin;

/*-
 * #%L
 * Judo :: RDBMS :: Schema :: Maven :: Plugin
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

import com.diogonunes.jcolor.Attribute;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsCloneUtil;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.rdbms.schema.incremental.RdbmsIncrementalGenerator;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelVersion;
import hu.blackbelt.judo.tatami.core.TransformationMode;
import hu.blackbelt.judo.tatami.rdbms2liquibase.FileSystemReviewResolver;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.*;
import org.osgi.framework.Version;

import javax.sql.DataSource;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.SQLException;

import static com.diogonunes.jcolor.Ansi.colorize;
import static com.diogonunes.jcolor.Attribute.*;
import static com.diogonunes.jcolor.Attribute.BRIGHT_BLUE_TEXT;
import static hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor.*;
import static hu.blackbelt.judo.rdbms.schema.modelstore.VersionFactory.createVersion;

@Mojo(name = "generate",
        defaultPhase = LifecyclePhase.GENERATE_RESOURCES,
        requiresDependencyResolution = ResolutionScope.COMPILE)
public final class GenerationMojo extends AbstractSchemaMojo {
    public static final String LATEST_VERSION = "latest.version";
    public static final String PREVIOUS_VERSION = "previous.version";

    @Parameter(property = "modelName")
    protected String modelName;

    @Parameter(property = "baseModel")
    protected String baseModel;

    @Parameter(property = "updateModel")
    protected String updateModel;

    @Parameter(property = "reviewScriptDirectory")
    protected File reviewScriptDirectory;

    @Parameter(property = "outputDirectory", defaultValue = "${project.basedir}/target/classes/schema")
    protected File outputDirectory;

    @Parameter(property = "useXmiId", defaultValue = "true")
    protected Boolean useXmiId;

    /**
     * Liquibase generation engine: {@code ZETA} (Java, default) or {@code ETL} (needs the optional
     * {@code judo-tatami-rdbms2liquibase-etl} add-on as plugin dependency).
     * See change: rdbms-incremental-without-epsilon.
     */
    @Parameter(property = "transformationMode", defaultValue = "ZETA")
    protected TransformationMode transformationMode;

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

        if (baseModelFile == null && (dbType == null || jdbcUrl == null || jdbcUrl.equals("") && outputDirectory.exists())
                && modelName != null && !modelName.isBlank()) {
            try {
                // Load model from latest transition directory
                String latestVersion = new String(new FileInputStream(new File(outputDirectory, LATEST_VERSION)).readAllBytes(),
                        StandardCharsets.UTF_8);
                String previousVersion = new String(new FileInputStream(new File(outputDirectory, PREVIOUS_VERSION)).readAllBytes(),
                        StandardCharsets.UTF_8);

                String baseModelPath = modelName + "-rdbms_" + latestVersion.toString() + "_" + dbType + ".model";
                baseModelFile = new File(new File(outputDirectory, getVersionDirectory(previousVersion, latestVersion)), baseModelPath);
            } catch (IOException e) {
                getLog().warn("Could not read 'latest.version' or 'previous.version' file.");
            }

        }
        if (baseModelFile == null && (dbType == null || jdbcUrl == null || jdbcUrl.equals(""))) {
            throw new IllegalArgumentException("When base mode file or database parameters or latest version file have to be defined.");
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
        if (dbType != null && (modelName == null || modelName.isBlank())) {
            throw new IllegalArgumentException("When base model is loaded from database, 'modelName' have to be defined.");
        }

        outputDirectory.mkdirs();

        RdbmsModel baseRdbmsModel;

        try {
            if (baseModelFile != null) {
                baseRdbmsModel = loadRdbms(new FileInputStream(baseModelFile));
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

            RdbmsModel updateRdbmsModel = loadRdbms(new FileInputStream(updateModelFile));

            Version baseVersion = createVersion(baseRdbmsModel.getVersion());

            getLog().info("\n" +
                    colorize("=========================================================================", new Attribute[]{RED_TEXT(), YELLOW_BACK(), BOLD()}) + "\n" +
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
                            .baseModel(RdbmsCloneUtil.cloneRdbms(baseRdbmsModel, null, useXmiId))
                            .updatedModel(RdbmsCloneUtil.cloneRdbms(updateRdbmsModel, null, useXmiId))
                            .schemaScripts(outputDirectory)
                            .dialect(dbType.toString())
                            .useXmiId(useXmiId)
                            .transformationMode(transformationMode)
                            .reviewResolver(fileSystemReviewResolver)
                    );

            if (rdbmsIncrementalGenerator.isIdentical(null)) {
                getLog().warn("Database is identical, no changes needed");
            }

            Files.write(Paths.get(new File(outputDirectory, PREVIOUS_VERSION).toURI()), baseRdbmsModel.getVersion().getBytes(StandardCharsets.UTF_8));
            Files.write(Paths.get(new File(outputDirectory, LATEST_VERSION).toURI()), updateRdbmsModel.getVersion().getBytes(StandardCharsets.UTF_8));

            File saveDirectory = rdbmsIncrementalGenerator.getSaveDirectory(outputDirectory);

            rdbmsIncrementalGenerator.save(saveDirectory);
        } catch (Exception e) {
            throw new MojoExecutionException("Could not generate model", e);
        }

    }
}

