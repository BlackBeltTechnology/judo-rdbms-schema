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

import hu.blackbelt.judo.meta.rdbms.RdbmsValueField;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsCloneUtil;
import hu.blackbelt.judo.meta.rdbms.runtime.RdbmsModel;
import hu.blackbelt.judo.rdbms.schema.incremental.RdbmsIncrementalGenerator;
import hu.blackbelt.judo.rdbms.schema.test.fixtures.RdbmsDatasourceByTestCaseExtension;
import hu.blackbelt.judo.rdbms.schema.test.fixtures.RdbmsDatasourceFixture;
import hu.blackbelt.judo.tatami.core.TransformationMode;
import hu.blackbelt.judo.tatami.rdbms2liquibase.FileSystemReviewResolver;
import liquibase.resource.FileSystemResourceAccessor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.common.notify.Notifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor.loadRdbms;
import static org.junit.jupiter.api.Assertions.*;

/**
 * TP-25: review-required handling with the Java/Zeta engine. The `reviewable` model needs the review script of
 * `C_MANDATORY` (present in the review directory); the test additionally makes `C_TOPIC` mandatory, whose script is
 * missing. See change: rdbms-incremental-without-epsilon.
 */
@ExtendWith(MockitoExtension.class)
@ExtendWith(RdbmsDatasourceByTestCaseExtension.class)
@Slf4j
public class IncrementalZetaReviewRequiredTest extends AbstractIncrementalTest {

    public static final String INITIAL_RDBMS = "initial-rdbms_";
    public static final String REVIEWABLE_RDBMS = "reviewable-rdbms_";
    public static final String MODEL = ".model";
    public static final String ZETA_REVIEW = "zeta_review_required";
    public static final String TOPIC_UUID = "TestUpdateAction.Contract#topic";

    @Test
    void testPresentScriptIncludedAndMissingScriptReported(final RdbmsDatasourceFixture datasourceFixture) throws Exception {
        final String dialect = datasourceFixture.getDialect();
        RdbmsModel rdbmsModel = loadRdbms(new FileInputStream(new File(TARGET_TEST_CLASSES, INITIAL_RDBMS + dialect + MODEL)));
        RdbmsModel newRdbmsModel = loadRdbms(new FileInputStream(new File(TARGET_TEST_CLASSES, REVIEWABLE_RDBMS + dialect + MODEL)));
        makeTopicMandatory(newRdbmsModel);

        RdbmsIncrementalGenerator generator = RdbmsIncrementalGenerator.createRdbmsIncrementalExecutionContext(
                RdbmsIncrementalGenerator.RdbmsIncrementalExecutionContextParameter.builder()
                        .baseModel(RdbmsCloneUtil.cloneRdbms(rdbmsModel, null, true))
                        .updatedModel(RdbmsCloneUtil.cloneRdbms(newRdbmsModel, null, true))
                        .schemaScripts(new File(TARGET_TEST_CLASSES))
                        .reviewResolver(new FileSystemReviewResolver(new File(TARGET_TEST_CLASSES, "review")))
                        .useXmiId(true)
                        .transformationMode(TransformationMode.ZETA)
                        .dialect(dialect));

        // the missing script is reported, the present one is not
        assertEquals(1, generator.getMissingSqlScripts().size(), generator.getMissingSqlScripts().toString());
        String missing = generator.getMissingSqlScripts().keySet().iterator().next();
        assertTrue(missing.toLowerCase().contains("c_topic"), missing);
        assertFalse(generator.isApplyable());

        // the present script is part of the generated data-update phase
        File saveDirectory = generator.getSaveDirectory(new File(TARGET_TEST_CLASSES, ZETA_REVIEW));
        generator.save(saveDirectory);
        String saved;
        try (Stream<java.nio.file.Path> files = Files.walk(saveDirectory.toPath())) {
            saved = files.filter(Files::isRegularFile)
                    .map(f -> {
                        try {
                            return new String(Files.readAllBytes(f), StandardCharsets.UTF_8);
                        } catch (java.io.IOException e) {
                            throw new IllegalStateException(e);
                        }
                    })
                    .collect(Collectors.joining("\n"));
        }
        assertTrue(saved.contains("UPDATE T_TESTUPDATEACTION_CONTRACT SET C_MANDATORY = 'Value!'"),
                "the present review script is included in the generated changelog set");
    }

    private static void makeTopicMandatory(RdbmsModel model) {
        boolean changed = false;
        java.util.Iterator<Notifier> it = model.getResourceSet().getAllContents();
        while (it.hasNext()) {
            Notifier object = it.next();
            if (object instanceof RdbmsValueField && TOPIC_UUID.equals(((RdbmsValueField) object).getUuid())) {
                ((RdbmsValueField) object).setMandatory(true);
                changed = true;
            }
        }
        assertTrue(changed, "the topic field exists in the reviewable model");
    }
}
