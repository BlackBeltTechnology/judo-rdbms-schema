package hu.blackbelt.judo.rdbms.schema.cli;

/*-
 * #%L
 * Judo :: RDBMS :: Schema :: Maven :: CLI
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
import com.lexicalscope.jewel.JewelRuntimeException;
import com.lexicalscope.jewel.cli.CliFactory;
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsCloneUtil;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor;
import hu.blackbelt.judo.rdbms.schema.incremental.RdbmsIncrementalGenerator;
import hu.blackbelt.judo.rdbms.schema.incremental.RdbmsIncrementalGenerator.RdbmsIncrementalExecutionContextParameter;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelVersion;
import hu.blackbelt.judo.tatami.core.TransformationMode;
import hu.blackbelt.judo.tatami.rdbms2liquibase.FileSystemReviewResolver;
import liquibase.resource.ClassLoaderResourceAccessor;
import liquibase.resource.FileSystemResourceAccessor;
import liquibase.resource.InputStreamList;
import liquibase.resource.ResourceAccessor;
import lombok.extern.slf4j.Slf4j;
import org.osgi.framework.Version;

import javax.sql.DataSource;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Optional;

import static com.diogonunes.jcolor.Ansi.colorize;
import static com.diogonunes.jcolor.Attribute.*;
import static com.diogonunes.jcolor.Attribute.BRIGHT_BLUE_TEXT;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.LoadArguments.liquibaseLoadArgumentsBuilder;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.loadLiquibaseModel;
import static hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor.*;
import static hu.blackbelt.judo.rdbms.schema.incremental.RdbmsIncrementalGenerator.ExecutionPhase.dropBackup;
import static hu.blackbelt.judo.rdbms.schema.cli.DatabaseParameters.createDatasourceForParameters;
import static hu.blackbelt.judo.rdbms.schema.modelstore.VersionFactory.createVersion;

@Slf4j
public final class SchemaCli {


    public static final String GENERATE = "generate";
    public static final String EXECUTE = "execute";
    public static final String APPLY = "apply";
    public static final String HELP = "help";
    public static final String LATEST_VERSION = "latest.version";
    public static final String PREVIOUS_VERSION = "previous.version";

    private SchemaCli() {
    }

    public static void executeSchemaUpdate(ExecuteParameters executeParameters, DataSource dataSource) throws Exception {
        Version baseVersion;
        String modelName = executeParameters.modelName();

        if (executeParameters.baseModelVersion() != null) {
            log.info(colorize("Base version is defined, using that version", YELLOW_TEXT()));
            baseVersion = createVersion(executeParameters.baseModelVersion());
        } else {
            log.info(colorize("Base version is not defined, using latest RDBMS version in DataBase", YELLOW_TEXT()));
            baseVersion = IncrementalLiquibaseExecutor.getLatestRdbmsVersion(modelName, dataSource).orElseThrow(() -> new IllegalStateException("Could not determinate latest version from database"));
        }

        Version updateVersion = null;
        if (executeParameters.updateModelVersion() == null || executeParameters.updateModelVersion().isBlank()) {
            File directory = null;
            if (executeParameters.incrementalDirectory() != null && !executeParameters.incrementalDirectory().isBlank()) {
                directory = new File(executeParameters.incrementalDirectory());
            }
            updateVersion = getVersionFromFile(directory, LATEST_VERSION);
        } else {
            updateVersion = createVersion(executeParameters.updateModelVersion());
        }

        String versionPath = getVersionDirectory(baseVersion.toString(), updateVersion.toString());

        File incremental = null;
        if (executeParameters.incrementalDirectory() != null && !executeParameters.incrementalDirectory().trim().equals("")) {
            incremental = new File(executeParameters.incrementalDirectory());
        }
        ResourceAccessor resourceAccessor = getRootAccessor(incremental, versionPath);

        String baseModelPath = modelName + "-rdbms_" + baseVersion.toString() + "_" + executeParameters.dbType() + ".model";
        String updatedModelPath = modelName + "-rdbms_" + updateVersion.toString() + "_" + executeParameters.dbType() + ".model";

        String aggregatedIncrementalLiquibaseModelPath =
                "00_" + modelName + "_incremental_" + executeParameters.dbType() + ".changeset.xml";
        String dropBackupLiquibaseModelPath = dropBackup.executionScriptName() + "_" + executeParameters.dbType() + ".changeset.xml";

        log.info("\n" +
                colorize("=========================================================================", new Attribute[]{RED_TEXT(), YELLOW_BACK(), BOLD()}) + "\n" +
                colorize("Version path: ", BRIGHT_BLUE_TEXT()) + colorize(versionPath, RED_TEXT()) + "\n" +
                colorize("Base RDBMS model path: ", BRIGHT_BLUE_TEXT()) + colorize(baseModelPath, RED_TEXT()) + "\n" +
                colorize("Updated RDBMS model path: ", BRIGHT_BLUE_TEXT()) + colorize(updatedModelPath, RED_TEXT()) + "\n" +
                colorize("Aggregated Incremental Liquibase Model Path: ", BRIGHT_BLUE_TEXT()) + colorize(aggregatedIncrementalLiquibaseModelPath, RED_TEXT()) + "\n" +
                colorize("Drop Backup Liquibase Model Path: ", BRIGHT_BLUE_TEXT()) + colorize(dropBackupLiquibaseModelPath, RED_TEXT()) + "\n" +
                colorize("=========================================================================", new Attribute[]{RED_TEXT(), YELLOW_BACK(), BOLD()}) + "\n");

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
                RdbmsCloneUtil.cloneRdbms(rdbmsModel, null, executeParameters.useXmiId()),
                RdbmsCloneUtil.cloneRdbms(updatedModel, null, executeParameters.useXmiId()),
                resourceAccessor,
                dataSource, executeParameters.dbType(), baseVersion, updateVersion, liquibaseModel, dropBackupTablesLiquibaseModel,
                executeParameters.useXmiId(), executeParameters.ignoreReview(),
                parseTransformationMode(executeParameters.transformationMode()));
    }


    public static void executeSchemaGeneration(GenerateParameters generateParameters, DataSource dataSource) throws Exception {
        String modelName = generateParameters.modelName();

        if (generateParameters.baseModelFile() != null && !generateParameters.baseModelFile().exists()) {
            throw new IllegalArgumentException("File does not exists: " + generateParameters.baseModelFile().getAbsolutePath());
        }
        if (!generateParameters.updateModelFile().exists()) {
            throw new IllegalArgumentException("File does not exists: " + generateParameters.updateModelFile().getAbsolutePath());
        }
        if (generateParameters.reviewScriptDirectory() != null && !generateParameters.reviewScriptDirectory().exists()) {
            throw new IllegalArgumentException("Review script directory does not exists: " + generateParameters.reviewScriptDirectory().getAbsolutePath());
        }

        generateParameters.outputDirectory().mkdirs();
        RdbmsModel baseRdbmsModel = null;

        if (generateParameters.baseModelFile() != null) {
            baseRdbmsModel = loadRdbms(new FileInputStream(generateParameters.baseModelFile()));
        }

        if (baseRdbmsModel == null && generateParameters.dbType() != null && !generateParameters.dbType().isBlank()) {
            try {
                // Load model from latest transition directory
                Version latestVersion = getVersionFromFile(generateParameters.outputDirectory(), LATEST_VERSION);
                Version previousVersion = getVersionFromFile(generateParameters.outputDirectory(), PREVIOUS_VERSION);
                String baseModelPath = modelName + "-rdbms_" + latestVersion.toString() + "_" + generateParameters.dbType() + ".model";
                baseRdbmsModel = loadRdbms(getRootAccessor(generateParameters.outputDirectory(),
                        getVersionDirectory(previousVersion.toString(), latestVersion.toString()))
                        .openStream("/", baseModelPath));

            } catch (Exception exception) {
                log.info(colorize("Could not load previous.version and latest.version file", RED_TEXT()));
            }
        }

        if (baseRdbmsModel == null && generateParameters.jdbcUrl() != null && !generateParameters.jdbcUrl().isBlank()) {
            ModelVersion modelVersion = getLatestRdbmsModelVersion(modelName, dataSource);
            baseRdbmsModel = getRdbmsModelFromModelVersion(modelVersion);
        }

        if (baseRdbmsModel == null) {
            throw new IllegalArgumentException("Could not determinate base rdbms model");
        }

        RdbmsModel updateRdbmsModel = loadRdbms(new FileInputStream(generateParameters.updateModelFile()));

        if (generateParameters.baseModelVersion() != null && !"".equals(generateParameters.baseModelVersion().trim())) {
            baseRdbmsModel = RdbmsModel.buildRdbmsModel()
                    .resourceSet(baseRdbmsModel.getResourceSet())
                    .build();
        }

        if (generateParameters.updateModelVersion() != null && !"".equals(generateParameters.updateModelVersion().trim())) {
            updateRdbmsModel = RdbmsModel.buildRdbmsModel()
                    .resourceSet(updateRdbmsModel.getResourceSet())
                    .build();
        }

        Version baseVersion = createVersion(baseRdbmsModel.getVersion());

        log.info("\n" +
                colorize("=========================================================================", new Attribute[]{RED_TEXT(), YELLOW_BACK(), BOLD()}) + "\n" +
                colorize("Base RDBMS model version: ", BRIGHT_BLUE_TEXT()) + colorize(baseVersion.toString(), RED_TEXT()) + "\n" +
                colorize("Updated RDBMS model path: ", BRIGHT_BLUE_TEXT()) + colorize(updateRdbmsModel.getVersion(), RED_TEXT()) + "\n" +
                colorize("Output Directory: ", BRIGHT_BLUE_TEXT()) + colorize(generateParameters.outputDirectory().getAbsolutePath(), RED_TEXT()) + "\n" +
                (generateParameters.reviewScriptDirectory() == null ? "" : (colorize("Review Script Directory: ", BRIGHT_BLUE_TEXT()) + colorize(generateParameters.reviewScriptDirectory().getAbsolutePath(), RED_TEXT()) + "\n")) +
                colorize("=========================================================================", new Attribute[]{RED_TEXT(), YELLOW_BACK(), BOLD()}) + "\n");


        FileSystemReviewResolver fileSystemReviewResolver = null;
        if (generateParameters.reviewScriptDirectory() != null) {
            fileSystemReviewResolver = new FileSystemReviewResolver(generateParameters.reviewScriptDirectory());
        }
        RdbmsIncrementalGenerator rdbmsIncrementalGenerator =
                RdbmsIncrementalGenerator.createRdbmsIncrementalExecutionContext(
                        RdbmsIncrementalExecutionContextParameter.builder()
                                                                .baseModel(RdbmsCloneUtil.cloneRdbms(baseRdbmsModel, null, generateParameters.useXmiId()))
                                                                .updatedModel(RdbmsCloneUtil.cloneRdbms(updateRdbmsModel, null, generateParameters.useXmiId()))
                                                                .schemaScripts(generateParameters.outputDirectory())
                                                                .dialect(generateParameters.dbType())
                                                                .useXmiId(generateParameters.useXmiId())
                                                                .transformationMode(parseTransformationMode(generateParameters.transformationMode()))
                                                                .reviewResolver(fileSystemReviewResolver)
                );

        if (rdbmsIncrementalGenerator.isIdentical(null)) {
            log.warn("Database is identical, no changes needed");
        }

        Files.write(Paths.get(new File(generateParameters.outputDirectory(), PREVIOUS_VERSION).toURI()), baseRdbmsModel.getVersion().getBytes(StandardCharsets.UTF_8));
        Files.write(Paths.get(new File(generateParameters.outputDirectory(), LATEST_VERSION).toURI()), updateRdbmsModel.getVersion().getBytes(StandardCharsets.UTF_8));

        File saveDirectory = rdbmsIncrementalGenerator.getSaveDirectory(generateParameters.outputDirectory());

        rdbmsIncrementalGenerator.save(saveDirectory);
    }

    private static void applySchemaUpdate(ApplyParameters applyParameters, DataSource dataSource) throws Exception {
        File updateModelFile;
        String updateModel = applyParameters.updateModel();
        if (updateModel != null && !updateModel.isBlank()) {
            updateModelFile = new File(updateModel);
        } else {
            throw new IllegalArgumentException("Update model is not defined");
        }

        if (!updateModelFile.exists()) {
            throw new IllegalArgumentException("File does not exists: " + updateModelFile.getAbsolutePath());
        }
        File reviewScriptDirectory = applyParameters.reviewScriptDirectory();
        if (reviewScriptDirectory != null && !reviewScriptDirectory.exists()) {
            throw new IllegalArgumentException("Review script directory does not exists: " + reviewScriptDirectory.getAbsolutePath());
        }
        String dbType = applyParameters.dbType();
        if (dbType == null) {
            throw new IllegalArgumentException("dbType is mandatory");
        }
        String modelName = applyParameters.modelName();
        if (modelName == null || modelName.isBlank()) {
            throw new IllegalArgumentException("modelName must be defined if model is loaded from the db.");
        }

        File outputDirectory = applyParameters.outputDirectory();
        outputDirectory.mkdirs();

        RdbmsModel baseRdbmsModel;

        ModelVersion modelVersionFromDatabase = getLatestRdbmsModelVersion(modelName, dataSource);
        baseRdbmsModel = getRdbmsModelFromModelVersion(modelVersionFromDatabase);

        RdbmsModel updateRdbmsModel = loadRdbms(new FileInputStream(updateModelFile));

        Version baseVersion = createVersion(baseRdbmsModel.getVersion());

        System.out.println("\n" +
                            colorize("=========================================================================", RED_TEXT(), YELLOW_BACK(), BOLD()) + "\n" +
                            colorize("Base RDBMS model version: ", BRIGHT_BLUE_TEXT()) + colorize(baseVersion.toString(), RED_TEXT()) + "\n" +
                            colorize("Updated RDBMS model version: ", BRIGHT_BLUE_TEXT()) + colorize(updateRdbmsModel.getVersion(), RED_TEXT()) + "\n" +
                            colorize("Output Directory: ", BRIGHT_BLUE_TEXT()) + colorize(outputDirectory.getAbsolutePath(), RED_TEXT()) + "\n" +
                            (reviewScriptDirectory == null ? "" : (colorize("Review Script Directory: ", BRIGHT_BLUE_TEXT()) + colorize(reviewScriptDirectory.getAbsolutePath(), RED_TEXT()) + "\n")) +
                            colorize("=========================================================================", RED_TEXT(), YELLOW_BACK(), BOLD()) + "\n");

        FileSystemReviewResolver fileSystemReviewResolver = null;
        if (reviewScriptDirectory != null) {
            fileSystemReviewResolver = new FileSystemReviewResolver(reviewScriptDirectory);
        }
        RdbmsIncrementalGenerator rdbmsIncrementalGenerator =
                RdbmsIncrementalGenerator.createRdbmsIncrementalExecutionContext(
                        RdbmsIncrementalExecutionContextParameter.builder()
                                                                .baseModel(RdbmsCloneUtil.cloneRdbms(baseRdbmsModel, null, applyParameters.useXmiId()))
                                                                .updatedModel(RdbmsCloneUtil.cloneRdbms(updateRdbmsModel, null, applyParameters.useXmiId()))
                                                                .schemaScripts(outputDirectory)
                                                                .dialect(dbType)
                                                                .useXmiId(applyParameters.useXmiId())
                                                                .transformationMode(parseTransformationMode(applyParameters.transformationMode()))
                                                                .ignoreReview(applyParameters.ignoreReview())
                                                                .reviewResolver(fileSystemReviewResolver)
                );

        if (rdbmsIncrementalGenerator.isIdentical(new StringBuilder())) {
            System.out.println("Database is identical, no changes needed");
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

        String baseModelPath = modelName + "-rdbms_" + baseVersion + "_" + dbType + ".model";
        String updatedModelPath = modelName + "-rdbms_" + updateVersion + "_" + dbType + ".model";

        String aggregatedIncrementalLiquibaseModelPath = "00_" + modelName + "_incremental_" + dbType + ".changeset.xml";
        String dropBackupLiquibaseModelPath = dropBackup.executionScriptName() + "_" + dbType + ".changeset.xml";

        InputStream baseModelStream = Optional.ofNullable(resourceAccessor.openStream(null, baseModelPath))
                                              .orElseThrow(() -> new IllegalStateException("Could not open: " + baseModelPath));

        InputStream updatedModelStream = Optional.ofNullable(resourceAccessor.openStream(null, updatedModelPath))
                                                 .orElseThrow(() -> new IllegalStateException("Could not open: " + updatedModelPath));

        InputStream aggregatedIncrementalLiquibaseModelStream =
                Optional.ofNullable(resourceAccessor.openStream(null, aggregatedIncrementalLiquibaseModelPath))
                        .orElseThrow(() -> new IllegalStateException("Could not open: " + aggregatedIncrementalLiquibaseModelPath));
        InputStream dropBackupLiquibaseModelStream =
                Optional.ofNullable(resourceAccessor.openStream(null, dropBackupLiquibaseModelPath))
                        .orElseThrow(() -> new IllegalStateException("Could not open: " + dropBackupLiquibaseModelPath));

        RdbmsModel rdbmsModel = RdbmsCloneUtil.cloneRdbms(loadRdbms(baseModelStream), null, applyParameters.useXmiId());
        RdbmsModel updatedModel = RdbmsCloneUtil.cloneRdbms(loadRdbms(updatedModelStream), null, applyParameters.useXmiId());

        LiquibaseModel liquibaseModel = loadLiquibaseModel(liquibaseLoadArgumentsBuilder().name("00_" + rdbmsModel.getName() + "_incremental").inputStream(aggregatedIncrementalLiquibaseModelStream));
        LiquibaseModel dropBackupTablesLiquibaseModel = loadLiquibaseModel(liquibaseLoadArgumentsBuilder().name(dropBackup.executionScriptName()).inputStream(dropBackupLiquibaseModelStream));

        IncrementalLiquibaseExecutor.executeIncremental(
                rdbmsModel, updatedModel, resourceAccessor,
                dataSource, dbType, baseVersion, updateVersion, liquibaseModel, dropBackupTablesLiquibaseModel,
                applyParameters.useXmiId(), applyParameters.ignoreReview(),
                parseTransformationMode(applyParameters.transformationMode())
        );
    }

    public static void main(String [] args) throws SQLException {
        GenerateParameters generateParameters = null;
        ExecuteParameters executeParameters = null;
        ApplyParameters applyParameters = null;
        // DatabaseParameters databaseParameters = null;

        String command = HELP;
        String[] commandArgs = new String[] { "--help"};
        if (args.length > 2) {
            command = args[0];
            commandArgs = Arrays.copyOfRange(args, 1, args.length);
        }

        if (command.equalsIgnoreCase(HELP)) {
            System.out.println("Using <command> [command options] [database options]");
            System.out.println("  Where command can be one of " + colorize(GENERATE, YELLOW_TEXT()) + " or " + colorize(EXECUTE, YELLOW_TEXT()));
            System.out.println("\n-----------------------\n" + colorize(GENERATE, YELLOW_TEXT()) + " command: \n-----------------------\n" + CliFactory.createCli(GenerateParameters.class).getHelpMessage());
            System.out.println("\n-----------------------\n" +colorize(EXECUTE, YELLOW_TEXT()) + " command: \n-----------------------\n" + CliFactory.createCli(ExecuteParameters.class).getHelpMessage());
        }

        if (command.equalsIgnoreCase(GENERATE)) {
            try {
                generateParameters = CliFactory.parseArguments(GenerateParameters.class, commandArgs);
                DataSource dataSource = null;
                if (generateParameters.baseModelFile() == null) {
                    dataSource = createDatasourceForParameters(generateParameters);
                }
                try {
                    executeSchemaGeneration(generateParameters, dataSource);
                } catch (Exception e) {
                    log.error(e.getMessage(), e);
                    System.exit(3);
                }
            } catch (JewelRuntimeException e) {
                System.out.println(e.getMessage());
                System.exit(3);
            }
        }

        if (command.equalsIgnoreCase(EXECUTE)) {
            try {
                executeParameters = CliFactory.parseArguments(ExecuteParameters.class, commandArgs);
                DataSource dataSource = createDatasourceForParameters(executeParameters);
                try {
                    executeSchemaUpdate(executeParameters, dataSource);
                } catch (Exception e) {
                    log.error(e.getMessage(), e);
                    System.exit(3);
                }
            } catch (JewelRuntimeException e) {
                System.out.println(e.getMessage());
                System.exit(3);
            }
        }

        if (command.equalsIgnoreCase(APPLY)) {
            try {
                applyParameters = CliFactory.parseArguments(ApplyParameters.class, commandArgs);
                DataSource dataSource = createDatasourceForParameters(applyParameters);
                try {
                    applySchemaUpdate(applyParameters, dataSource);
                } catch (Exception e) {
                    System.out.println(e.getMessage() + "\n" + e);
                    System.exit(3);
                }
            } catch (JewelRuntimeException e) {
                System.out.println(e.getMessage() + "\n" + e);
                System.exit(3);
            }
        }
    }

    private static ResourceAccessor getRootAccessor(File root, String relativePath) {
        ResourceAccessor resourceAccessor = new ClassLoaderResourceAccessor(SchemaCli.class.getClassLoader()) {
            @Override
            public InputStreamList openStreams(String relativeTo, String streamPath) throws IOException {
                return super.openStreams(relativePath == null ? "/" : relativePath, streamPath);
            }
        };
        if (root != null) {
            resourceAccessor = new FileSystemResourceAccessor(relativePath == null ? root : new File(root, relativePath));
        }
        return resourceAccessor;
    }

    /** Parses the {@code transformationMode} option; the default is ZETA. See change: rdbms-incremental-without-epsilon. */
    static TransformationMode parseTransformationMode(String value) {
        if (value == null || value.trim().isEmpty()) {
            return TransformationMode.ZETA;
        }
        try {
            return TransformationMode.valueOf(value.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown transformationMode '" + value + "', expected one of: "
                    + Arrays.toString(TransformationMode.values()));
        }
    }

    private static Version getVersionFromFile(File directory, String versionFile) throws IOException {
        ResourceAccessor resourceAccessor = getRootAccessor(directory, null);
        String latestVersion = new String(resourceAccessor.openStream("/", versionFile).readAllBytes(),
                StandardCharsets.UTF_8);
        return createVersion(latestVersion);
    }

    private static String getVersionDirectory(String previousVersion, String latestVersion) {
        String versionPath = (previousVersion + "_to_" + latestVersion)
                .replaceAll("-", "_")
                .replaceAll("\\.", "_");
        return versionPath;
    }
}

