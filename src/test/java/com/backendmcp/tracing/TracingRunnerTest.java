package com.backendmcp.tracing;

import com.backendmcp.platform.BuildResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.jar.Attributes;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import static org.junit.jupiter.api.Assertions.*;

class TracingRunnerTest {

    @TempDir
    Path tempDir;

    @Test
    void testRunnerConstruction() {
        TracingRunner runner = new TracingRunner(
                java.nio.file.Path.of("/tmp/project"),
                java.nio.file.Path.of("/tmp/agent.jar")
        );
        assertNotNull(runner);
    }

    @Test
    void testRunnerConstructionWithFullParams() {
        TracingRunner runner = new TracingRunner(
                java.nio.file.Path.of("/tmp/project"),
                java.nio.file.Path.of("/tmp/agent.jar"),
                java.nio.file.Path.of("/tmp/output.jsonl"),
                java.util.List.of("-Xmx512m"),
                java.util.Map.of("KEY", "value"),
                java.time.Duration.ofMinutes(5)
        );
        assertNotNull(runner);
    }

    @Test
    void builderRequiresFields() {
        TracingRunner.Builder b = new TracingRunner.Builder();
        assertThrows(IllegalStateException.class, b::build);
        b.targetProjectRoot(tempDir).agentJar(tempDir.resolve("a.jar"));
        TracingRunner r = b.outputFile(tempDir.resolve("o.jsonl"))
                .jvmArgs(List.of("-Dk=v"))
                .env(Map.of("A", "B"))
                .timeout(Duration.ofSeconds(5))
                .build();
        assertNotNull(r);
    }

    @Test
    void createAgentJarWritesManifest() throws Exception {
        Path jar = TracingRunner.createAgentJar(tempDir, "com.example.Agent");
        assertTrue(Files.exists(jar));
        try (java.util.jar.JarFile jf = new java.util.jar.JarFile(jar.toFile())) {
            Manifest mf = jf.getManifest();
            assertEquals("1.0", mf.getMainAttributes().getValue(Attributes.Name.MANIFEST_VERSION));
            assertEquals("com.example.Agent", mf.getMainAttributes().getValue("Premain-Class"));
            assertEquals("true", mf.getMainAttributes().getValue("Can-Retransform-Classes"));
            assertEquals("true", mf.getMainAttributes().getValue("Can-Redefine-Classes"));
            assertEquals("true", mf.getMainAttributes().getValue("Can-Set-Native-Method-Prefix"));
        }
    }

    @Test
    void runWithTracingFailsWhenAgentMissing() {
        TracingRunner runner = new TracingRunner(tempDir, tempDir.resolve("missing-agent.jar"));
        BuildResult result = runner.runWithTracing("com.example.Main");
        assertFalse(result.success());
        assertTrue(result.stderr().contains("Agent JAR not found"));
    }

    @Test
    void runWithTracingAndJarFailsWhenFatJarMissing() {
        TracingRunner runner = new TracingRunner(tempDir, tempDir.resolve("agent.jar"));
        BuildResult result = runner.runWithTracingAndJar(tempDir.resolve("missing.jar"));
        assertFalse(result.success());
        assertTrue(result.stderr().contains("Fat JAR not found"));
    }

    @Test
    void runWithTracingFailsWhenNoBuildSystem() throws Exception {
        Path agent = TracingRunner.createAgentJar(tempDir, "com.example.Agent");
        Path project = Files.createDirectory(tempDir.resolve("proj"));
        TracingRunner runner = new TracingRunner(project, agent);
        BuildResult result = runner.runWithTracing("com.example.Main");
        assertFalse(result.success());
        assertTrue(result.stderr().contains("No recognized build system"));
    }

    @Test
    void runWithTracingFailsWhenProjectCannotCompile() throws Exception {
        Path agent = createAgentJarWithClass(tempDir.resolve("agent3.jar"), "com.example.Agent");
        Path project = Files.createDirectory(tempDir.resolve("mvnproj"));
        Files.writeString(project.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version></project>");
        Files.createDirectories(project.resolve("src/main/java"));
        TracingRunner runner = new TracingRunner(project, agent, tempDir.resolve("t.jsonl"), List.of(), Map.of(), Duration.ofSeconds(30));
        BuildResult result = runner.runWithTracing("com.example.Main");
        assertFalse(result.success());
    }

    @Test
    void runWithTracingAndJarExecutesJava() throws Exception {
        Path agent = createAgentJarWithClass(tempDir.resolve("agent.jar"), "com.example.Agent");
        Path fatJar = createHelloJar(tempDir.resolve("hello.jar"), "HelloTracing", 0);
        TracingRunner runner = new TracingRunner(tempDir, agent, tempDir.resolve("out.jsonl"), List.of(), Map.of("X", "1"), Duration.ofSeconds(30));
        BuildResult result = runner.runWithTracingAndJar(fatJar);
        assertTrue(result.success(), "stderr=" + result.stderr() + " stdout=" + result.stdout());
        assertTrue(result.stdout().contains("HelloTracing"));
        assertEquals(0, result.exitCode());
    }

    @Test
    void runWithTracingAndJarCapturesFailure() throws Exception {
        Path agent = createAgentJarWithClass(tempDir.resolve("agent2.jar"), "com.example.Agent");
        Path fatJar = createHelloJar(tempDir.resolve("fail.jar"), "FailTracing", 2);
        TracingRunner runner = new TracingRunner(tempDir, agent);
        BuildResult result = runner.runWithTracingAndJar(fatJar);
        assertFalse(result.success(), "stdout=" + result.stdout() + " stderr=" + result.stderr());
        assertNotEquals(0, result.exitCode());
    }

    private Path createAgentJarWithClass(Path jarPath, String agentClass) throws Exception {
        Path srcDir = tempDir.resolve("agent-src-" + jarPath.getFileName());
        Files.createDirectories(srcDir.resolve("com/example"));
        String code = "package com.example; public class Agent { public static void premain(String args, java.lang.instrument.Instrumentation inst) {} }";
        Path javaFile = srcDir.resolve("com/example/Agent.java");
        Files.writeString(javaFile, code);
        javax.tools.JavaCompiler compiler = javax.tools.ToolProvider.getSystemJavaCompiler();
        assertNotNull(compiler);
        int rc = compiler.run(null, null, null, "-d", srcDir.toString(), javaFile.toString());
        assertEquals(0, rc);
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(new Attributes.Name("Premain-Class"), agentClass);
        manifest.getMainAttributes().put(new Attributes.Name("Can-Retransform-Classes"), "true");
        manifest.getMainAttributes().put(new Attributes.Name("Can-Redefine-Classes"), "true");
        manifest.getMainAttributes().put(new Attributes.Name("Can-Set-Native-Method-Prefix"), "true");
        try (JarOutputStream jos = new JarOutputStream(Files.newOutputStream(jarPath), manifest)) {
            jos.putNextEntry(new java.util.jar.JarEntry("com/example/Agent.class"));
            Files.copy(srcDir.resolve("com/example/Agent.class"), jos);
            jos.closeEntry();
        }
        return jarPath;
    }

    private Path createHelloJar(Path jarPath, String message, int exitCode) throws Exception {
        Path srcDir = tempDir.resolve("src-" + jarPath.getFileName());
        Files.createDirectories(srcDir);
        String code = "public class Main { public static void main(String[] a){ System.out.println(\"" + message + "\"); if(" + exitCode + "!=0){ System.err.println(\"err\"); System.exit(" + exitCode + "); } } }";
        Path javaFile = srcDir.resolve("Main.java");
        Files.writeString(javaFile, code);
        javax.tools.JavaCompiler compiler = javax.tools.ToolProvider.getSystemJavaCompiler();
        assertNotNull(compiler);
        int rc = compiler.run(null, null, null, "-d", srcDir.toString(), javaFile.toString());
        assertEquals(0, rc);
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().put(Attributes.Name.MAIN_CLASS, "Main");
        try (JarOutputStream jos = new JarOutputStream(Files.newOutputStream(jarPath), manifest)) {
            jos.putNextEntry(new java.util.jar.JarEntry("Main.class"));
            Files.copy(srcDir.resolve("Main.class"), jos);
            jos.closeEntry();
        }
        return jarPath;
    }
}
