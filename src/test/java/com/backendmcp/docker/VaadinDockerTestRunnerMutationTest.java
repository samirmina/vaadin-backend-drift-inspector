package com.backendmcp.docker;

import com.backendmcp.platform.BuildSystem;
import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class VaadinDockerTestRunnerMutationTest {
    @TempDir Path tempDir;

    private TargetProject project() {
        return new TargetProject(tempDir, BuildSystem.MAVEN, "p", "1.0.0", List.of(), Map.of(), List.of());
    }

    static class FakeProcess extends Process {
        private final int exit;
        private final InputStream in;
        FakeProcess(int exit, String output) { this.exit = exit; this.in = new ByteArrayInputStream(output.getBytes()); }
        @Override public OutputStream getOutputStream() { return OutputStream.nullOutputStream(); }
        @Override public InputStream getInputStream() { return in; }
        @Override public InputStream getErrorStream() { return new ByteArrayInputStream(new byte[0]); }
        @Override public int waitFor() { return exit; }
        @Override public boolean waitFor(long t, java.util.concurrent.TimeUnit u) { return true; }
        @Override public int exitValue() { return exit; }
        @Override public void destroy() {}
        @Override public Process destroyForcibly() { return this; }
        @Override public boolean isAlive() { return false; }
    }

    static class ScriptedRunner extends VaadinDockerTestRunner {
        final Deque<Process> procs = new ArrayDeque<>();
        int started;
        ScriptedRunner(TargetProject p) { super(p); }
        void add(Process p) { procs.addLast(p); }
        @Override protected Process startProcess(ProcessBuilder pb) throws IOException {
            started++;
            if (procs.isEmpty()) throw new IOException("no scripted process");
            return procs.removeFirst();
        }
    }

    @Test
    void constructorStoresProject() throws Exception {
        TargetProject p = project();
        VaadinDockerTestRunner r = new VaadinDockerTestRunner(p);
        var f = VaadinDockerTestRunner.class.getDeclaredField("project");
        f.setAccessible(true);
        assertSame(p, f.get(r));
    }

    @Test
    void startEnvironmentMissingComposeFileReturnsFalse() throws Exception {
        ScriptedRunner r = new ScriptedRunner(project());
        assertFalse(r.startEnvironment());
        assertEquals(0, r.started);
    }

    @Test
    void startEnvironmentBuildFailureReturnsFalse() throws Exception {
        Files.createDirectories(tempDir.resolve("docker"));
        Files.writeString(tempDir.resolve("docker/docker-compose.test.yml"), "services: {}");
        ScriptedRunner r = new ScriptedRunner(project());
        r.add(new FakeProcess(1, "build failed"));
        assertFalse(r.startEnvironment());
        assertEquals(1, r.started);
    }

    @Test
    void startEnvironmentUpFailureReturnsFalse() throws Exception {
        Files.createDirectories(tempDir.resolve("docker"));
        Files.writeString(tempDir.resolve("docker/docker-compose.test.yml"), "services: {}");
        ScriptedRunner r = new ScriptedRunner(project());
        r.add(new FakeProcess(0, "built"));
        r.add(new FakeProcess(2, "up failed"));
        assertFalse(r.startEnvironment());
        assertEquals(2, r.started);
    }

    @Test
    void startEnvironmentSuccessReturnsTrue() throws Exception {
        Files.createDirectories(tempDir.resolve("docker"));
        Files.writeString(tempDir.resolve("docker/docker-compose.test.yml"), "services: {}");
        ScriptedRunner r = new ScriptedRunner(project());
        r.add(new FakeProcess(0, "built"));
        r.add(new FakeProcess(0, "up"));
        assertTrue(r.startEnvironment());
        assertEquals(2, r.started);
    }

    @Test
    void checkServiceHealthUsesExitCode() throws Exception {
        VaadinDockerTestRunner r = new VaadinDockerTestRunner(project()) {
            @Override protected Process startProcess(ProcessBuilder pb) {
                List<String> cmd = pb.command();
                if (cmd.contains("postgres")) return new FakeProcess(0, "ok");
                return new FakeProcess(1, "bad");
            }
        };
        var m = VaadinDockerTestRunner.class.getDeclaredMethod("checkServiceHealth");
        m.setAccessible(true);
        @SuppressWarnings("unchecked") Map<String, Boolean> health = (Map<String, Boolean>) m.invoke(r);
        assertEquals(2, health.size());
        assertEquals(Boolean.TRUE, health.get("postgres"));
        assertEquals(Boolean.FALSE, health.get("spring-boot-app"));
    }

    @Test
    void waitForHealthyReturnsFalseOnTimeout() throws Exception {
        VaadinDockerTestRunner bad = new VaadinDockerTestRunner(project()) {
            @Override protected Process startProcess(ProcessBuilder pb) { return new FakeProcess(1, "no"); }
        };
        assertFalse(bad.waitForHealthy(Duration.ofMillis(1)));
    }

    @Test
    void waitForHealthyReturnsTrueWhenAllHealthy() throws Exception {
        ScriptedRunner good = new ScriptedRunner(project()) {
            @Override protected Process startProcess(ProcessBuilder pb) { return new FakeProcess(0, "healthy"); }
        };
        assertTrue(good.waitForHealthy(Duration.ofSeconds(2)));
    }

    @Test
    void runVaadinTestsCapturesOutputAndExitCode() throws Exception {
        ScriptedRunner r = new ScriptedRunner(project());
        r.add(new FakeProcess(0, "ok\nline"));
        VaadinDockerTestRunner.TestRunResult res = r.runVaadinTests();
        assertTrue(res.success());
        assertEquals(0, res.exitCode());
        assertNotNull(res.logs());
    }

    @Test
    void stopEnvironmentInvokesDownWhenComposeProcessAlive() throws Exception {
        class Alive extends FakeProcess {
            boolean destroyed;
            Alive() { super(0, ""); }
            @Override public boolean isAlive() { return !destroyed; }
            @Override public void destroy() { destroyed = true; }
        }
        List<List<String>> cmds = new ArrayList<>();
        VaadinDockerTestRunner r = new VaadinDockerTestRunner(project()) {
            @Override protected Process startProcess(ProcessBuilder pb) {
                cmds.add(new ArrayList<>(pb.command()));
                return new FakeProcess(0, "down");
            }
        };
        var f = VaadinDockerTestRunner.class.getDeclaredField("composeProcess");
        f.setAccessible(true);
        f.set(r, new Alive());
        r.stopEnvironment();
        assertEquals(1, cmds.size());
        assertTrue(cmds.get(0).contains("down"));
        assertTrue(cmds.get(0).contains("-v"));
    }

    @Test
    void runAllTestsSuccess() throws Exception {
        Files.createDirectories(tempDir.resolve("docker"));
        Files.writeString(tempDir.resolve("docker/docker-compose.test.yml"), "services: {}");
        ScriptedRunner r = new ScriptedRunner(project()) {
            @Override protected Process startProcess(ProcessBuilder pb) {
                started++;
                List<String> cmd = pb.command();
                if (cmd.contains("run")) return new FakeProcess(0, "tests passed");
                if (cmd.contains("ps")) return new FakeProcess(0, "healthy");
                if (cmd.contains("down")) return new FakeProcess(0, "down");
                return new FakeProcess(0, "ok");
            }
        };
        VaadinDockerTestRunner.FullTestResult res = r.runAllTests();
        assertTrue(res.success());
        assertEquals("All tests passed", res.message());
        assertNotNull(res.logs());
        assertFalse(res.duration().isNegative());
    }
}
