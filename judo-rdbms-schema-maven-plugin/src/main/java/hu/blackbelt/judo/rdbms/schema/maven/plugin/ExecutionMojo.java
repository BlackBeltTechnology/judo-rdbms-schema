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
import hu.blackbelt.judo.tatami.core.TransformationMode;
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
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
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

@Mojo(name = "execute",
        defaultPhase = LifecyclePhase.GENERATE_RESOURCES,
        requiresDependencyResolution = ResolutionScope.COMPILE)
public final class ExecutionMojo extends AbstractSchemaMojo {
    public static final String LATEST_VERSION = "latest.version";
    public static final String PREVIOUS_VERSION = "previous.version";

    @Parameter(property = "modelName")
    protected String modelName;

    @Parameter(property = "baseModelVersion")
    protected String baseModelVersion;

    @Parameter(property = "updateModelVersion")
    protected String updateModelVersion;

    @Parameter(property = "incrementalDirectory", defaultValue = "${basedir}/target/classes/schema")
    protected File incrementalDirectory;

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
        DataSource dataSource = null;
        try {
            dataSource = createDatasource();
        } catch (SQLException e) {
            throw new MojoExecutionException("Could not get datasource", e);
        }

        Version baseVersionSemver = null;
        if (baseModelVersion != null) {
            getLog().info(colorize("Base version is defined, using that version", YELLOW_TEXT()));
            baseVersionSemver = createVersion(baseModelVersion);
        }

        if (baseVersionSemver == null && dbType == null) {
            getLog().info(colorize("Base version and dbType is not defined, trying to get from previous version", YELLOW_TEXT()));
            String previousVersion = null;
            try {
                previousVersion = new String(new FileInputStream(new File(incrementalDirectory, PREVIOUS_VERSION)).readAllBytes(),
                        StandardCharsets.UTF_8);
                baseVersionSemver = createVersion(previousVersion);
            } catch (IOException e) {
                getLog().warn("Could not load previous version");
            }
        }

        if (baseVersionSemver == null && dbType != null) {
            getLog().info(colorize("Base version is not defined, using latest RDBMS version in DataBase", YELLOW_TEXT()));
            try {
                baseVersionSemver = IncrementalLiquibaseExecutor.getLatestRdbmsVersion(modelName, dataSource)
                        .orElseThrow(() -> new IllegalStateException("Could not determinate latest version from database"));
            } catch (SQLException e) {
                throw new MojoExecutionException("SQL Error", e);
            }
        }

        Version updateVersionSemver = null;
        if (updateVersionSemver == null || updateModelVersion.isBlank()) {
            String latestVersion = null;
            try {
                latestVersion = new String(new FileInputStream(new File(incrementalDirectory, LATEST_VERSION)).readAllBytes(),
                        StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new MojoExecutionException("Could not read 'latest.version' file and baseVersion and dbType is not defined." , e);
            }
            updateVersionSemver = createVersion(latestVersion);
        } else {
            updateVersionSemver = createVersion(updateModelVersion);
        }

        String versionPath = getVersionDirectory(baseVersionSemver.toString(), updateVersionSemver.toString());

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

            RdbmsModel rdbmsModel = loadRdbms(baseModelStream);
            RdbmsModel updatedModel = loadRdbms(updatedModelStream);

            LiquibaseModel liquibaseModel = loadLiquibaseModel(liquibaseLoadArgumentsBuilder()
                    .name("00_" + rdbmsModel.getName() + "_incremental")
                    .inputStream(aggregatedIncrementalLiquibaseModelStream));
            LiquibaseModel dropBackupTablesLiquibaseModel = loadLiquibaseModel(liquibaseLoadArgumentsBuilder()
                    .name(dropBackup.executionScriptName())
                    .inputStream(dropBackupLiquibaseModelStream));

            IncrementalLiquibaseExecutor.executeIncremental(
                    RdbmsCloneUtil.cloneRdbms(rdbmsModel, null, useXmiId),
                    RdbmsCloneUtil.cloneRdbms(updatedModel, null, useXmiId),
                    resourceAccessor,
                    dataSource, dbType.toString(), baseVersionSemver, updateVersionSemver, liquibaseModel,
                    dropBackupTablesLiquibaseModel, useXmiId, ignoreReview == null ? true : ignoreReview, transformationMode);
        } catch (Exception e) {
            throw new MojoExecutionException("Error on execution", e);
        }
    }
}

