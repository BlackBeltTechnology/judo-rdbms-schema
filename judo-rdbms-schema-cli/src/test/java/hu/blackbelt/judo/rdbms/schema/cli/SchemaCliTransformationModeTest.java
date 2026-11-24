package hu.blackbelt.judo.rdbms.schema.cli;

/*-
 * #%L
 * Judo :: RDBMS :: Schema :: Maven :: CLI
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

import com.lexicalscope.jewel.cli.CliFactory;
import hu.blackbelt.judo.tatami.core.TransformationMode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The `transformationMode` option of the CLI: listed in the help, default ZETA, ETL opt-in.
 * See change: rdbms-incremental-without-epsilon.
 */
public class SchemaCliTransformationModeTest {

    @Test
    void testHelpListsTheOption() {
        for (Class<?> parameters : new Class<?>[]{GenerateParameters.class, ExecuteParameters.class, ApplyParameters.class}) {
            assertTrue(CliFactory.createCli(parameters).getHelpMessage().contains("transformationMode"), parameters.getSimpleName());
        }
    }

    @Test
    void testDefaultIsZeta() {
        GenerateParameters parameters = CliFactory.parseArguments(GenerateParameters.class,
                "--modelName", "m", "--baseModelFile", "base.model", "--baseModelVersion", "1.0.0",
                "--updateModelFile", "update.model", "--updateModelVersion", "1.0.1", "--outputDirectory", "target", "--reviewScriptDirectory", "target");
        assertEquals("ZETA", parameters.transformationMode());
        assertEquals(TransformationMode.ZETA, SchemaCli.parseTransformationMode(parameters.transformationMode()));
        assertEquals(TransformationMode.ZETA, SchemaCli.parseTransformationMode(null));
    }

    @Test
    void testEtlIsOptIn() {
        assertEquals(TransformationMode.ETL, SchemaCli.parseTransformationMode("etl"));
        assertEquals(TransformationMode.ETL, SchemaCli.parseTransformationMode(" ETL "));
    }

    @Test
    void testUnknownModeIsRejected() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> SchemaCli.parseTransformationMode("epsilon"));
        assertTrue(e.getMessage().contains("epsilon"));
        assertTrue(e.getMessage().contains("expected one of"));
    }
}
