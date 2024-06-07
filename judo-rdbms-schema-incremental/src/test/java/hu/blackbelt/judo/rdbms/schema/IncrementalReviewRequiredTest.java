package hu.blackbelt.judo.rdbms.schema;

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

import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.rdbms.schema.incremental.RdbmsCloneUtil;
import hu.blackbelt.judo.rdbms.schema.incremental.RdbmsIncrementalGenerator;
import hu.blackbelt.judo.rdbms.schema.test.fixtures.RdbmsDatasourceByTestCaseExtension;
import hu.blackbelt.judo.rdbms.schema.test.fixtures.RdbmsDatasourceFixture;
import hu.blackbelt.judo.tatami.rdbms2liquibase.FileSystemReviewResolver;
import liquibase.resource.FileSystemResourceAccessor;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.File;
import java.io.FileInputStream;

import static hu.blackbelt.judo.rdbms.schema.incremental.CheckRdbmsModelCompatibility.isRdbmsModelIdentical;
import static hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor.*;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
@ExtendWith(RdbmsDatasourceByTestCaseExtension.class)
@Slf4j
public class IncrementalReviewRequiredTest extends AbstractIncrementalTest {

    public static final String INITIAL_RDBMS = "initial-rdbms_";
    public static final String REVIEWABLE_RDBMS = "reviewable-rdbms_";
    public static final String MODEL = ".model";
    public static final String REVIEW_REQUIRED_NOT_PRESENTED = "review_required_not_presented";
    public static final String REVIEW_REQUIRED_PRESENTED = "review_required_presented";

    @Test
    void testIdentical(final RdbmsDatasourceFixture datasourceFixture) throws Exception {
        RdbmsModel rdbmsModel = loadRdbms(
                new FileInputStream(new File(TARGET_TEST_CLASSES, INITIAL_RDBMS + datasourceFixture.getDialect() + MODEL)));

        RdbmsModel newRdbmsModel = loadRdbms(
                new FileInputStream(new File(TARGET_TEST_CLASSES, REVIEWABLE_RDBMS + datasourceFixture.getDialect() + MODEL)));

        StringBuilder report = new StringBuilder();

        assertFalse(isRdbmsModelIdentical(rdbmsModel,
                newRdbmsModel,
                datasourceFixture.getDialect(),
                report, true));

        log.warn(report.toString());
    }

    @Test
    void testReviewRequiredAndNotPresented(final RdbmsDatasourceFixture datasourceFixture) throws Exception {
        RdbmsModel rdbmsModel = loadRdbms(
                new FileInputStream(new File(TARGET_TEST_CLASSES, INITIAL_RDBMS + datasourceFixture.getDialect() + MODEL)));

        RdbmsModel newRdbmsModel = loadRdbms(
                new FileInputStream(new File(TARGET_TEST_CLASSES, REVIEWABLE_RDBMS + datasourceFixture.getDialect() + MODEL)));

        RdbmsIncrementalGenerator rdbmsIncrementalGenerator =
                RdbmsIncrementalGenerator.createRdbmsIncrementalExecutionContext(RdbmsIncrementalGenerator.RdbmsIncrementalExecutionContextParameter.builder()
                        .baseModel(RdbmsCloneUtil.cloneRdbms(rdbmsModel, null, true))
                        .updatedModel(RdbmsCloneUtil.cloneRdbms(newRdbmsModel, null, true))
                        .schemaScripts(new File(TARGET_TEST_CLASSES))
                        .useXmiId(true)
                        .dialect(datasourceFixture.getDialect())
                );

        File saveDirectory = rdbmsIncrementalGenerator.getSaveDirectory(new File(TARGET_TEST_CLASSES, REVIEW_REQUIRED_NOT_PRESENTED));

        rdbmsIncrementalGenerator.save(saveDirectory);

        assertFalse(rdbmsIncrementalGenerator.isApplyable());
    }

    @Test
    void testReviewRequiredAndPresented(final RdbmsDatasourceFixture datasourceFixture) throws Exception {
        RdbmsModel rdbmsModel = loadRdbms(
                new FileInputStream(new File(TARGET_TEST_CLASSES, INITIAL_RDBMS + datasourceFixture.getDialect() + MODEL)));

        RdbmsModel newRdbmsModel = loadRdbms(
                new FileInputStream(new File(TARGET_TEST_CLASSES, REVIEWABLE_RDBMS + datasourceFixture.getDialect() + MODEL)));

        RdbmsIncrementalGenerator rdbmsIncrementalGenerator =
                RdbmsIncrementalGenerator.createRdbmsIncrementalExecutionContext(RdbmsIncrementalGenerator.RdbmsIncrementalExecutionContextParameter.builder()
                        .baseModel(RdbmsCloneUtil.cloneRdbms(rdbmsModel, null, true))
                        .updatedModel(RdbmsCloneUtil.cloneRdbms(newRdbmsModel, null, true))
                        .schemaScripts(new File(TARGET_TEST_CLASSES))
                        .reviewResolver(new FileSystemReviewResolver(new File(TARGET_TEST_CLASSES, "review")))
                        .dialect(datasourceFixture.getDialect())
                );

        File saveDirectory = rdbmsIncrementalGenerator.getSaveDirectory(new File(TARGET_TEST_CLASSES, REVIEW_REQUIRED_PRESENTED));

        rdbmsIncrementalGenerator.save(saveDirectory);

        assertTrue(rdbmsIncrementalGenerator.isApplyable());

        executeInitState(datasourceFixture, rdbmsModel);

        rdbmsIncrementalGenerator.executeIncremental(
                new FileSystemResourceAccessor(saveDirectory),
                datasourceFixture.getDataSource());

    }


}
