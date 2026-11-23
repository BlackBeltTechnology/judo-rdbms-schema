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
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.File;
import java.io.FileInputStream;

import static hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor.loadRdbms;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-23: the identical check runs on the default (Java/Zeta) classpath, without Epsilon, for every dialect.
 * See change: rdbms-incremental-without-epsilon.
 */
@Slf4j
public class IncrementalZetaIdenticalTest {

    public static final String TARGET_TEST_CLASSES = "target/test-classes";
    public static final String INITIAL_RDBMS = "initial-rdbms_";
    public static final String MODEL = ".model";
    public static final String ZETA_IDENTICAL = "zeta_identical";

    @ParameterizedTest
    @ValueSource(strings = {"hsqldb", "postgresql"})
    void testIdenticalOnZetaClasspath(final String dialect) throws Exception {
        RdbmsModel base = loadRdbms(new FileInputStream(new File(TARGET_TEST_CLASSES, INITIAL_RDBMS + dialect + MODEL)));
        RdbmsModel updated = loadRdbms(new FileInputStream(new File(TARGET_TEST_CLASSES, INITIAL_RDBMS + dialect + MODEL)));

        RdbmsIncrementalGenerator generator = RdbmsIncrementalGenerator.createRdbmsIncrementalExecutionContext(
                RdbmsIncrementalGenerator.RdbmsIncrementalExecutionContextParameter.builder()
                        .baseModel(RdbmsCloneUtil.cloneRdbms(base, null, true))
                        .updatedModel(RdbmsCloneUtil.cloneRdbms(updated, null, true))
                        .schemaScripts(new File(TARGET_TEST_CLASSES))
                        .useXmiId(true)
                        .transformationMode(TransformationMode.ZETA)
                        .dialect(dialect));

        StringBuilder report = new StringBuilder();
        assertTrue(generator.isIdentical(report), report.toString());
        assertTrue(generator.isApplyable());
        assertEquals(TransformationMode.ZETA, generator.getTransformationMode());

        File saveDirectory = generator.getSaveDirectory(new File(TARGET_TEST_CLASSES, ZETA_IDENTICAL + "_" + dialect));
        generator.save(saveDirectory);
        String[] written = saveDirectory.list();
        assertTrue(written != null && written.length > 0, "the incremental changelog set is written");
    }
}
