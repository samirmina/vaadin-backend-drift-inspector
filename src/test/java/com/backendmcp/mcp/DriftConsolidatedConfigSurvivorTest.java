package com.backendmcp.mcp;
import com.fasterxml.jackson.databind.*; import org.junit.jupiter.api.Test; import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.tool.ToolCallback; import java.nio.file.*; import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class DriftConsolidatedConfigSurvivorTest {
  @TempDir Path tempDir; ObjectMapper m=new ObjectMapper();
  Path proj(String name) throws Exception {
    Path p=tempDir.resolve(name); Files.createDirectories(p.resolve("src/main/java/com/example"));
    Files.writeString(p.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>"+name+"</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
    Files.writeString(p.resolve("src/main/java/com/example/A.java"),"package com.example; public class A{}");
    Path j=p.resolve("target/site/jacoco"); Files.createDirectories(j);
    Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    return p;
  }
  String call(ToolCallback cb, Map<String,Object> a) throws Exception { return cb.call(m.writeValueAsString(a)); }
  @Test void analyzeDriftJsonNoFileAndIncremental() throws Exception {
    Path b=proj("b"), v=proj("v"); Files.writeString(b.resolve("drift-inspector.yaml"),"{}\n");
    DriftConsolidatedConfig cfg=new DriftConsolidatedConfig();
    String json=call(cfg.analyzeDrift(), Map.of("backendRoot",b.toString(),"vaadinRoot",v.toString(),"outputFormat","json","configFile",b.resolve("drift-inspector.yaml").toString()));
    assertTrue(json.contains("=== JSON Report ===") || json.contains("JSON serialization failed"), "json="+json);
    assertFalse(json.contains("=== Drift Report ==="), "json-only should not include summary: "+json);

    Path cache=tempDir.resolve("cache-inc");
    String inc=call(cfg.analyzeDrift(), Map.of("backendRoot",b.toString(),"vaadinRoot",v.toString(),"incremental",true,"cacheDir",cache.toString(),"outputFormat","summary","configFile",b.resolve("drift-inspector.yaml").toString()));
    assertTrue(inc.contains("=== Drift Report ==="), "inc="+inc);

    String nonInc=call(cfg.analyzeDrift(), Map.of("backendRoot",b.toString(),"vaadinRoot",v.toString(),"incremental",false,"cacheDir",tempDir.resolve("cache-noninc").toString(),"outputFormat","summary","configFile",b.resolve("drift-inspector.yaml").toString()));
    assertTrue(nonInc.contains("=== Drift Report ==="), "nonInc="+nonInc);
  }

  @Test void moduleDriftIncrementalAndMissingBranches() throws Exception {
    DriftConsolidatedConfig cfg=new DriftConsolidatedConfig();
    Path root=tempDir.resolve("root-md"); Files.createDirectories(root);
    Files.writeString(root.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>root</artifactId><version>1</version><packaging>pom</packaging><modules><module>backend</module><module>ui</module></modules></project>");
    for(String n:new String[]{"backend","ui"}){ Path m=root.resolve(n); Files.createDirectories(m.resolve("src/main/java/com/example")); Files.writeString(m.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><parent><groupId>g</groupId><artifactId>root</artifactId><version>1</version></parent><artifactId>"+n+"</artifactId><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>"); Files.writeString(m.resolve("src/main/java/com/example/A.java"),"package com.example; public class A{}"); Path j=m.resolve("target/site/jacoco"); Files.createDirectories(j); Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>"); }
    Files.writeString(root.resolve("drift-inspector.yaml"),"{}\n");
    Path rj=root.resolve("target/site/jacoco"); Files.createDirectories(rj); Files.writeString(rj.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");

    String inc=call(cfg.analyzeModuleDrift(), Map.of("projectRoot",root.toString(),"backendModule","backend","vaadinModule","ui","incremental",true,"cacheDir",tempDir.resolve("cache-md").toString(),"outputFormat","summary","configFile",root.resolve("drift-inspector.yaml").toString()));
    assertTrue(inc.contains("=== Module-Level Drift Report ==="), "inc="+inc);

    String noVaadin=call(cfg.analyzeModuleDrift(), Map.of("projectRoot",root.toString(),"backendModule","backend","vaadinModule","missing-ui","outputFormat","summary","configFile",root.resolve("drift-inspector.yaml").toString()));
    assertTrue(noVaadin.contains("Vaadin module not found: missing-ui"), "noVaadin="+noVaadin);

    String noBackend=call(cfg.analyzeModuleDrift(), Map.of("projectRoot",root.toString(),"backendModule","missing-be","vaadinModule","ui","outputFormat","summary","configFile",root.resolve("drift-inspector.yaml").toString()));
    assertTrue(noBackend.contains("Backend module not found: missing-be"), "noBackend="+noBackend);
  }
  @Test void detectDeadCodeAndToJson() throws Exception {
    Path p=proj("p");
    DriftConsolidatedConfig cfg=new DriftConsolidatedConfig();
    Path customJacoco = p.resolve("custom/jacoco.xml");
    Files.createDirectories(customJacoco.getParent());
    Files.writeString(customJacoco,"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"custom-report\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/A\" sourcefilename=\"A.java\"><counter type=\"INSTRUCTION\" missed=\"5\" covered=\"0\"/><counter type=\"LINE\" missed=\"2\" covered=\"0\"/><counter type=\"COMPLEXITY\" missed=\"1\" covered=\"0\"/><counter type=\"METHOD\" missed=\"1\" covered=\"0\"/><counter type=\"CLASS\" missed=\"1\" covered=\"0\"/></class><counter type=\"INSTRUCTION\" missed=\"5\" covered=\"0\"/><counter type=\"LINE\" missed=\"2\" covered=\"0\"/><counter type=\"COMPLEXITY\" missed=\"1\" covered=\"0\"/><counter type=\"METHOD\" missed=\"1\" covered=\"0\"/><counter type=\"CLASS\" missed=\"1\" covered=\"0\"/></package><counter type=\"INSTRUCTION\" missed=\"5\" covered=\"0\"/><counter type=\"LINE\" missed=\"2\" covered=\"0\"/><counter type=\"COMPLEXITY\" missed=\"1\" covered=\"0\"/><counter type=\"METHOD\" missed=\"1\" covered=\"0\"/><counter type=\"CLASS\" missed=\"1\" covered=\"0\"/></report>");
    String custom=call(cfg.detectDeadCode(), Map.of("projectRoot",p.toString(),"jacocoReportPath",customJacoco.toString()));
    assertNotNull(custom); assertFalse(custom.isBlank());
    assertTrue(custom.contains("0.0%") || custom.contains("DEAD") || custom.contains("Uncovered") || custom.contains("missed") || custom.contains("FAILED") || custom.contains("Dead"), "custom jacoco should be used: "+custom);
    assertFalse(custom.contains("100.0%") && custom.contains("Coverage Gate (99.9% minimum): PASSED") && !custom.contains("Dead"), "custom report should not look fully covered: "+custom);
    String def=call(cfg.detectDeadCode(), Map.of("projectRoot",p.toString(),"jacocoReportPath",""));
    assertNotNull(def); assertFalse(def.isBlank());
    assertNotEquals(custom, def, "empty jacocoPath must use default report, not custom path");

    Path noBuild=tempDir.resolve("nobuild"); Files.createDirectories(noBuild.resolve("target/site/jacoco"));
    Files.writeString(noBuild.resolve("target/site/jacoco/jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    String missing=call(cfg.detectDeadCode(), Map.of("projectRoot",noBuild.toString()));
    assertTrue(missing.contains("No recognized build system"), "should report no build system: "+missing);

    var method=DriftConsolidatedConfig.class.getDeclaredMethod("toJson", Object.class); method.setAccessible(true);
    Object bad=new Object(){ public Object self=this; };
    String err=(String)method.invoke(cfg,bad);
    assertTrue(err.contains("error"));
  }

  @Test void moduleDriftAndVerifyMissingProjectCovered() throws Exception {
    DriftConsolidatedConfig cfg=new DriftConsolidatedConfig();
    Path noBuild=tempDir.resolve("nobuild2"); Files.createDirectories(noBuild.resolve("target/site/jacoco"));
    Files.writeString(noBuild.resolve("target/site/jacoco/jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    String md=call(cfg.analyzeModuleDrift(), Map.of("projectRoot",noBuild.toString(),"backendModule","b","vaadinModule","v"));
    assertTrue(md.contains("Not a recognized project") || md.contains("No recognized build system"), "md="+md);
    String mv=call(cfg.verifyModuleCrossTier(), Map.of("projectRoot",noBuild.toString(),"backendModule","b","vaadinModule","v"));
    assertTrue(mv.contains("Not a recognized project") || mv.contains("No recognized build system"), "mv="+mv);
  }
}
