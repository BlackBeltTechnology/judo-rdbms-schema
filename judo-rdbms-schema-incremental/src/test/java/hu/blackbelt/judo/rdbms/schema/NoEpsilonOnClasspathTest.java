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

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * TP-27: neither Epsilon nor the ETL add-on is on the test classpath of `judo-rdbms-schema-incremental`.
 * See change: rdbms-incremental-without-epsilon.
 */
public class NoEpsilonOnClasspathTest {

    @Test
    void testEpsilonEtlModuleIsAbsent() {
        assertThrows(ClassNotFoundException.class, () -> Class.forName("org.eclipse.epsilon.etl.EtlModule"));
    }

    @Test
    void testEtlAddOnIsAbsent() {
        assertThrows(ClassNotFoundException.class,
                () -> Class.forName("hu.blackbelt.judo.tatami.rdbms2liquibase.etl.Rdbms2LiquibaseIncremental"));
    }
}
