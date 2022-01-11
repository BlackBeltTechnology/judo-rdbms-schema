package hu.blackbelt.judo.rdbms.schema;

import com.vdurmont.semver4j.Semver;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import org.osgi.framework.Version;

import static hu.blackbelt.judo.rdbms.schema.modelstore.VersionFactory.createVersion;
import static org.junit.jupiter.api.Assertions.*;
import static org.osgi.framework.Version.parseVersion;

@ExtendWith(MockitoExtension.class)
@Slf4j
public class SemanticVersionOrderTest {

    @Test
    void testSemver()  {

//        assertEquals(-1, new Version("1.0.0-ver1").compareTo(new Version("1.0.0-ver2")));
//        assertEquals(1, new Version("1.0.0-ver2").compareTo(new Version("1.0.0-ver1")));

        // This is the problem!!!
        assertEquals(1, new Version("1.0.0.ver2").compareTo(new Version("1.0.0.ver1")));
        assertEquals(-1, new Version("1.0.0.ver1").compareTo(new Version("1.0.0.ver2")));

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

    }

}
