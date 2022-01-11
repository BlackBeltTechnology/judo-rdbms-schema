package hu.blackbelt.judo.rdbms.schema;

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
