package hu.blackbelt.judo.rdbms.schema;

import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel;
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseNamespaceFixUriHandler;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;

import java.io.*;
import java.util.HashMap;
import java.util.Map;

import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.SaveArguments.liquibaseSaveArgumentsBuilder;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.buildLiquibaseModel;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsIncremental.transformRdbmsIncrementalModel;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel.buildRdbmsModel;
import static hu.blackbelt.judo.tatami.rdbms2liquibase.Rdbms2LiquibaseIncremental.executeRdbms2LiquibaseIncrementalTransformation;
import static java.lang.String.format;

public class IncrementalExecutionContext {
    final LiquibaseModel dbCheckupModel = buildLiquibaseModel().name("DbCheckup").build();
    final LiquibaseModel dbBackupLiquibaseModel = buildLiquibaseModel().name("DbBackup").build();
    final LiquibaseModel beforeIncrementalModel = buildLiquibaseModel().name("BeforeIncremental").build();
    final LiquibaseModel updateDataBeforeIncrementalModel = buildLiquibaseModel().name("UpdateDataBeforeIncremental").build();
    final LiquibaseModel incrementalLiquibaseModel = buildLiquibaseModel().name("IncrementalModel").build();
    final LiquibaseModel updateDataAfterIncrementalModel = buildLiquibaseModel().name("UpdateDataAfterIncremental").build();
    final LiquibaseModel afterIncrementalModel = buildLiquibaseModel().name("AfterIncremental").build();
    final LiquibaseModel dbDropBackupLiquibaseModel = buildLiquibaseModel().name("DbDropBackup").build();

    final String dialect;
    final Map<String, String> missingScripts;

    public IncrementalExecutionContext(RdbmsModel originalModel, RdbmsModel newModel, String dialect, String sqlOutput, String sqlScriptPath) throws Exception {
        this.dialect = dialect;
        RdbmsModel incrementalModel = buildRdbmsModel().name("IncrementalModel").build();
        transformRdbmsIncrementalModel(originalModel, newModel, incrementalModel, dialect, true);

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

        saveLiquibase(dbCheckupModel);
        saveLiquibase(dbBackupLiquibaseModel);
        saveLiquibase(beforeIncrementalModel);
        saveLiquibase(updateDataBeforeIncrementalModel);
        saveLiquibase(incrementalLiquibaseModel);
        saveLiquibase(updateDataAfterIncrementalModel);
        saveLiquibase(afterIncrementalModel);
        saveLiquibase(dbDropBackupLiquibaseModel);
    }

    public Map<String, InputStream> getStreams() throws IOException {
        Map<String, InputStream> ret = new HashMap<>();
        ret.put("dbCheckupModel", getStreamOf(dbCheckupModel));
        ret.put("dbBackupLiquibaseModel", getStreamOf(dbBackupLiquibaseModel));
        ret.put("beforeIncrementalModel", getStreamOf(beforeIncrementalModel));
        ret.put("updateDataBeforeIncrementalModel", getStreamOf(updateDataBeforeIncrementalModel));
        ret.put("incrementalLiquibaseModel", getStreamOf(incrementalLiquibaseModel));
        ret.put("updateDataAfterIncrementalModel", getStreamOf(updateDataAfterIncrementalModel));
        ret.put("afterIncrementalModel", getStreamOf(afterIncrementalModel));
        return ret;
    }

    public void svaeChangeSets(File target) throws IOException {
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
