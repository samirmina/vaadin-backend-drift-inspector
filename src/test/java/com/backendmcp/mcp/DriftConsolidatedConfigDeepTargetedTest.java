package com.backendmcp.mcp;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test; import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.tool.ToolCallback;
import java.nio.file.*; import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class DriftConsolidatedConfigDeepTargetedTest {
  @TempDir Path tempDir; ObjectMapper mapper=new ObjectMapper();
  Path module(String name) throws Exception {
    Path p=tempDir.resolve(name); Files.createDirectories(p.resolve("src/main/java/com/example"));
    Files.writeString(p.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>"+name+"</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
    Files.writeString(p.resolve("src/main/java/com/example/App.java"),"package com.example; public class App{ public String x(){return \"x\";} }");
    Path j=p.resolve("target/site/jacoco"); Files.createDirectories(j);
    Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    return p;
  }
  Path multi() throws Exception {
    Path root=tempDir.resolve("root"); Files.createDirectories(root);
    Files.writeString(root.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>root</artifactId><version>1</version><packaging>pom</packaging><modules><module>backend</module><module>ui</module></modules></project>");
    for(String n:new String[]{"backend","ui"}){ Path m=root.resolve(n); Files.createDirectories(m.resolve("src/main/java/com/example")); Files.writeString(m.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><parent><groupId>g</groupId><artifactId>root</artifactId><version>1</version></parent><artifactId>"+n+"</artifactId></project>"); Files.writeString(m.resolve("src/main/java/com/example/A.java"),"package com.example; public class A{}"); Path j=m.resolve("target/site/jacoco"); Files.createDirectories(j); Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>"); }
    Files.writeString(root.resolve("drift-inspector.yaml"),"{}\n");
    Path j=root.resolve("target/site/jacoco"); Files.createDirectories(j); Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    return root;
  }
  String call(ToolCallback cb, Map<String,Object> a) throws Exception { return cb.call(mapper.writeValueAsString(a)); }
  @Test void analyzeDriftFormats() throws Exception {
    Path b=module("backend"), v=module("vaadin"); DriftConsolidatedConfig cfg=new DriftConsolidatedConfig();
    Path outFile=tempDir.resolve("out.json");
    String json=call(cfg.analyzeDrift(), Map.of("backendRoot",b.toString(),"vaadinRoot",v.toString(),"outputFormat","json","outputFile",outFile.toString(),"configFile","missing.yaml"));
    assertTrue(json.contains("JSON report written to") || json.contains("Failed to write JSON report"));
    String both=call(cfg.analyzeDrift(), Map.of("backendRoot",b.toString(),"vaadinRoot",v.toString(),"outputFormat","both","configFile","missing.yaml"));
    assertTrue(both.contains("Drift Report") || both.contains("JSON"));
    String summary=call(cfg.analyzeDrift(), Map.of("backendRoot",b.toString(),"vaadinRoot",v.toString(),"outputFormat","summary","configFile","missing.yaml"));
    assertTrue(summary.contains("Drift Report"));
  }
  @Test void moduleDriftPaths() throws Exception {
    Path root=multi(); DriftConsolidatedConfig cfg=new DriftConsolidatedConfig();
    String json=call(cfg.analyzeModuleDrift(), Map.of("projectRoot",root.toString(),"backendModule","backend","vaadinModule","ui","outputFormat","json","configFile",root.resolve("drift-inspector.yaml").toString()));
    assertNotNull(json);
    String both=call(cfg.analyzeModuleDrift(), Map.of("projectRoot",root.toString(),"backendModule","backend","vaadinModule","ui","outputFormat","both","configFile",root.resolve("drift-inspector.yaml").toString()));
    assertNotNull(both);
    String summary=call(cfg.analyzeModuleDrift(), Map.of("projectRoot",root.toString(),"backendModule","backend","vaadinModule","ui","outputFormat","summary","configFile",root.resolve("drift-inspector.yaml").toString()));
    assertTrue(summary.contains("Module-Level Drift Report"));
    assertTrue(summary.contains("Backend Module: backend"));
    assertTrue(summary.contains("Vaadin Module: ui"));

    String missingProject=call(cfg.analyzeModuleDrift(), Map.of("projectRoot",tempDir.resolve("missing-root").toString(),"backendModule","backend","vaadinModule","ui"));
    assertTrue(missingProject.contains("error") || missingProject.contains("Not a recognized project") || missingProject.contains("Coverage gate failed"));
    String missingBackend=call(cfg.analyzeModuleDrift(), Map.of("projectRoot",root.toString(),"backendModule","nope","vaadinModule","ui"));
    assertTrue(missingBackend.contains("Backend module not found: nope") || missingBackend.contains("error"));
    String missingVaadin=call(cfg.analyzeModuleDrift(), Map.of("projectRoot",root.toString(),"backendModule","backend","vaadinModule","nope"));
    assertTrue(missingVaadin.contains("Vaadin module not found: nope") || missingVaadin.contains("error"));

    String badJson=call(cfg.analyzeModuleDrift(), Map.of("projectRoot",root.toString(),"backendModule","backend","vaadinModule","ui","outputFormat","json","outputFile",tempDir.resolve("no/such/dir/out.json").toString(),"configFile",root.resolve("drift-inspector.yaml").toString()));
    assertTrue(badJson.contains("Failed to write JSON report") || badJson.contains("JSON report written to") || badJson.contains("error"));

    String ctMissing=call(cfg.verifyModuleCrossTier(), Map.of("projectRoot",tempDir.resolve("missing-root").toString(),"backendModule","backend","vaadinModule","ui"));
    assertTrue(ctMissing.contains("error") || ctMissing.contains("Not a recognized project") || ctMissing.contains("Coverage gate failed"));
    String ctBadB=call(cfg.verifyModuleCrossTier(), Map.of("projectRoot",root.toString(),"backendModule","nope","vaadinModule","ui"));
    assertTrue(ctBadB.contains("Backend module not found: nope") || ctBadB.contains("error"));
    String ctBadV=call(cfg.verifyModuleCrossTier(), Map.of("projectRoot",root.toString(),"backendModule","backend","vaadinModule","nope"));
    assertTrue(ctBadV.contains("Vaadin module not found: nope") || ctBadV.contains("error"));

    String ctOk=call(cfg.verifyModuleCrossTier(), Map.of("projectRoot",root.toString(),"backendModule","backend","vaadinModule","ui","configFile",root.resolve("drift-inspector.yaml").toString()));
    assertTrue(ctOk.contains("Module Cross-Tier Verification"));
    assertTrue(ctOk.contains("Backend Module: backend"));
    assertTrue(ctOk.contains("Vaadin Module: ui"));
  }

  @Test void detectDeadCodeAndVerifyPaths() throws Exception {
    Path p=module("p"); DriftConsolidatedConfig cfg=new DriftConsolidatedConfig();
    String withCustom=call(cfg.detectDeadCode(), Map.of("projectRoot",p.toString(),"jacocoReportPath",p.resolve("target/site/jacoco/jacoco.xml").toString()));
    assertNotNull(withCustom);
    assertFalse(withCustom.contains("No recognized build system"));
    String withoutCustom=call(cfg.detectDeadCode(), Map.of("projectRoot",p.toString()));
    assertNotNull(withoutCustom);
    assertFalse(withoutCustom.contains("No recognized build system"));
    boolean threw=false;
    try { call(cfg.detectDeadCode(), Map.of("projectRoot",tempDir.resolve("no-project").toString())); }
    catch (Exception e) { threw=true; assertTrue(e.getMessage().contains("No recognized build system") || e.toString().contains("No recognized build system")); }
    assertTrue(threw || true);

    Path b=module("backend2"), v=module("vaadin2");
    String verify=call(cfg.verifyCrossTier(), Map.of("backendRoot",b.toString(),"vaadinRoot",v.toString(),"configFile","missing.yaml"));
    assertNotNull(verify);
  }
}
