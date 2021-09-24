package hu.blackbelt.judo.rdbms.schema;

import com.pivovarit.function.ThrowingSupplier;
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel;
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseNamespaceFixUriHandler;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import lombok.Builder;
import lombok.Getter;
import lombok.NonNull;

import java.io.*;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.LoadArguments.liquibaseLoadArgumentsBuilder;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.SaveArguments.liquibaseSaveArgumentsBuilder;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.buildLiquibaseModel;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.loadLiquibaseModel;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsIncremental.transformRdbmsIncrementalModel;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel.buildRdbmsModel;
import static hu.blackbelt.judo.rdbms.schema.RdbmsIncrementalExecutionContext.ExecutionPhase.*;
import static hu.blackbelt.judo.tatami.rdbms2liquibase.Rdbms2LiquibaseIncremental.executeRdbms2LiquibaseIncrementalTransformation;
import static java.lang.String.format;
import static java.util.Optional.ofNullable;

@Getter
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

    final LiquibaseModel checkModel;
    final LiquibaseModel backupModel;
    final LiquibaseModel beforeIncrementalModel;
    final LiquibaseModel updateDataBeforeIncrementalModel;
    final LiquibaseModel incrementalLiquibaseModel;
    final LiquibaseModel updateDataAfterIncrementalModel;
    final LiquibaseModel afterIncrementalModel;
    final LiquibaseModel dropBackupModel;

    final String dialect;
    final Map<String, String> missingScripts;

    @Builder
    public static class RdbmsIncrementalExecutionContextParameter {
        @NonNull
        RdbmsModel baseModel;

        @NonNull
        RdbmsModel newModel;

        @NonNull
        String dialect;

        @NonNull
        File sqlOutput;

        @NonNull
        File sqlScriptPath;

        LiquibaseModel checkupModel;
        LiquibaseModel backupModel;
        LiquibaseModel beforeIncrementalModel;
        LiquibaseModel updateDataBeforeIncrementalModel;
        LiquibaseModel incrementalModel;
        LiquibaseModel updateDataAfterIncrementalModel;
        LiquibaseModel afterIncrementalModel;
        LiquibaseModel dropBackupModel;

        URL checkupModelUrl;
        URL backupModelUrl;
        URL beforeIncrementalModelUrl;
        URL updateDataBeforeIncrementalModelUrl;
        URL incrementalModelUrl;
        URL updateDataAfterIncrementalModelUrl;
        URL afterIncrementalModelUrl;
        URL dropBackupModelUrl;
    }

    private RdbmsIncrementalExecutionContext(RdbmsIncrementalExecutionContextParameter parameter) throws Exception {
        this.dialect = parameter.dialect;

        checkModel = resolve(parameter.baseModel, parameter.newModel, parameter.checkupModel, parameter.checkupModelUrl, check);
        backupModel = resolve(parameter.baseModel, parameter.newModel, parameter.backupModel, parameter.backupModelUrl, backup);
        beforeIncrementalModel = resolve(parameter.baseModel, parameter.newModel, parameter.beforeIncrementalModel, parameter.beforeIncrementalModelUrl, beforeIncremental);
        updateDataBeforeIncrementalModel = resolve(parameter.baseModel, parameter.newModel, parameter.updateDataBeforeIncrementalModel, parameter.updateDataBeforeIncrementalModelUrl, updateDataBeforeIncremental);
        incrementalLiquibaseModel = resolve(parameter.baseModel, parameter.newModel, parameter.incrementalModel, parameter.incrementalModelUrl, incremental);
        updateDataAfterIncrementalModel = resolve(parameter.baseModel, parameter.newModel, parameter.updateDataAfterIncrementalModel, parameter.updateDataAfterIncrementalModelUrl, updateDataAfterIncremental);
        afterIncrementalModel = resolve(parameter.baseModel, parameter.newModel, parameter.afterIncrementalModel, parameter.updateDataAfterIncrementalModelUrl, updateDataAfterIncremental);
        dropBackupModel = resolve(parameter.baseModel, parameter.newModel, parameter.dropBackupModel, parameter.dropBackupModelUrl, dropBackup);


//        RdbmsModel incrementalModel = buildRdbmsModel().name(originalModel.getVersion() + "-" + newModel.getVersion() + "-IncrementalModel").build();
//        transformRdbmsIncrementalModel(originalModel, newModel, incrementalModel, dialect, true);

        /* For newer vesion
        missingScripts = executeRdbms2LiquibaseIncrementalTransformation(rdbms2LiquibaseIncrementalParameter()
                .incrementalRdbmsModel(incrementalModel)
                .dbCheckupLiquibaseModel(dbCheckupModel)
                .dbBackupLiquibaseModel(dbBackupLiquibaseModel)
                .beforeIncrementalLiquibaseModel(beforeIncrementalModel)
                .updateDataBeforeIncrementalLiquibaseModel(updateDataBeforeIncrementalModel)
                .incrementalLiquibaseModel(incrementalLiquibaseModel)
                .updateDataAfterIncrementalLiquibaseModel(updateDataAfterIncrementalModel)
                .afterIncrementalLiquibaseModel(afterIncrementalModel)
                .dbDropBackupLiquibaseModel(dbDropBackupLiquibaseModel)
                .dialect(dialect)
                .sqlOutput(sqlOutput)
                .sqlScriptPath(sqlScriptPath));
         */
        missingScripts = new HashMap<>();
        /*
        missingScripts = executeRdbms2LiquibaseIncrementalTransformation(
                incrementalModel,
                checkModel,
                backupModel,
                beforeIncrementalModel,
                updateDataBeforeIncrementalModel,
                incrementalLiquibaseModel,
                updateDataAfterIncrementalModel,
                afterIncrementalModel,
                dropBackupModel,
                dialect,
                sqlOutput,
                sqlScriptPath);


         */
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
        saveLiquibase(checkModel, target);
        saveLiquibase(backupModel, target);
        saveLiquibase(beforeIncrementalModel, target);
        saveLiquibase(updateDataBeforeIncrementalModel, target);
        saveLiquibase(incrementalLiquibaseModel, target);
        saveLiquibase(updateDataAfterIncrementalModel, target);
        saveLiquibase(afterIncrementalModel, target);
        saveLiquibase(dropBackupModel, target);
    }

    public LiquibaseModel resolve(RdbmsModel baseModel, RdbmsModel newModel, LiquibaseModel provided, URL providedUrl, ExecutionPhase phase) {
        return ofNullable(provided).orElseGet(ThrowingSupplier.unchecked(() -> {

            if (providedUrl != null) {
                return loadLiquibaseModel(liquibaseLoadArgumentsBuilder()
                        .inputStream(providedUrl.openStream()));
            } else {
                return buildLiquibaseModel().name(
                        baseModel.getVersion() + "-" + newModel.getVersion() + "-" + phase.toString()).build();

            }
        }));


    }

    public boolean isApplyable() {
        return missingScripts.size() == 0;
    }

    private String getLiquibaseFileName(final LiquibaseModel liquibaseModel) {
        return liquibaseModel.getName() + dialect + ".changeset.xml";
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
}
