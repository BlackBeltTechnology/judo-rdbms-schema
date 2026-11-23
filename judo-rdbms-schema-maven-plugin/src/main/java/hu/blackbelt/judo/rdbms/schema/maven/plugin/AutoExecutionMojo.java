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
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsCloneUtil;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor;
import hu.blackbelt.judo.rdbms.schema.incremental.RdbmsIncrementalGenerator;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelVersion;
import hu.blackbelt.judo.tatami.core.TransformationMode;
import hu.blackbelt.judo.tatami.rdbms2liquibase.FileSystemReviewResolver;
import liquibase.resource.FileSystemResourceAccessor;
import liquibase.resource.ResourceAccessor;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.plugins.annotations.ResolutionScope;
import org.osgi.framework.Version;

import javax.sql.DataSource;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.util.Optional;

import static com.diogonunes.jcolor.Ansi.colorize;
import static com.diogonunes.jcolor.Attribute.*;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.LoadArguments.liquibaseLoadArgumentsBuilder;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.loadLiquibaseModel;
import static hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor.*;
import static hu.blackbelt.judo.rdbms.schema.incremental.RdbmsIncrementalGenerator.ExecutionPhase.dropBackup;
import static hu.blackbelt.judo.rdbms.schema.modelstore.VersionFactory.createVersion;

@Mojo(name = "apply",
        defaultPhase = LifecyclePhase.GENERATE_RESOURCES,
        requiresDependencyResolution = ResolutionScope.COMPILE)
public final class AutoExecutionMojo extends AbstractSchemaMojo {
    public static final String LATEST_VERSION = "latest.version";
    public static final String PREVIOUS_VERSION = "previous.version";

    @Parameter(property = "modelName")
    protected String modelName;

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

    @Parameter(property = "ignoreReview", defaultValue = "true")
    protected Boolean ignoreReview;

    @Override
    public void execute() throws MojoExecutionException, MojoFailureException {

        File updateModelFile = null;
        if (updateModel != null && !updateModel.equals("")) {
            updateModelFile = getArtifact(updateModel);
        } else {
            throw new IllegalArgumentException("Update model is not defined");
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
            throw new IllegalArgumentException("When base model is loaded from database, dbModelName have to be defined.");
        }

        outputDirectory.mkdirs();

        RdbmsModel baseRdbmsModel;

        try {
            DataSource dataSource = null;
            try {
                dataSource = createDatasource();
            } catch (SQLException e) {
                throw new MojoExecutionException("Could not get datasource", e);
            }

            ModelVersion modelVersionFromDatabase = getLatestRdbmsModelVersion(modelName, dataSource);
            baseRdbmsModel = getRdbmsModelFromModelVersion(modelVersionFromDatabase);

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
                            .ignoreReview(ignoreReview == null ? true : ignoreReview)
                            .reviewResolver(fileSystemReviewResolver)
                    );

            if (rdbmsIncrementalGenerator.isIdentical(new StringBuilder())) {
                getLog().info("Database is identical, no changes needed");
                return;
            }

            File saveDirectory = rdbmsIncrementalGenerator.getSaveDirectory(outputDirectory);

            Files.write(Paths.get(new File(outputDirectory, PREVIOUS_VERSION).toURI()), baseRdbmsModel.getVersion().getBytes(StandardCharsets.UTF_8));
            Files.write(Paths.get(new File(outputDirectory, LATEST_VERSION).toURI()), updateRdbmsModel.getVersion().getBytes(StandardCharsets.UTF_8));

            rdbmsIncrementalGenerator.save(saveDirectory);

            if (!rdbmsIncrementalGenerator.isApplyable()) {
                throw new IllegalStateException("There are changes which cannot be applied automatically, migration scripts must be executed manually");
            }

            // Execute
            Version updateVersion = createVersion(updateRdbmsModel.getVersion());
            String versionPath = (baseVersion + "_to_" + updateVersion).replaceAll("\\.", "_");
            ResourceAccessor resourceAccessor = new FileSystemResourceAccessor(new File(outputDirectory, versionPath));

            String baseModelPath = modelName + "-rdbms_" + baseVersion.toString() + "_" + dbType + ".model";
            String updatedModelPath = modelName + "-rdbms_" + updateVersion.toString() + "_" + dbType + ".model";

            String aggregatedIncrementalLiquibaseModelPath =
                    "00_" + modelName + "_incremental_" + dbType + ".changeset.xml";
            String dropBackupLiquibaseModelPath = dropBackup.executionScriptName() + "_" + dbType + ".changeset.xml";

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

            RdbmsModel rdbmsModel = loadRdbms(baseModelStream);
            RdbmsModel updatedModel = loadRdbms(updatedModelStream);

            LiquibaseModel liquibaseModel = loadLiquibaseModel(liquibaseLoadArgumentsBuilder()
                    .name("00_" + rdbmsModel.getName() + "_incremental")
                    .inputStream(aggregatedIncrementalLiquibaseModelStream));
            LiquibaseModel dropBackupTablesLiquibaseModel = loadLiquibaseModel(liquibaseLoadArgumentsBuilder()
                    .name(dropBackup.executionScriptName())
                    .inputStream(dropBackupLiquibaseModelStream));

            IncrementalLiquibaseExecutor.executeIncremental(rdbmsModel, updatedModel, resourceAccessor,
                    dataSource, dbType.toString(), baseVersion, updateVersion, liquibaseModel, dropBackupTablesLiquibaseModel,
                    useXmiId, ignoreReview == null ? true : ignoreReview, transformationMode);


        } catch (Exception e) {
            throw new MojoExecutionException("Could not generate model", e);
        }

    }
}

