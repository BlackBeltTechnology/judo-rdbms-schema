package hu.blackbelt.judo.rdbms.schema;

import com.vdurmont.semver4j.Semver;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import static hu.blackbelt.judo.rdbms.schema.modelstore.SemverFactory.createSemver;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
@Slf4j
public class SemanticVersionOrderTest {

    @Test
    void testSemver()  {

        assertEquals(-1, new Semver("1.0.0-ver1").compareTo(new Semver("1.0.0-ver2")));
        assertEquals(1, new Semver("1.0.0-ver2").compareTo(new Semver("1.0.0-ver1")));

        // This is the problem!!!
        assertEquals(-1, new Semver("1.0.0.ver2").compareTo(new Semver("1.0.0.ver1")));
        assertEquals(-1, new Semver("1.0.0.ver1").compareTo(new Semver("1.0.0.ver2")));

        assertEquals(-1, createSemver("1.0.0.ver1").compareTo(createSemver("1.0.0.ver2")));
        assertEquals(1, createSemver("1.0.0.ver2").compareTo(createSemver("1.0.0.ver1")));

        assertEquals(-1, createSemver("1.0.0-ver1").compareTo(createSemver("1.0.0-ver2")));
        assertEquals(1, createSemver("1.0.0-ver2").compareTo(createSemver("1.0.0-ver1")));

    }

}
