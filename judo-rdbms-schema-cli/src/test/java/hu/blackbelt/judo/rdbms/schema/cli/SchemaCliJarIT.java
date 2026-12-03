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

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Packaging smoke test for the executable (self-contained) CLI JAR.
 * <p>
 * Runs against the JAR produced by the {@code package} phase, never against the Maven test
 * classpath, so a dependency that is resolved transitively by Maven but not embedded into the
 * JAR (maven-bundle-plugin {@code Embed-Dependency} inlines direct dependencies only) fails the
 * build. Regression guard for JNG-6456 ({@code NoClassDefFoundError: TransformationMode}).
 */
public class SchemaCliJarIT {

    private static final String MODEL_NAME = "TestUpdateAction";

    private static File jar;

    @BeforeAll
    static void locateJar() {
        String path = System.getProperty("schemaCli.jar");
        assertNotNull(path, "System property schemaCli.jar is not set (run via maven-failsafe-plugin)");
        jar = new File(path);
        assertTrue(jar.isFile(), "Executable CLI JAR not found: " + jar);
    }

    /**
     * Loads and links the classes the CLI reaches at runtime from the JAR alone. The parent is the
     * platform class loader, so nothing leaks in from the test classpath.
     */
    @ParameterizedTest
    @ValueSource(strings = {
            "hu.blackbelt.judo.rdbms.schema.cli.SchemaCli",
            "hu.blackbelt.judo.tatami.core.TransformationMode",
            "hu.blackbelt.judo.rdbms.schema.incremental.IncrementalLiquibaseExecutor",
            "hu.blackbelt.judo.rdbms.schema.incremental.RdbmsIncrementalGenerator",
            "hu.blackbelt.judo.tatami.rdbms2liquibase.Rdbms2LiquibaseIncrementalTransformation",
            "hu.blackbelt.judo.tatami.rdbms2liquibase.zeta.Rdbms2LiquibaseZetaTransformation",
            "hu.blackbelt.judo.zeta.transformation.core.TransformationTrace",
            "hu.blackbelt.judo.tatami.core.ZetaTraceLoader",
            "ch.qos.logback.classic.spi.LogbackServiceProvider",
            "ch.qos.logback.core.Appender"
    })
    void testClassIsEmbedded(String className) throws Exception {
        try (URLClassLoader loader = new URLClassLoader(new URL[]{jar.toURI().toURL()},
                ClassLoader.getPlatformClassLoader())) {
            Class<?> clazz = Class.forName(className, false, loader);
            // Resolves every type in the method signatures, like the JVM does on first use.
            assertDoesNotThrow(clazz::getDeclaredMethods, className);
            assertDoesNotThrow(clazz::getDeclaredFields, className);
        }
    }

    @Test
    void testGenerateRunsFromExecutableJar(@TempDir Path work) throws Exception {
        File models = new File("target/test-classes/models").getAbsoluteFile();
        Path output = work.resolve("incremental");
        Path review = Files.createDirectories(work.resolve("review"));

        Result result = runJar(work,
                "generate",
                "--modelName", MODEL_NAME,
                "--baseModelFile", new File(models, MODEL_NAME + "-rdbms_1.0.0_hsqldb.model").getAbsolutePath(),
                "--baseModelVersion", "1.0.0",
                "--updateModelFile", new File(models, MODEL_NAME + "-rdbms_1.0.1_hsqldb.model").getAbsolutePath(),
                "--updateModelVersion", "1.0.1",
                "--outputDirectory", output.toString(),
                "--reviewScriptDirectory", review.toString(),
                "--dbType", "hsqldb");

        assertFalse(result.output.contains("NoClassDefFoundError"), result.output);
        assertFalse(result.output.contains("ClassNotFoundException"), result.output);
        assertFalse(result.output.contains("No SLF4J providers were found"), result.output);
        assertEquals(0, result.exitCode, result.output);

        try (Stream<Path> files = Files.walk(output)) {
            assertTrue(files.anyMatch(p -> p.getFileName().toString().endsWith("_hsqldb.changeset.xml")),
                    "No changeset generated into " + output + "\n" + result.output);
        }
    }

    private static Result runJar(Path work, String... args) throws IOException, InterruptedException {
        List<String> command = new ArrayList<>();
        command.add(new File(System.getProperty("java.home"), "bin/java").getAbsolutePath());
        command.add("-jar");
        command.add(jar.getAbsolutePath());
        command.addAll(List.of(args));

        Path log = work.resolve("cli.log");
        Process process = new ProcessBuilder(command)
                .directory(work.toFile())
                .redirectErrorStream(true)
                .redirectOutput(log.toFile())
                .start();
        assertTrue(process.waitFor(5, TimeUnit.MINUTES), "CLI did not finish in time");
        return new Result(process.exitValue(), Files.readString(log, StandardCharsets.UTF_8));
    }

    private record Result(int exitCode, String output) {
    }
}
