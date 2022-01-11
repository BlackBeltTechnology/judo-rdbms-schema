package hu.blackbelt.judo.rdbms.schema.cli;

import com.diogonunes.jcolor.Attribute;
import com.lexicalscope.jewel.JewelRuntimeException;
import com.lexicalscope.jewel.cli.CliFactory;
import com.vdurmont.semver4j.Semver;
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor;
import hu.blackbelt.judo.rdbms.schema.incremental.RdbmsIncrementalGenerator;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelVersion;
import hu.blackbelt.judo.rdbms.schema.modelstore.VersionFactory;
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
import static hu.blackbelt.judo.rdbms.schema.cli.DatabaseParameters.createDatasourceFroParameters;
import static hu.blackbelt.judo.rdbms.schema.modelstore.VersionFactory.createVersion;
import static org.osgi.framework.Version.parseVersion;

@Slf4j
public final class SchemaCli {


    public static final String GENERATE = "generate";
    public static final String EXECUTE = "execute";
    public static final String HELP = "help";

    private SchemaCli() {
    }

    public static void executeSchmeUpdate(ExecuteParameters executeParameters, DataSource dataSource) throws Exception {
        Version baseVersion;
        if (executeParameters.baseModelVersion() != null) {
            log.info(colorize("Base version is defined, using that version", YELLOW_TEXT()));
            baseVersion = createVersion(executeParameters.baseModelVersion());
            baseVersion = createVersion(executeParameters.baseModelVersion());
        } else {
            log.info(colorize("Base version is not defined, using latest RDBMS version in DataBase", YELLOW_TEXT()));
            baseVersion = IncrementalLiquibaseExecutor.getLatestRdbmsVersion(executeParameters.modelName(), dataSource).orElseThrow(() -> new IllegalStateException("Could not determinate latest version from database"));
        }

        Version updateVersion = createVersion(executeParameters.updateModelVersion());
        String versionPath = (baseVersion + "_to_" + updateVersion)
                .replaceAll("-", "_")
                .replaceAll("\\.", "_");

        ResourceAccessor resourceAccessor = new ClassLoaderResourceAccessor(SchemaCli.class.getClassLoader()) {
            @Override
            public InputStreamList openStreams(String relativeTo, String streamPath) throws IOException {
                return super.openStreams(versionPath, streamPath);
            }
        };

        if (executeParameters.incrementalDirectory() != null && !executeParameters.incrementalDirectory().trim().equals("")) {
            resourceAccessor = new FileSystemResourceAccessor(new File(executeParameters.incrementalDirectory(), versionPath));
        }

        String baseModelPath = executeParameters.modelName() + "-rdbms_" + baseVersion.toString() + "_" + executeParameters.dbType() + ".model";
        String updatedModelPath = executeParameters.modelName() + "-rdbms_" + updateVersion.toString() + "_" + executeParameters.dbType() + ".model";

        String aggregatedIncrementalLiquibaseModelPath =
                "00_" + executeParameters.modelName() + "_incremental_" + executeParameters.dbType() + ".changeset.xml";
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

        RdbmsModel rdbmsModel = loadRdbms(executeParameters.modelName(), baseModelStream);
        RdbmsModel updatedModel = loadRdbms(executeParameters.modelName(), updatedModelStream);

        LiquibaseModel liquibaseModel = loadLiquibaseModel(liquibaseLoadArgumentsBuilder()
                .name("00_" + rdbmsModel.getName() + "_incremental")
                .inputStream(aggregatedIncrementalLiquibaseModelStream));
        LiquibaseModel dropBackupTablesLiquibaseModel = loadLiquibaseModel(liquibaseLoadArgumentsBuilder()
                .name(dropBackup.executionScriptName())
                .inputStream(dropBackupLiquibaseModelStream));

        IncrementalLiquibaseExecutor.executeIncremental(rdbmsModel, updatedModel, resourceAccessor,
                dataSource, executeParameters.dbType(), baseVersion, updateVersion, liquibaseModel, dropBackupTablesLiquibaseModel);
    }


    public static void executeSchemaGeneration(GenerateParameters generateParameters, DataSource dataSource) throws Exception {
        if (generateParameters.dbType() == null) {
            throw new IllegalArgumentException("When base mode file not defined, database parameters have to be defined.");
        }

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

        RdbmsModel baseRdbmsModel;

        if (generateParameters.baseModelFile() != null) {
            baseRdbmsModel = loadRdbms(generateParameters.modelName(), new FileInputStream(generateParameters.baseModelFile()));
        } else {
            ModelVersion modelVersion = getLatestRdbmsModelVersion(generateParameters.modelName(), dataSource);
            baseRdbmsModel = getRdbmsModelFromModelVersion(modelVersion);
        }

        RdbmsModel updateRdbmsModel = loadRdbms(generateParameters.modelName(), new FileInputStream(generateParameters.updateModelFile()));

        if (generateParameters.baseModelVersion() != null && !"".equals(generateParameters.baseModelVersion().trim())) {
            baseRdbmsModel = RdbmsModel.buildRdbmsModel()
                    .name(baseRdbmsModel.getName())
                    .resourceSet(baseRdbmsModel.getResourceSet())
                    .version(generateParameters.baseModelVersion())
                    .build();
        }

        if (generateParameters.updateModelVersion() != null && !"".equals(generateParameters.updateModelVersion().trim())) {
            updateRdbmsModel = RdbmsModel.buildRdbmsModel()
                    .name(updateRdbmsModel.getName())
                    .resourceSet(updateRdbmsModel.getResourceSet())
                    .version(generateParameters.updateModelVersion())
                    .build();
        }

        Version baseVersion = createVersion(baseRdbmsModel.getVersion());

        log.info("\n" +
                colorize("=========================================================================", new Attribute[]{RED_TEXT(), YELLOW_BACK(), BOLD()}) + "\n" +
                colorize("Output directory: ", BRIGHT_BLUE_TEXT()) + colorize(generateParameters.outputDirectory().getAbsolutePath(), RED_TEXT()) + "\n" +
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
                RdbmsIncrementalGenerator.createRdbmsIncrementalExecutionContext(RdbmsIncrementalGenerator.RdbmsIncrementalExecutionContextParameter.builder()
                        .baseModel(baseRdbmsModel)
                        .updatedModel(updateRdbmsModel)
                        .schemaScripts(generateParameters.outputDirectory())
                        .dialect(generateParameters.dbType())
                        .reviewResolver(fileSystemReviewResolver)
                );

        File saveDirectory = rdbmsIncrementalGenerator.getSaveDirectory(generateParameters.outputDirectory());

        rdbmsIncrementalGenerator.save(saveDirectory);
    }


    public static void main(String [] args) throws SQLException {
        GenerateParameters generateParameters = null;
        ExecuteParameters executeParameters = null;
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
                    dataSource = createDatasourceFroParameters(generateParameters);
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
                DataSource dataSource = createDatasourceFroParameters(executeParameters);
                try {
                    executeSchmeUpdate(executeParameters, dataSource);
                } catch (Exception e) {
                    log.error(e.getMessage(), e);
                    System.exit(3);
                }
            } catch (JewelRuntimeException e) {
                System.out.println(e.getMessage());
                System.exit(3);
            }
        }
    }
}

