package com.backendmcp.mcp;
import com.fasterxml.jackson.databind.JsonNode; import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test; import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*; import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class InfrastructureConsolidatedConfigDeepTargetedTest {
  @TempDir Path tempDir; ObjectMapper mapper=new ObjectMapper();
  Path backend() throws Exception {
    Path p=tempDir.resolve("b"); Files.createDirectories(p.resolve("src/main/java/com/example"));
    Files.writeString(p.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
    Files.writeString(p.resolve("src/main/java/com/example/App.java"),"package com.example; public class App{}");
    Files.writeString(p.resolve("drift-inspector.yaml"),"backend: {}\n");
    Path j=p.resolve("target/site/jacoco"); Files.createDirectories(j);
    Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    return p;
  }
  @Test void configCacheTrace() throws Exception {
    Path p=backend(); InfrastructureConsolidatedConfig c=new InfrastructureConsolidatedConfig();
    String validate=c.config().call(mapper.writeValueAsString(Map.of("projectRoot",p.toString(),"action","validate","multi_module",false)));
    JsonNode vn=mapper.readTree(validate); assertNotNull(vn);
    String view=c.config().call(mapper.writeValueAsString(Map.of("projectRoot",p.toString(),"action","view","multi_module",false)));
    assertNotNull(mapper.readTree(view));
    String bad=c.config().call(mapper.writeValueAsString(Map.of("projectRoot",p.toString(),"action","nope","multi_module",false)));
    assertNotNull(bad);
    Path cache=tempDir.resolve("cache"); Files.createDirectories(cache);
    String stats=c.cache().call(mapper.writeValueAsString(Map.of("cacheDir",cache.toString(),"action","stats")));
    assertNotNull(stats); assertFalse(stats.isBlank());
    String clear=c.cache().call(mapper.writeValueAsString(Map.of("cacheDir",cache.toString(),"action","clear")));
    assertNotNull(clear); assertFalse(clear.isBlank());
    String valid=c.cache().call(mapper.writeValueAsString(Map.of("cacheDir",cache.toString(),"action","validate")));
    assertNotNull(valid); assertTrue(valid.contains("valid"));
  }
}
