package hu.blackbelt.judo.rdbms.schema.incremental;

/*-
 * #%L
 * Judo :: RDBMS :: Schema :: Maven :: Incremental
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

import com.pivovarit.function.ThrowingSupplier;
import hu.blackbelt.judo.meta.liquibase.databaseChangeLog;
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel;
import hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseNamespaceFixUriHandler;
import hu.blackbelt.judo.meta.rdbms.RdbmsOperationMeta;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsIncrementalTransformation;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.meta.rdbms.support.RdbmsModelResourceSupport;
import hu.blackbelt.judo.tatami.rdbms2liquibase.FileSystemReviewResolver;
import hu.blackbelt.judo.tatami.core.TransformationMode;
import hu.blackbelt.judo.tatami.rdbms2liquibase.Rdbms2LiquibaseIncrementalResult;
import hu.blackbelt.judo.tatami.rdbms2liquibase.ReviewResolver;
import liquibase.resource.ResourceAccessor;
import lombok.Builder;
import lombok.Getter;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.osgi.framework.Version;

import javax.sql.DataSource;
import java.io.*;
import java.math.BigInteger;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import java.util.Optional;

import static com.pivovarit.function.ThrowingSupplier.sneaky;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.LoadArguments.liquibaseLoadArgumentsBuilder;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.SaveArguments.liquibaseSaveArgumentsBuilder;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.buildLiquibaseModel;
import static hu.blackbelt.judo.meta.liquibase.runtime.LiquibaseModel.loadLiquibaseModel;
import static hu.blackbelt.judo.meta.liquibase.util.builder.LiquibaseBuilders.newIncludeBuilder;
import static hu.blackbelt.judo.meta.liquibase.util.builder.LiquibaseBuilders.newdatabaseChangeLogBuilder;
import static hu.blackbelt.judo.meta.rdbms.runtime.CheckRdbmsModelCompatibility.printReport;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsCloneUtil.cloneRdbms;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel.SaveArguments.rdbmsSaveArgumentsBuilder;
import static hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel.buildRdbmsModel;
import static hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor.*;
import static hu.blackbelt.judo.rdbms.schema.incremental.RdbmsIncrementalGenerator.ExecutionPhase.*;
import static hu.blackbelt.judo.rdbms.schema.modelstore.VersionFactory.createVersion;
import static hu.blackbelt.judo.tatami.rdbms2liquibase.Rdbms2LiquibaseIncrementalParameter.rdbms2LiquibaseIncrementalParameter;
import static hu.blackbelt.judo.tatami.rdbms2liquibase.Rdbms2LiquibaseIncrementalTransformation.executeRdbms2LiquibaseIncrementalTransformation;
import static java.lang.String.format;
import static java.util.Optional.ofNullable;
import static org.osgi.framework.Version.parseVersion;

@Getter
@Slf4j
public class RdbmsIncrementalGenerator {

    public enum ExecutionPhase {
        check,
        backup,
        beforeIncremental,
        updateDataBeforeIncremental,
        incremental,
        updateDataAfterIncremental,
        aferIncremental,
        dropBackup;

        public String executionScriptName() {
            return String.format("%02d",ordinal() + 1) + "_" + name();
        }
    }

    final RdbmsModel baseModel;
    final RdbmsModel updatedModel;
    final RdbmsModel incrementalModel;

    final Version baseVersion;
    final Version updatedVersion;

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
    final Map<String, String> backupDataScripts;

    final RdbmsIncrementalExecutionContextParameter parameter;
    final ReviewCollector reviewCollector;

    final Boolean useXmiId;
    final Boolean ignoreReview;
    final TransformationMode transformationMode;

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

        @Builder.Default
        Boolean useXmiId = true;

        @Builder.Default
        Boolean ignoreReview = false;

        /**
         * Engine of the Liquibase generation. {@code ZETA} (Java) is the default; {@code ETL} needs the optional
         * {@code hu.blackbelt.judo.tatami:judo-tatami-rdbms2liquibase-etl} add-on on the classpath.
         * See change: rdbms-incremental-without-epsilon.
         */
        @Builder.Default
        TransformationMode transformationMode = TransformationMode.ZETA;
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
        this.useXmiId = parameter.useXmiId;
        this.ignoreReview = parameter.ignoreReview;
        this.transformationMode = parameter.transformationMode != null ? parameter.transformationMode : TransformationMode.ZETA;

        RdbmsModel baseModelForVersion = cloneRdbms(parameter.baseModel, null, useXmiId);
        RdbmsModel updatedModelForVersion = cloneRdbms(parameter.updatedModel, null, useXmiId);

        baseVersion = createVersion(baseModelForVersion.getVersion());
        Version calculatedUpdatedVersion = createVersion(updatedModelForVersion.getVersion());
        if (parameter.updatedVersion != null && parameter.updatedVersion.trim() != "") {
            calculatedUpdatedVersion = createVersion(parameter.updatedVersion);
        }

        if (baseVersion.equals(calculatedUpdatedVersion)) {
            updatedVersion = new Version(calculatedUpdatedVersion.getMajor(),
                    calculatedUpdatedVersion.getMinor(),
                    calculatedUpdatedVersion.getMicro() + 1,
                    getModelDigest(updatedModelForVersion));
        } else if (baseVersion.compareTo(calculatedUpdatedVersion) > 0)  {
            updatedVersion = new Version(baseVersion.getMajor(),
                    baseVersion.getMinor(),
                    baseVersion.getMicro() + 1,
                    getModelDigest(updatedModelForVersion));
        } else {
            updatedVersion = calculatedUpdatedVersion;
        }

        baseModel = buildRdbmsModel()
                .resourceSet(cloneRdbms(baseModelForVersion, baseVersion.toString(), useXmiId).getResourceSet())
                .build();

        updatedModel = buildRdbmsModel()
                .resourceSet(cloneRdbms(updatedModelForVersion, updatedVersion.toString(), useXmiId).getResourceSet())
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
                Optional.ofNullable(parameter.reviewResolver).orElseGet(sneaky(() ->
                        new FileSystemReviewResolver(
                                getSaveDirectory(Optional.ofNullable(parameter.schemaScripts)
                                        .orElseThrow(() -> new IllegalArgumentException("ReviewResolver or SchemaScripts have to be defined")))))
        ));

        reviewCollector = (ReviewResolverAndCollector) reviewResolver;

        incrementalModel = buildRdbmsModel().build();

        RdbmsIncrementalTransformation.transform(cloneRdbms(baseModel, null, useXmiId),
                cloneRdbms(updatedModel, null, useXmiId),
                incrementalModel,
                dialect,
                Boolean.TRUE.equals(parameter.ignoreReview));

        Rdbms2LiquibaseIncrementalResult result = executeRdbms2LiquibaseIncrementalTransformation(rdbms2LiquibaseIncrementalParameter()
                .incrementalRdbmsModel(incrementalModel)
                .dbCheckupLiquibaseModel(checkModel)
                .dbBackupLiquibaseModel(backupModel)
                .beforeIncrementalLiquibaseModel(beforeIncrementalModel)
                .updateDataBeforeIncrementalLiquibaseModel(updateDataBeforeIncrementalModel)
                .incrementalLiquibaseModel(incrementalLiquibaseModel)
                .updateDataAfterIncrementalLiquibaseModel(updateDataAfterIncrementalModel)
                .afterIncrementalLiquibaseModel(afterIncrementalModel)
                .dbDropBackupLiquibaseModel(dropBackupModel)
                .dialect(dialect)
                .reviewResolver(reviewResolver)
                .transformationMode(this.transformationMode)
        );

        missingSqlScripts = result.getMissingReviewScripts();
        backupDataScripts = result.getBackupDataSqlFiles();

        aggregated = buildLiquibaseModel()
                .name("00_" + baseModel.getName() + "_incremental")
                .version(baseVersion.toString() + "_to_" + updatedVersion.toString())
                .build();

        databaseChangeLog changeLog = newdatabaseChangeLogBuilder()
                .withInclude(newIncludeBuilder()
                        .withFile(getLiquibaseFileName(checkModel, dialect))
                        .build())
                .withInclude(newIncludeBuilder()
                        .withFile(getLiquibaseFileName(backupModel, dialect))
                        .build())
                .withInclude(newIncludeBuilder()
                        .withFile(getLiquibaseFileName(beforeIncrementalModel, dialect))
                        .build())
                .withInclude(newIncludeBuilder()
                        .withFile(getLiquibaseFileName(updateDataBeforeIncrementalModel, dialect))
                        .build())
                .withInclude(newIncludeBuilder()
                        .withFile(getLiquibaseFileName(incrementalLiquibaseModel, dialect))
                        .build())
                .withInclude(newIncludeBuilder()
                        .withFile(getLiquibaseFileName(updateDataAfterIncrementalModel, dialect))
                        .build())
                .withInclude(newIncludeBuilder()
                        .withFile(getLiquibaseFileName(afterIncrementalModel, dialect))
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
        return new File(target, (baseVersion.toString() + "_to_" + updatedVersion.toString())
                .replaceAll("-", "_")
                .replaceAll("\\.", "_"));
    }


    public LiquibaseModel resolve(LiquibaseModel provided, URL providedUrl, ExecutionPhase phase) {
        return ofNullable(provided).orElseGet(ThrowingSupplier.unchecked(() -> {

            if (providedUrl != null) {
                return loadLiquibaseModel(liquibaseLoadArgumentsBuilder()
                        .inputStream(providedUrl.openStream()));
            } else {
                return buildLiquibaseModel().name(phase.executionScriptName()).build();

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
        stream.writeTo(new FileOutputStream(new File(target, getLiquibaseFileName(liquibaseModel, dialect))));
    }

    private ByteArrayOutputStream saveRdbms(RdbmsModel rdbmsModel) throws IOException {
        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        try {
            rdbmsModel.saveRdbmsModel(
                    rdbmsSaveArgumentsBuilder()
                            .outputStream(stream));
        } catch (IOException | RdbmsModel.RdbmsValidationException ex) {
            throw new IOException(format("Model:\n%s\nDiagnostic:\n%s", rdbmsModel.asString(), rdbmsModel.getDiagnosticsAsString()));
        }
        return stream;
    }

    private void saveRdbms(RdbmsModel rdbmsModel, File target) throws IOException {
        ByteArrayOutputStream stream = saveRdbms(rdbmsModel);
        stream.writeTo(new FileOutputStream(new File(target, getRdbmsFileName(rdbmsModel, dialect))));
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

        printReport(rdbmsOperation, sb);
        if (reportBuilder == null && sb.toString().length() > 0) {
            log.error(sb.toString());
        }
        return rdbmsOperation.getIncrementalModel().getTableOperations().size() == 0;
    }

    public void executeIncremental(ResourceAccessor resourceAccessor, DataSource dataSource) throws Exception {

        IncrementalLiquibaseExecutor.executeIncremental(baseModel, updatedModel, resourceAccessor, dataSource, dialect,
                baseVersion, updatedVersion, aggregated, dropBackupModel, useXmiId, ignoreReview, transformationMode);
    }
}
