package hu.blackbelt.judo.rdbms.schema;

import com.pivovarit.function.ThrowingSupplier;
import com.vdurmont.semver4j.Semver;
import hu.blackbelt.epsilon.runtime.execution.impl.Slf4jLog;
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel;
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseNamespaceFixUriHandler;
import hu.blackbelt.judo.meta.rdbms.RdbmsOperationMeta;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.meta.rdbms.support.RdbmsModelResourceSupport;
import hu.blackbelt.judo.tatami.rdbms2liquibase.FileSystemReviewResolver;
import hu.blackbelt.judo.tatami.rdbms2liquibase.ReviewResolver;
import lombok.Builder;
import lombok.Getter;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;

import java.io.*;
import java.math.BigInteger;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.LoadArguments.liquibaseLoadArgumentsBuilder;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.SaveArguments.liquibaseSaveArgumentsBuilder;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.buildLiquibaseModel;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.loadLiquibaseModel;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsIncremental.transformRdbmsIncrementalModel;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel.SaveArguments.rdbmsSaveArgumentsBuilder;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel.buildRdbmsModel;
import static hu.blackbelt.judo.rdbms.schema.RdbmsCloneUtil.cloneRdbms;
import static hu.blackbelt.judo.rdbms.schema.RdbmsIncrementalExecutionContext.ExecutionPhase.*;
import static hu.blackbelt.judo.tatami.rdbms2liquibase.Rdbms2Liquibase.calculateRdbms2LiquibaseTransformationScriptURI;
import static hu.blackbelt.judo.tatami.rdbms2liquibase.Rdbms2LiquibaseIncremental.executeRdbms2LiquibaseIncrementalTransformation;
import static java.lang.String.format;
import static java.util.Optional.ofNullable;

@Getter
@Slf4j
public class RdbmsIncrementalExecutionContext {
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
    final RdbmsModel newModel;
    final RdbmsModel incrementalModel;

    final Semver baseVersion;
    final Semver newVersion;

    final LiquibaseModel checkModel;
    final LiquibaseModel backupModel;
    final LiquibaseModel beforeIncrementalModel;
    final LiquibaseModel updateDataBeforeIncrementalModel;
    final LiquibaseModel incrementalLiquibaseModel;
    final LiquibaseModel updateDataAfterIncrementalModel;
    final LiquibaseModel afterIncrementalModel;
    final LiquibaseModel dropBackupModel;
    final ReviewResolver reviewResolver;

    final String dialect;
    final Map<String, String> missingSqlScripts;
    final File schemaSqlScriptsDirectory;
    final Map<String, String> backupDataScripts;
    final File dataScriptsSqlDirectory;


    @Builder
    public static class RdbmsIncrementalExecutionContextParameter {
        @NonNull
        RdbmsModel baseModel;

        @NonNull
        RdbmsModel newModel;

        @NonNull
        String dialect;

        String newVersion;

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

    public static RdbmsIncrementalExecutionContext createRdbmsIncrementalExecutionContext(RdbmsIncrementalExecutionContextParameter.RdbmsIncrementalExecutionContextParameterBuilder builder) throws Exception {
        return new RdbmsIncrementalExecutionContext(builder.build());
    }

    private RdbmsIncrementalExecutionContext(RdbmsIncrementalExecutionContextParameter parameter) throws Exception {
        this.dialect = parameter.dialect;

        RdbmsModel baseModelForVersion = cloneRdbms(parameter.baseModel, null);
        RdbmsModel newModelForVersion = cloneRdbms(parameter.newModel, null);

        baseVersion = new Semver(baseModelForVersion.getVersion());
        Semver calculatedNewVersion = new Semver(newModelForVersion.getVersion());
        if (parameter.newVersion != null && parameter.newVersion.trim() != "") {
            calculatedNewVersion = new Semver(parameter.newVersion);
        }

        if (baseVersion.isEqualTo(calculatedNewVersion)) {
            final ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
            newModelForVersion.saveRdbmsModel(rdbmsSaveArgumentsBuilder()
                    .outputStream(byteArrayOutputStream)
                    .build());
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            String sha1 = new BigInteger(1,
                    digest.digest(byteArrayOutputStream.toByteArray())).toString(16);
            newVersion = calculatedNewVersion.nextPatch().withSuffix(sha1);
        } else {
            newVersion = calculatedNewVersion;
        }

        baseModel = buildRdbmsModel()
                .name(baseModelForVersion.getName())
                .version(baseVersion.toString())
                .resourceSet(cloneRdbms(baseModelForVersion, baseVersion.toString()).getResourceSet())
                .build();

        newModel = buildRdbmsModel()
                .name(newModelForVersion.getName())
                .version(newVersion.toString())
                .resourceSet(cloneRdbms(newModelForVersion, newVersion.toString()).getResourceSet())
                .build();
        RdbmsModelResourceSupport.rdbmsModelResourceSupportBuilder()
                .resourceSet(newModel.getResourceSet())
                .uri(newModel.getUri()).build().getStreamOfRdbmsRdbmsModel().findFirst().get().setVersion(newVersion.toString());

        checkModel = resolve(baseModel, newModel, parameter.checkupModel, parameter.checkupModelUrl, check);
        backupModel = resolve(baseModel, newModel, parameter.backupModel, parameter.backupModelUrl, backup);
        beforeIncrementalModel = resolve(baseModel, newModel, parameter.beforeIncrementalModel,
                parameter.beforeIncrementalModelUrl, beforeIncremental);
        updateDataBeforeIncrementalModel = resolve(baseModel, newModel, parameter.updateDataBeforeIncrementalModel,
                parameter.updateDataBeforeIncrementalModelUrl, updateDataBeforeIncremental);
        incrementalLiquibaseModel = resolve(baseModel, newModel, parameter.incrementalModel,
                parameter.incrementalModelUrl, incremental);
        updateDataAfterIncrementalModel = resolve(baseModel, newModel, parameter.updateDataAfterIncrementalModel,
                parameter.updateDataAfterIncrementalModelUrl, updateDataAfterIncremental);
        afterIncrementalModel = resolve(baseModel, newModel, parameter.afterIncrementalModel,
                parameter.afterIncrementalModelUrl, aferIncremental);
        dropBackupModel = resolve(baseModel, newModel, parameter.dropBackupModel, parameter.dropBackupModelUrl,
                dropBackup);

        reviewResolver = Optional.ofNullable(parameter.reviewResolver).orElseGet(() ->
                new FileSystemReviewResolver(
                        Optional.ofNullable(parameter.schemaScripts)
                                .orElseThrow(() -> new IllegalArgumentException("ReviewResolver or SchemaScripts have to be defined"))));

        schemaSqlScriptsDirectory = parameter.schemaScripts;
        dataScriptsSqlDirectory = parameter.schemaScripts;

        incrementalModel = buildRdbmsModel().name("IncrementalModel").build();

        transformRdbmsIncrementalModel(baseModel, newModel, incrementalModel, dialect, true);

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

    }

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
    }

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
    }

    public void saveIncrementalRdbmsModel(File target) throws IOException {
        target.mkdirs();
        saveRdbms(incrementalModel, target);
    }

    public File getSaveDirectory(File target) throws IOException {
        return new File(target, baseVersion.toString() + "_to_" + newVersion.toString());
    }


    public LiquibaseModel resolve(RdbmsModel baseModel, RdbmsModel newModel, LiquibaseModel provided, URL providedUrl, ExecutionPhase phase) {
        return ofNullable(provided).orElseGet(ThrowingSupplier.unchecked(() -> {

            if (providedUrl != null) {
                return loadLiquibaseModel(liquibaseLoadArgumentsBuilder()
                        .inputStream(providedUrl.openStream()));
            } else {
                return buildLiquibaseModel().name(String.format("%02d", phase.ordinal()) + "_" + phase.toString()).build();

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

    public void createMissingScripts(File target) {
        target.mkdirs();
        Optional.ofNullable(target).orElseThrow(() -> new IllegalArgumentException("SchemaScripts have to be defined"));
        missingSqlScripts.forEach((name, message) -> {
            try {
                Files.write(new File(target, name).toPath(), ("// " + message).getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new IllegalStateException("Could not create file: " + name, e);
            }
        });
    }

    private String getLiquibaseFileName(final LiquibaseModel liquibaseModel) {
        return liquibaseModel.getName() + "_" + dialect + ".changeset.xml";
    }

    private String getRdbmsFileName(final RdbmsModel rdbmsModel) {
        return rdbmsModel.getName() + "-rdbms.model";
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

    public boolean isIdentical(StringBuilder reportBuilder) throws SQLException {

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
        printReport(rdbmsOperation, sb);
        if (reportBuilder == null && sb.toString().length() > 0) {
            log.error(sb.toString());
        }
        return rdbmsOperation.getIncrementalModel().getTableOperations().size() == 0;
    }

}
