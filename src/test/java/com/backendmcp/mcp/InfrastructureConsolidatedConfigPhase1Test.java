package com.backendmcp.mcp;
import com.fasterxml.jackson.databind.*; import org.junit.jupiter.api.Test; import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*; import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class InfrastructureConsolidatedConfigPhase1Test {
  @TempDir Path tempDir; ObjectMapper m=new ObjectMapper();
  Path proj(String name) throws Exception {
    Path p=tempDir.resolve(name); Files.createDirectories(p.resolve("src/main/java/com/example"));
    Files.writeString(p.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>"+name+"</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
    Files.writeString(p.resolve("src/main/java/com/example/A.java"),"package com.example; public class A{}");
    Path j=p.resolve("target/site/jacoco"); Files.createDirectories(j);
    Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    return p;
  }
  @Test void configViewAndUnknownAction() throws Exception {
    Path p=proj("p"); Files.writeString(p.resolve("drift-inspector.yaml"),"exclude:\n  paths: []\n");
    InfrastructureConsolidatedConfig cfg=new InfrastructureConsolidatedConfig();
    String view=cfg.config().call(m.writeValueAsString(Map.of("projectRoot",p.toString(),"action","view","multi_module",false,"configFile",p.resolve("drift-inspector.yaml").toString())));
    JsonNode vn=m.readTree(view); assertTrue(vn.get("modules").get(0).has("result")); assertTrue(vn.get("modules").get(0).get("result").asText().contains("exclude"));
    String missing=cfg.config().call(m.writeValueAsString(Map.of("projectRoot",p.toString(),"action","view","multi_module",false,"configFile",p.resolve("nope.yaml").toString())));
    assertTrue(missing.contains("Config file not found"));
    String unknown=cfg.config().call(m.writeValueAsString(Map.of("projectRoot",p.toString(),"action","bogus","multi_module",false)));
    assertTrue(unknown.contains("Unknown action"));
  }
  @Test void cacheActions() throws Exception {
    Path p=proj("c"); Path cacheDir=p.resolve(".drift-cache"); Files.createDirectories(cacheDir);
    InfrastructureConsolidatedConfig cfg=new InfrastructureConsolidatedConfig();
    String stats=cfg.cache().call(m.writeValueAsString(Map.of("cacheDir",cacheDir.toString(),"action","stats")));
    assertNotNull(stats);
    String clear=cfg.cache().call(m.writeValueAsString(Map.of("cacheDir",cacheDir.toString(),"action","clear")));
    assertNotNull(clear);
    String validate=cfg.cache().call(m.writeValueAsString(Map.of("cacheDir",cacheDir.toString(),"action","validate")));
    assertTrue(validate.contains("valid")); assertTrue(validate.contains("cacheDir"));
    String bad=cfg.cache().call(m.writeValueAsString(Map.of("cacheDir",cacheDir.toString(),"action","nope")));
    assertTrue(bad.contains("Unknown action"));
  }
}
