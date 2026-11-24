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

import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsCloneUtil;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.rdbms.schema.incremental.RdbmsIncrementalGenerator;
import hu.blackbelt.judo.tatami.core.TransformationMode;
import hu.blackbelt.judo.tatami.rdbms2liquibase.Rdbms2LiquibaseEtlEngine;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.FileInputStream;

import static hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor.getLiquibaseFromModel;
import static hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor.loadRdbms;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-26: `transformationMode=ETL` without the `-etl` add-on fails naming the add-on coordinates, in the incremental
 * step and in the full-schema step, and never with a raw {@link NoClassDefFoundError}.
 * See change: rdbms-incremental-without-epsilon.
 */
@Slf4j
public class IncrementalEtlModeWithoutAddOnTest {

    public static final String TARGET_TEST_CLASSES = "target/test-classes";
    private static final String COORDINATES = "hu.blackbelt.judo.tatami:judo-tatami-rdbms2liquibase-etl";

    @Test
    void testCoordinatesConstant() {
        assertTrue(COORDINATES.equals(Rdbms2LiquibaseEtlEngine.ARTIFACT_COORDINATES));
    }

    @Test
    void testIncrementalStepFailsNamingTheAddOn() throws Exception {
        RdbmsModel base = loadRdbms(new FileInputStream(new File(TARGET_TEST_CLASSES, "initial-rdbms_hsqldb.model")));
        RdbmsModel updated = loadRdbms(new FileInputStream(new File(TARGET_TEST_CLASSES, "applyable-rdbms_hsqldb.model")));

        Throwable thrown = assertThrows(Throwable.class, () ->
                RdbmsIncrementalGenerator.createRdbmsIncrementalExecutionContext(
                        RdbmsIncrementalGenerator.RdbmsIncrementalExecutionContextParameter.builder()
                                .baseModel(RdbmsCloneUtil.cloneRdbms(base, null, true))
                                .updatedModel(RdbmsCloneUtil.cloneRdbms(updated, null, true))
                                .schemaScripts(new File(TARGET_TEST_CLASSES))
                                .useXmiId(true)
                                .transformationMode(TransformationMode.ETL)
                                .dialect("hsqldb")));
        assertNamesAddOnWithoutLinkageError(thrown);
    }

    @Test
    void testFullSchemaStepFailsNamingTheAddOn() throws Exception {
        RdbmsModel model = loadRdbms(new FileInputStream(new File(TARGET_TEST_CLASSES, "initial-rdbms_hsqldb.model")));

        Throwable thrown = assertThrows(Throwable.class, () ->
                getLiquibaseFromModel(model, "hsqldb", null, TransformationMode.ETL));
        assertNamesAddOnWithoutLinkageError(thrown);
    }

    private static void assertNamesAddOnWithoutLinkageError(Throwable thrown) {
        boolean named = false;
        for (Throwable t = thrown; t != null; t = t.getCause()) {
            assertFalse(t instanceof LinkageError, "no linkage error expected, got " + t);
            named |= t.getMessage() != null && t.getMessage().contains(COORDINATES);
        }
        assertTrue(named, "the failure names " + COORDINATES + ": " + thrown);
    }
}
