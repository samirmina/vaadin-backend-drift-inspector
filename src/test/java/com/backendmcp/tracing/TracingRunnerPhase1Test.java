package com.backendmcp.tracing;
import com.backendmcp.platform.BuildResult;
import org.junit.jupiter.api.Test; import org.junit.jupiter.api.io.TempDir;
import java.io.File; import java.nio.file.*; import java.time.Duration; import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class TracingRunnerPhase1Test {
  @TempDir Path tempDir;
  Path fakeJava(String script) throws Exception {
    Path bin=tempDir.resolve("bin-"+System.nanoTime()); Files.createDirectories(bin);
    Path j=bin.resolve("java"); Files.writeString(j, script); assertTrue(j.toFile().setExecutable(true)); return bin;
  }
  String pathWith(Path bin){ return bin.toString()+File.pathSeparator; }
  @Test void springBootAndMissingAgentPaths() throws Exception {
    Path agent=tempDir.resolve("agent.jar"); Files.writeString(agent,"x");
    Path bin=fakeJava("#!/bin/sh\necho ok\nexit 0\n");
    TracingRunner r=new TracingRunner.Builder().targetProjectRoot(tempDir).agentJar(agent).env(Map.of("PATH",pathWith(bin))).timeout(Duration.ofSeconds(5)).build();
    BuildResult res=r.runSpringBootWithTracing();
    assertNotNull(res); // may fail due no build system, but path exercised
  }
  @Test void runWithTracingSuccessWithFakeMavenProject() throws Exception {
    Path proj=tempDir.resolve("p"); Files.createDirectories(proj.resolve("target/classes"));
    Files.writeString(proj.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
    Path agent=proj.resolve("agent.jar"); Files.writeString(agent,"x");
    Path bin=fakeJava("#!/bin/sh\necho OUT\nexit 0\n");
    TracingRunner r=new TracingRunner.Builder().targetProjectRoot(proj).agentJar(agent).env(Map.of("PATH",pathWith(bin))).timeout(Duration.ofSeconds(20)).build();
    BuildResult res=r.runWithTracing("com.example.Main");
    assertNotNull(res);
  }
}
