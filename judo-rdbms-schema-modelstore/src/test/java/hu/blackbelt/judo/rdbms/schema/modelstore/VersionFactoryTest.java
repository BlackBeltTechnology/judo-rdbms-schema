package hu.blackbelt.judo.rdbms.schema;

/*-
 * #%L
 * Judo :: RDBMS :: Schema :: Maven :: Store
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

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.osgi.framework.Version;

import static hu.blackbelt.judo.rdbms.schema.modelstore.VersionFactory.createVersion;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

@ExtendWith(MockitoExtension.class)
@Slf4j
public class VersionFactoryTest {

    @Test
    void testVersionParseAndCompare()  {

        assertEquals(new Version(1, 0, 0, "ver1"), createVersion("1.0.0.ver1"));
        assertEquals(new Version(1, 0, 0, "ver1"), createVersion("1.0.0-ver1"));
        assertEquals(new Version(1, 0, 0, "ver1"), createVersion("1.0-ver1"));
        assertEquals(new Version(1, 0, 0, "ver1"), createVersion("1-ver1"));

        assertEquals(1, new Version("1.0.0.ver2").compareTo(new Version("1.0.0.ver1")));
        assertEquals(-1, new Version("1.0.0.ver1").compareTo(new Version("1.0.0.ver2")));

        assertEquals(-1, createVersion("1.0.0.ver1").compareTo(createVersion("1.0.0.ver2")));

        assertEquals(-1, createVersion("1.0.0.ver1").compareTo(createVersion("1.0.0.ver2")));
        assertEquals(1, createVersion("1.0.0.ver2").compareTo(createVersion("1.0.0.ver1")));
        assertEquals(-1, createVersion("1.0.0-ver1").compareTo(createVersion("1.0.0-ver2")));
        assertEquals(1, createVersion("1.0.0-ver2").compareTo(createVersion("1.0.0-ver1")));

        assertEquals(-1, createVersion("1.0.ver1").compareTo(createVersion("1.0.ver2")));
        assertEquals(1, createVersion("1.0.ver2").compareTo(createVersion("1.0.ver1")));
        assertEquals(-1, createVersion("1.0-ver1").compareTo(createVersion("1.0-ver2")));
        assertEquals(1, createVersion("1.0-ver2").compareTo(createVersion("1.0-ver1")));

        assertEquals(-1, createVersion("1.ver1").compareTo(createVersion("1.ver2")));
        assertEquals(1, createVersion("1.ver2").compareTo(createVersion("1.ver1")));
        assertEquals(-1, createVersion("1-ver1").compareTo(createVersion("1-ver2")));
        assertEquals(1, createVersion("1-ver2").compareTo(createVersion("1-ver1")));

        /* NOT SUPPORTED YET
        assertEquals("1.0.0.rc1.1", createVersion("1.0.0-rc1.1"));
        assertEquals(-1, createVersion("1.0.0-rc1.1").compareTo(createVersion("1.0.0-rc2.1")));
        assertEquals(-1, createVersion("1.0.0-rc1.1").compareTo(createVersion("1.0.0-rc1.2")));
        */
        assertEquals("1.0.0.rc1-1", createVersion("1.0.0-rc1-1").toString());

    }

}
