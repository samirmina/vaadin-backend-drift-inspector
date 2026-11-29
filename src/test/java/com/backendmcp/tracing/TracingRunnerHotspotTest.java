package com.backendmcp.tracing;
import com.backendmcp.platform.BuildResult;
import com.backendmcp.platform.BuildSystem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class TracingRunnerHotspotTest {
  @TempDir Path tempDir;
  private Path fakeJava(String script) throws Exception {
    Path bin = tempDir.resolve("bin-" + System.nanoTime());
    Files.createDirectories(bin);
    Path fakeJava = bin.resolve("java");
    Files.writeString(fakeJava, script);
    assertTrue(fakeJava.toFile().setExecutable(true));
    return bin;
  }
  private String pathWith(Path bin) { return bin.toString() + File.pathSeparator; }
  @Test void javaCommandUsesPath() throws Exception {
    Path agent=tempDir.resolve("agent.jar"); Files.writeString(agent,"x");
    Path fat=tempDir.resolve("app.jar"); Files.writeString(fat,"x");
    Path bin=fakeJava("#!/bin/sh\necho ok\nexit 0\n");
    TracingRunner r = new TracingRunner.Builder().targetProjectRoot(tempDir).agentJar(agent)
      .env(Map.of("PATH", pathWith(bin))).timeout(Duration.ofSeconds(5)).build();
    BuildResult res=r.runWithTracingAndJar(fat);
    assertTrue(res.success());
  }
  @Test void missingAgentJar() {
    TracingRunner r = new TracingRunner.Builder().targetProjectRoot(tempDir).agentJar(tempDir.resolve("missing.jar")).build();
    BuildResult res=r.runWithTracing("com.Main");
    assertFalse(res.success());
    assertTrue(res.stderr().contains("Agent JAR not found"));
  }
  @Test void missingFatJar() throws Exception {
    Path agent=tempDir.resolve("agent.jar"); Files.writeString(agent,"x");
    TracingRunner r = new TracingRunner.Builder().targetProjectRoot(tempDir).agentJar(agent).build();
    BuildResult res=r.runWithTracingAndJar(tempDir.resolve("missing.jar"));
    assertFalse(res.success());
    assertTrue(res.stderr().contains("Fat JAR not found"));
  }
  @Test void noBuildSystem() throws Exception {
    Path agent=tempDir.resolve("agent.jar"); Files.writeString(agent,"x");
    TracingRunner r = new TracingRunner.Builder().targetProjectRoot(tempDir).agentJar(agent).build();
    BuildResult res=r.runWithTracing("com.Main");
    assertFalse(res.success());
  }
}
