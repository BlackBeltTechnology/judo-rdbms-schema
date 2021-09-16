package hu.blackbelt.judo.rdbms.schema;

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

    final LiquibaseModel dbCheckupModel;
    final LiquibaseModel dbBackupLiquibaseModel;
    final LiquibaseModel beforeIncrementalModel;
    final LiquibaseModel updateDataBeforeIncrementalModel;
    final LiquibaseModel incrementalLiquibaseModel;
    final LiquibaseModel updateDataAfterIncrementalModel;
    final LiquibaseModel afterIncrementalModel;
    final LiquibaseModel dbDropBackupLiquibaseModel;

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


        //dbCheckupModel = Optional.ofNullable(parameter.checkupModel).orElseGet(() ->
        //
        //        RdbmsModel.loadRdbmsModel())

        dbCheckupModel = ofNullable(parameter.checkupModel).orElseGet(() -> {

                if (parameter.checkupModelUrl != null) {
                    loadLiquibaseModel(liquibaseLoadArgumentsBuilder()
                            .inputStream(parameter.checkupModelUrl.openStream());
                } else {
                    return buildLiquibaseModel().name(
                            parameter.baseModel.getVersion() + "-" + parameter.newModel.getVersion() + "-DbCheckup").build())

                }
                });


        dbCheckupModel = buildLiquibaseModel().name(
                originalModel.getVersion() + "-" + newModel.getVersion() + "-DbCheckup").build();
        dbBackupLiquibaseModel = buildLiquibaseModel()
                .name(originalModel.getVersion() + "-" + newModel.getVersion() + "-DbBackup").build();
        beforeIncrementalModel = buildLiquibaseModel()
                .name(originalModel.getVersion() + "-" + newModel.getVersion() + "-BeforeIncremental").build();
        updateDataBeforeIncrementalModel = buildLiquibaseModel()
                .name(originalModel.getVersion() + "-" + newModel.getVersion() + "-UpdateDataBeforeIncremental").build();
        incrementalLiquibaseModel = buildLiquibaseModel()
                .name(originalModel.getVersion() + "-" + newModel.getVersion() + "-IncrementalModel").build();
        updateDataAfterIncrementalModel = buildLiquibaseModel()
                .name(originalModel.getVersion() + "-" + newModel.getVersion() + "-UpdateDataAfterIncremental").build();
        afterIncrementalModel = buildLiquibaseModel()
                .name(originalModel.getVersion() + "-" + newModel.getVersion() + "-AfterIncremental").build();
        dbDropBackupLiquibaseModel = buildLiquibaseModel()
                .name(originalModel.getVersion() + "-" + newModel.getVersion() + "-DbDropBackup").build();

        RdbmsModel incrementalModel = buildRdbmsModel().name(originalModel.getVersion() + "-" + newModel.getVersion() + "-IncrementalModel").build();
        transformRdbmsIncrementalModel(originalModel, newModel, incrementalModel, dialect, true);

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
        missingScripts = executeRdbms2LiquibaseIncrementalTransformation(
                incrementalModel,
                dbCheckupModel,
                dbBackupLiquibaseModel,
                beforeIncrementalModel,
                updateDataBeforeIncrementalModel,
                incrementalLiquibaseModel,
                updateDataAfterIncrementalModel,
                afterIncrementalModel,
                dbDropBackupLiquibaseModel,
                dialect,
                sqlOutput,
                sqlScriptPath);

    }

    public static RdbmsIncrementalExecutionContext from()

    public Map<ExecutionPhase, InputStream> getStreams() throws IOException {
        Map<ExecutionPhase, InputStream> ret = new HashMap<>();
        ret.put(check, getStreamOf(dbCheckupModel));
        ret.put(backup, getStreamOf(dbBackupLiquibaseModel));
        ret.put(beforeIncremental, getStreamOf(beforeIncrementalModel));
        ret.put(updateDataBeforeIncremental, getStreamOf(updateDataBeforeIncrementalModel));
        ret.put(incremental, getStreamOf(incrementalLiquibaseModel));
        ret.put(updateDataAfterIncremental, getStreamOf(updateDataAfterIncrementalModel));
        ret.put(aferIncremental, getStreamOf(afterIncrementalModel));
        ret.put(dropBackup, getStreamOf(dbDropBackupLiquibaseModel));
        return ret;
    }

    public void saveChangeSets(File target) throws IOException {
        saveLiquibase(dbCheckupModel, target);
        saveLiquibase(dbBackupLiquibaseModel, target);
        saveLiquibase(beforeIncrementalModel, target);
        saveLiquibase(updateDataBeforeIncrementalModel, target);
        saveLiquibase(incrementalLiquibaseModel, target);
        saveLiquibase(updateDataAfterIncrementalModel, target);
        saveLiquibase(afterIncrementalModel, target);
        saveLiquibase(dbDropBackupLiquibaseModel, target);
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
