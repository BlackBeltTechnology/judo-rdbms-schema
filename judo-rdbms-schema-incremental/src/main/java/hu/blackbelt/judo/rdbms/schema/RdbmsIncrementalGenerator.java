package hu.blackbelt.judo.rdbms.schema;

import com.diogonunes.jcolor.Ansi;
import com.diogonunes.jcolor.Attribute;
import com.pivovarit.function.ThrowingSupplier;
import com.vdurmont.semver4j.Semver;
import hu.blackbelt.epsilon.runtime.execution.impl.Slf4jLog;
import hu.blackbelt.judo.meta.liquibase.databaseChangeLog;
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel;
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseNamespaceFixUriHandler;
import hu.blackbelt.judo.meta.rdbms.RdbmsOperationMeta;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.meta.rdbms.support.RdbmsModelResourceSupport;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelStoreRepository;
import hu.blackbelt.judo.rdbms.schema.modelstore.ModelVersion;
import hu.blackbelt.judo.tatami.rdbms2liquibase.FileSystemReviewResolver;
import hu.blackbelt.judo.tatami.rdbms2liquibase.ReviewResolver;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.exception.LiquibaseException;
import liquibase.resource.ClassLoaderResourceAccessor;
import liquibase.resource.InputStreamList;
import liquibase.resource.ResourceAccessor;
import lombok.Builder;
import lombok.Getter;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;

import javax.sql.DataSource;
import java.io.*;
import java.math.BigInteger;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static com.diogonunes.jcolor.Ansi.colorize;
import static com.diogonunes.jcolor.Attribute.*;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.LoadArguments.liquibaseLoadArgumentsBuilder;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.SaveArguments.liquibaseSaveArgumentsBuilder;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.buildLiquibaseModel;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.loadLiquibaseModel;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModelStreamProvider.getStreamFromLiquibaseModel;
import static hu.blackbelt.judo.meta.liquibase.util.builder.LiquibaseBuilders.newIncludeBuilder;
import static hu.blackbelt.judo.meta.liquibase.util.builder.LiquibaseBuilders.newdatabaseChangeLogBuilder;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsIncremental.transformRdbmsIncrementalModel;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel.SaveArguments.rdbmsSaveArgumentsBuilder;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel.buildRdbmsModel;
import static hu.blackbelt.judo.rdbms.schema.RdbmsCloneUtil.cloneRdbms;
import static hu.blackbelt.judo.rdbms.schema.RdbmsIncrementalGenerator.ExecutionPhase.*;
import static hu.blackbelt.judo.tatami.rdbms2liquibase.Rdbms2Liquibase.calculateRdbms2LiquibaseTransformationScriptURI;
import static hu.blackbelt.judo.tatami.rdbms2liquibase.Rdbms2LiquibaseIncremental.executeRdbms2LiquibaseIncrementalTransformation;
import static java.lang.String.format;
import static java.util.Optional.ofNullable;

@Getter
@Slf4j
public class RdbmsIncrementalGenerator {
    public static final String JUDO_MODEL_VERSIONS = "JUDO_MODEL_VERSIONS";
    public static final String RDBMS_MODEL_TYPE = "rdbms";

    public enum ExecutionPhase {
        check,
        backup,
        beforeIncremental,
        updateDataBeforeIncremental,
        incremental,
        updateDataAfterIncremental,
        aferIncremental,
        dropBackup,
    }

    final RdbmsModel baseModel;
    final RdbmsModel updatedModel;
    final RdbmsModel incrementalModel;

    final Semver baseVersion;
    final Semver updatedVersion;

    final LiquibaseModel checkModel;
    final LiquibaseModel backupModel;
    final LiquibaseModel beforeIncrementalModel;
    final LiquibaseModel updateDataBeforeIncrementalModel;
    final LiquibaseModel incrementalLiquibaseModel;
    final LiquibaseModel updateDataAfterIncrementalModel;
    final LiquibaseModel afterIncrementalModel;
    final LiquibaseModel dropBackupModel;
    final ReviewResolver reviewResolver;

    final LiquibaseModel aggregated;

    final String dialect;
    final Map<String, String> missingSqlScripts;
    final File schemaSqlScriptsDirectory;
    final Map<String, String> backupDataScripts;
    final File dataScriptsSqlDirectory;

    final RdbmsIncrementalExecutionContextParameter parameter;
    final ReviewCollector reviewCollector;

    @Builder
    public static class RdbmsIncrementalExecutionContextParameter {
        @NonNull
        RdbmsModel baseModel;

        @NonNull
        RdbmsModel updatedModel;

        @NonNull
        String dialect;

        @Builder.Default
        String modelStoreName = JUDO_MODEL_VERSIONS;

        String updatedVersion;

        LiquibaseModel checkupModel;
        LiquibaseModel backupModel;
        LiquibaseModel beforeIncrementalModel;
        LiquibaseModel updateDataBeforeIncrementalModel;
        LiquibaseModel incrementalModel;
        LiquibaseModel updateDataAfterIncrementalModel;
        LiquibaseModel afterIncrementalModel;
        LiquibaseModel dropBackupModel;
        File schemaScripts;
        File dataScripts;

        URL checkupModelUrl;
        URL backupModelUrl;
        URL beforeIncrementalModelUrl;
        URL updateDataBeforeIncrementalModelUrl;
        URL incrementalModelUrl;
        URL updateDataAfterIncrementalModelUrl;
        URL afterIncrementalModelUrl;
        URL dropBackupModelUrl;

        ReviewResolver reviewResolver;
    }

    public static RdbmsIncrementalGenerator createRdbmsIncrementalExecutionContext(
            RdbmsIncrementalExecutionContextParameter.RdbmsIncrementalExecutionContextParameterBuilder builder)
            throws Exception {
        return new RdbmsIncrementalGenerator(builder.build());
    }

    private String getModelDigest(RdbmsModel rdbms) throws RdbmsModel.RdbmsValidationException, IOException, NoSuchAlgorithmException {
        final ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        rdbms.saveRdbmsModel(rdbmsSaveArgumentsBuilder()
                .outputStream(byteArrayOutputStream)
                .build());
        MessageDigest digest = MessageDigest.getInstance("SHA-1");
        String sha1 = new BigInteger(1,
                digest.digest(byteArrayOutputStream.toByteArray())).toString(16);
        return sha1;
    }

    private RdbmsIncrementalGenerator(RdbmsIncrementalExecutionContextParameter parameter) throws Exception {
        this.dialect = parameter.dialect;
        this.parameter = parameter;

        RdbmsModel baseModelForVersion = cloneRdbms(parameter.baseModel, null);
        RdbmsModel updatedModelForVersion = cloneRdbms(parameter.updatedModel, null);

        baseVersion = new Semver(baseModelForVersion.getVersion());
        Semver calculatedUpdatedVersion = new Semver(updatedModelForVersion.getVersion());
        if (parameter.updatedVersion != null && parameter.updatedVersion.trim() != "") {
            calculatedUpdatedVersion = new Semver(parameter.updatedVersion);
        }

        if (baseVersion.isEquivalentTo(calculatedUpdatedVersion)) {
            updatedVersion = calculatedUpdatedVersion.nextPatch()
                    .withSuffix(getModelDigest(updatedModelForVersion));
        } else if (baseVersion.isGreaterThan(calculatedUpdatedVersion)) {
            updatedVersion = baseVersion.nextPatch()
                    .withSuffix(getModelDigest(updatedModelForVersion));
        } else {
            updatedVersion = calculatedUpdatedVersion;
        }

        baseModel = buildRdbmsModel()
                .name(baseModelForVersion.getName())
                .version(baseVersion.toString())
                .resourceSet(cloneRdbms(baseModelForVersion, baseVersion.toString()).getResourceSet())
                .build();

        updatedModel = buildRdbmsModel()
                .name(updatedModelForVersion.getName())
                .version(updatedVersion.toString())
                .resourceSet(cloneRdbms(updatedModelForVersion, updatedVersion.toString()).getResourceSet())
                .build();
        RdbmsModelResourceSupport.rdbmsModelResourceSupportBuilder()
                .resourceSet(updatedModel.getResourceSet())
                .uri(updatedModel.getUri()).build().getStreamOfRdbmsRdbmsModel().findFirst().get().setVersion(updatedVersion.toString());

        checkModel = resolve(parameter.checkupModel, parameter.checkupModelUrl, check);
        backupModel = resolve(parameter.backupModel, parameter.backupModelUrl, backup);
        beforeIncrementalModel = resolve(parameter.beforeIncrementalModel, parameter.beforeIncrementalModelUrl, beforeIncremental);
        updateDataBeforeIncrementalModel = resolve(parameter.updateDataBeforeIncrementalModel, parameter.updateDataBeforeIncrementalModelUrl, updateDataBeforeIncremental);
        incrementalLiquibaseModel = resolve(parameter.incrementalModel, parameter.incrementalModelUrl, incremental);
        updateDataAfterIncrementalModel = resolve(parameter.updateDataAfterIncrementalModel, parameter.updateDataAfterIncrementalModelUrl, updateDataAfterIncremental);
        afterIncrementalModel = resolve(parameter.afterIncrementalModel, parameter.afterIncrementalModelUrl, aferIncremental);
        dropBackupModel = resolve(parameter.dropBackupModel, parameter.dropBackupModelUrl, dropBackup);

        reviewResolver = new ReviewResolverAndCollector(
                Optional.ofNullable(parameter.reviewResolver).orElseGet(() ->
                        new FileSystemReviewResolver(
                                Optional.ofNullable(parameter.schemaScripts)
                                        .orElseThrow(() -> new IllegalArgumentException("ReviewResolver or SchemaScripts have to be defined"))))
        );

        reviewCollector = (ReviewResolverAndCollector) reviewResolver;

        schemaSqlScriptsDirectory = parameter.schemaScripts;
        dataScriptsSqlDirectory = parameter.schemaScripts;

        incrementalModel = buildRdbmsModel()
                .name(baseModel.getName() + "_incremental")
                .version(baseModel.getVersion() + "_to_" + updatedModel.getVersion()).build();

        transformRdbmsIncrementalModel(cloneRdbms(baseModel, null),
                cloneRdbms(updatedModel, null),
                incrementalModel,
                dialect,
                true);

        missingSqlScripts = new HashMap<>();
        backupDataScripts = new HashMap<>();

        executeRdbms2LiquibaseIncrementalTransformation(
                incrementalModel,
                checkModel,
                backupModel,
                beforeIncrementalModel,
                updateDataBeforeIncrementalModel,
                incrementalLiquibaseModel,
                updateDataAfterIncrementalModel,
                afterIncrementalModel,
                dropBackupModel,
                new Slf4jLog(log),
                calculateRdbms2LiquibaseTransformationScriptURI(),
                dialect,
                missingSqlScripts,
                reviewResolver,
                backupDataScripts
        );

        aggregated = buildLiquibaseModel()
                .name("00_" + baseModel.getName() + "_incremental")
                .version(baseVersion.toString() + "_to_" + updatedVersion.toString())
                .build();


        databaseChangeLog changeLog = newdatabaseChangeLogBuilder()
                .withInclude(newIncludeBuilder()
                        .withFile(getLiquibaseFileName(checkModel))
                        .build())
                .withInclude(newIncludeBuilder()
                        .withFile(getLiquibaseFileName(backupModel))
                        .build())
                .withInclude(newIncludeBuilder()
                        .withFile(getLiquibaseFileName(beforeIncrementalModel))
                        .build())
                .withInclude(newIncludeBuilder()
                        .withFile(getLiquibaseFileName(updateDataBeforeIncrementalModel))
                        .build())
                .withInclude(newIncludeBuilder()
                        .withFile(getLiquibaseFileName(incrementalLiquibaseModel))
                        .build())
                .withInclude(newIncludeBuilder()
                        .withFile(getLiquibaseFileName(updateDataAfterIncrementalModel))
                        .build())
                .withInclude(newIncludeBuilder()
                        .withFile(getLiquibaseFileName(afterIncrementalModel))
                        .build())
                .build();

        aggregated.addContent(changeLog);

    }

    /*
    public Map<ExecutionPhase, InputStream> getStreams() throws IOException {
        Map<ExecutionPhase, InputStream> ret = new HashMap<>();
        ret.put(check, getStreamOf(checkModel));
        ret.put(backup, getStreamOf(backupModel));
        ret.put(beforeIncremental, getStreamOf(beforeIncrementalModel));
        ret.put(updateDataBeforeIncremental, getStreamOf(updateDataBeforeIncrementalModel));
        ret.put(incremental, getStreamOf(incrementalLiquibaseModel));
        ret.put(updateDataAfterIncremental, getStreamOf(updateDataAfterIncrementalModel));
        ret.put(aferIncremental, getStreamOf(afterIncrementalModel));
        ret.put(dropBackup, getStreamOf(dropBackupModel));
        return ret;
    } */

    public void saveChangeSets(File target) throws IOException {
        target.mkdirs();
        saveLiquibase(checkModel, target);
        saveLiquibase(backupModel, target);
        saveLiquibase(beforeIncrementalModel, target);
        saveLiquibase(updateDataBeforeIncrementalModel, target);
        saveLiquibase(incrementalLiquibaseModel, target);
        saveLiquibase(updateDataAfterIncrementalModel, target);
        saveLiquibase(afterIncrementalModel, target);
        saveLiquibase(dropBackupModel, target);
        saveLiquibase(aggregated, target);
    }

    public void saveIncrementalRdbmsModel(File target) throws IOException {
        target.mkdirs();
        saveRdbms(baseModel, target);
        saveRdbms(updatedModel, target);
        saveRdbms(incrementalModel, target);
    }

    public File getSaveDirectory(File target) throws IOException {
        return new File(target, baseVersion.toString() + "_to_" + updatedVersion.toString());
    }


    public LiquibaseModel resolve(LiquibaseModel provided, URL providedUrl, ExecutionPhase phase) {
        return ofNullable(provided).orElseGet(ThrowingSupplier.unchecked(() -> {

            if (providedUrl != null) {
                return loadLiquibaseModel(liquibaseLoadArgumentsBuilder()
                        .inputStream(providedUrl.openStream()));
            } else {
                return buildLiquibaseModel().name(String.format("%02d", phase.ordinal() + 1) + "_" + phase.toString()).build();

            }
        }));
    }

    public boolean isApplyable() {
        return missingSqlScripts.size() == 0;
    }

    public void createBackupDataScripts(File target) {
        target.mkdirs();
        Optional.ofNullable(target).orElseThrow(() -> new IllegalArgumentException("DataScripts have to be defined"));
        backupDataScripts.forEach((name, contant) -> {
            try {
                Files.write(new File(target, name).toPath(), contant.getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new IllegalStateException("Could not create file: " + name, e);
            }
        });
    }

    public void createMissingReviewScripts(File target) {
        target.mkdirs();
        Optional.ofNullable(target).orElseThrow(() -> new IllegalArgumentException("SchemaScripts have to be defined"));
        missingSqlScripts.forEach((name, message) -> {
            try {
                Files.write(new File(target, name + ".missing").toPath(), ("// " + message).getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new IllegalStateException("Could not create file: " + name, e);
            }
        });
    }

    public void saveReviewScripts(File target) {
        target.mkdirs();
        Optional.ofNullable(target).orElseThrow(() -> new IllegalArgumentException("SchemaScripts have to be defined"));
        reviewCollector.getReviewScripts().forEach((name, content) -> {
            try {
                Files.write(new File(target, name).toPath(), content.getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new IllegalStateException("Could not create file: " + name, e);
            }
        });
    }


    private String getLiquibaseFileName(final LiquibaseModel liquibaseModel) {
        return liquibaseModel.getName() + "_" + dialect + ".changeset.xml";
    }

    private String getRdbmsFileName(final RdbmsModel rdbmsModel) {
        return rdbmsModel.getName() + "-rdbms_" + rdbmsModel.getVersion() + "_" + dialect + ".model";
    }

    private ByteArrayInputStream getStreamOf(LiquibaseModel liquibaseModel) throws IOException {
        return new ByteArrayInputStream(saveLiquibase(liquibaseModel).toByteArray());
    }

    private ByteArrayOutputStream saveLiquibase(LiquibaseModel liquibaseModel) throws IOException {
        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        try {
            liquibaseModel.saveLiquibaseModel(
                    liquibaseSaveArgumentsBuilder()
                            .outputStream(LiquibaseNamespaceFixUriHandler.fixUriOutputStream(stream)));
        } catch (LiquibaseModel.LiquibaseValidationException | IOException ex) {
            throw new IOException(format("Model:\n%s\nDiagnostic:\n%s", liquibaseModel.asString(), liquibaseModel.getDiagnosticsAsString()));
        }
        return stream;
    }

    private void saveLiquibase(LiquibaseModel liquibaseModel, File target) throws IOException {
        ByteArrayOutputStream stream = saveLiquibase(liquibaseModel);
        stream.writeTo(new FileOutputStream(new File(target, getLiquibaseFileName(liquibaseModel))));
    }

    private ByteArrayOutputStream saveRdbms(RdbmsModel rdbmsModel) throws IOException {
        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        try {
            rdbmsModel.saveRdbmsModel(
                    rdbmsSaveArgumentsBuilder()
                            .outputStream(LiquibaseNamespaceFixUriHandler.fixUriOutputStream(stream)));
        } catch (IOException | RdbmsModel.RdbmsValidationException ex) {
            throw new IOException(format("Model:\n%s\nDiagnostic:\n%s", rdbmsModel.asString(), rdbmsModel.getDiagnosticsAsString()));
        }
        return stream;
    }

    private void saveRdbms(RdbmsModel rdbmsModel, File target) throws IOException {
        ByteArrayOutputStream stream = saveRdbms(rdbmsModel);
        stream.writeTo(new FileOutputStream(new File(target, getRdbmsFileName(rdbmsModel))));
    }

    public void save(File target) throws IOException {
        saveIncrementalRdbmsModel(target);
        saveChangeSets(target);
        createMissingReviewScripts(target);
        saveReviewScripts(target);
        createBackupDataScripts(target);
    }

    public boolean isIdentical(StringBuilder reportBuilder) {

        RdbmsModelResourceSupport incremental = RdbmsModelResourceSupport.rdbmsModelResourceSupportBuilder()
                .resourceSet(incrementalModel.getResourceSet())
                .build();

        // Make diff and check there is any change in model. It there is have to stop the run.
        RdbmsOperationMeta rdbmsOperation = incremental.getStreamOfRdbmsRdbmsOperationMeta()
                .findFirst().orElseThrow(() -> new IllegalStateException("Could not get RDBMS Operation meta"));

        StringBuilder sb = reportBuilder;
        if (sb == null) {
            sb = new StringBuilder();
        }

        CheckRdbmsModelCompatibility.printReport(rdbmsOperation, sb);
        if (reportBuilder == null && sb.toString().length() > 0) {
            log.error(sb.toString());
        }
        return rdbmsOperation.getIncrementalModel().getTableOperations().size() == 0;
    }

    public void executeIncremental(ResourceAccessor resourceAccessor, DataSource dataSource) throws SQLException,
            RdbmsModel.RdbmsValidationException, IOException, LiquibaseException, URISyntaxException {
        try (Connection connection = dataSource.getConnection()) {

            ModelStoreRepository modelStoreRepository = new ModelStoreRepository(dataSource, JUDO_MODEL_VERSIONS);
            ModelVersion modelVersion =
                    modelStoreRepository.getLatestVersion(baseModel.getName()).orElseThrow(() ->
                            new IllegalStateException("No version is loaded to database"));


            RdbmsModel rdbmsModel = RdbmsModel.loadRdbmsModel(RdbmsModel.LoadArguments.rdbmsLoadArgumentsBuilder()
                            .name(baseModel.getName())
                            .inputStream(modelVersion.getEntryByModelType(RDBMS_MODEL_TYPE).getData())
                            .uri(org.eclipse.emf.common.util.URI.createURI("base"))
                    .build());

            Attribute[] VERSION_LAVBEL_COLOR = new Attribute[]{YELLOW_TEXT(), NONE(), BOLD()};
            Attribute[] RED_COLOR = new Attribute[]{RED_TEXT(), NONE(), BOLD()};

            StringBuilder report = new StringBuilder();
            if (!CheckRdbmsModelCompatibility.isRdbmsModelIdentical(rdbmsModel, baseModel, dialect, report)) {
                throw new IllegalStateException("Model in DataBase not compatible with the Incremental's base model: \n" + colorize(report.toString(), RED_COLOR));
            }

            log.info(colorize("Version in database: ", VERSION_LAVBEL_COLOR) + colorize(modelVersion.getVersion(), RED_COLOR));
            log.info(colorize("Base model version: ", VERSION_LAVBEL_COLOR) + colorize(baseVersion.toString(), RED_COLOR));
            log.info(colorize("Update model version: ", VERSION_LAVBEL_COLOR) + colorize(updatedVersion.toString(), RED_COLOR));

            JdbcConnection jdbcConnection = new JdbcConnection(connection);
            Database database = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(jdbcConnection);
            database.setConnection(jdbcConnection);

            Liquibase liquibase = new Liquibase(getLiquibaseFileName(aggregated), resourceAccessor, database);
            log.info("Executing liquibase: " + baseModel.getName());
            synchronized (dataSource) {
                liquibase.update((String) null);
            }

            Liquibase dropBackup = new Liquibase(getLiquibaseFileName(dropBackupModel), resourceAccessor, database);
            log.info("Executing liquibase: " + baseModel.getName());
            synchronized (dataSource) {
                dropBackup.update((String) null);
            }
        }
    }
}
