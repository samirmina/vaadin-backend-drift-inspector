package com.backendmcp.mcp;
import com.fasterxml.jackson.databind.*; import org.junit.jupiter.api.Test; import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.tool.ToolCallback; import java.nio.file.*; import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class InfrastructureConsolidatedConfigPhase1bTest {
  @TempDir Path tempDir; ObjectMapper m=new ObjectMapper();
  Path module(Path root, String name) throws Exception {
    Path mod=root.resolve(name); Files.createDirectories(mod.resolve("src/main/java/com/example"));
    Files.writeString(mod.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><parent><groupId>g</groupId><artifactId>root</artifactId><version>1</version></parent><artifactId>"+name+"</artifactId><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
    Files.writeString(mod.resolve("src/main/java/com/example/A.java"),"package com.example; public class A{}");
    Path j=mod.resolve("target/site/jacoco"); Files.createDirectories(j);
    Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    return mod;
  }
  Path multi() throws Exception {
    Path root=tempDir.resolve("mm"); Files.createDirectories(root);
    Files.writeString(root.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>root</artifactId><version>1</version><packaging>pom</packaging><modules><module>backend</module><module>ui</module></modules></project>");
    module(root,"backend"); module(root,"ui");
    Files.writeString(root.resolve("drift-inspector.yaml"),"exclude:\n  paths: []\n");
    Path rootJacoco = root.resolve("target/site/jacoco"); Files.createDirectories(rootJacoco);
    Files.writeString(rootJacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    return root;
  }
  String call(ToolCallback cb, Map<String,Object> a) throws Exception { return cb.call(m.writeValueAsString(a)); }

  @Test void traceTargetErrors() throws Exception {
    Path p=tempDir.resolve("p"); Files.createDirectories(p); Files.writeString(p.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version></project>");
    InfrastructureConsolidatedConfig cfg=new InfrastructureConsolidatedConfig();
    String badTarget=call(cfg.trace(), Map.of("target","bogus","agentJar",p.resolve("a.jar").toString(),"projectRoot",p.toString(),"mainClass","A","fatJar",p.resolve("f.jar").toString()));
    assertTrue(badTarget.toLowerCase().contains("unknown") || badTarget.toLowerCase().contains("error") || badTarget.toLowerCase().contains("agent"));
    String missingJar=call(cfg.trace(), Map.of("target","jar","agentJar",p.resolve("agent.jar").toString(),"fatJar",p.resolve("missing.jar").toString()));
    assertNotNull(missingJar);
  }

  @Test void buildAndTestUnknownPhaseAndMultiModule() throws Exception {
    Path root=multi(); InfrastructureConsolidatedConfig cfg=new InfrastructureConsolidatedConfig();
    String bad=call(cfg.buildAndTest(), Map.of("projectRoot",root.toString(),"phase","bogus","multi_module",true));
    JsonNode n=m.readTree(bad); assertTrue(n.has("modules"), bad); 
    assertTrue(bad.toLowerCase().contains("unknown") || bad.toLowerCase().contains("error") || bad.contains("bogus"), bad);
    String compile=call(cfg.buildAndTest(), Map.of("projectRoot",root.toString(),"phase","compile","multi_module",false,"cleanFirst",true));
    assertNotNull(compile);
  }

  @Test void platformMultiModuleAndNotMulti() throws Exception {
    Path root=multi(); InfrastructureConsolidatedConfig cfg=new InfrastructureConsolidatedConfig();
    String out=call(cfg.platform(), Map.of("backendRoot",root.toString(),"vaadinRoot",root.toString(),"multi_module",true,"configFile",root.resolve("drift-inspector.yaml").toString(),"timeoutMinutes",1));
    JsonNode n=m.readTree(out); assertTrue(n.has("modules"), out); assertFalse(n.get("modules").isEmpty(), out);
    String single=call(cfg.platform(), Map.of("backendRoot",root.resolve("backend").toString(),"vaadinRoot","","multi_module",false,"configFile",root.resolve("drift-inspector.yaml").toString(),"timeoutMinutes",1));
    JsonNode s=m.readTree(single); assertTrue(s.has("modules"), single);
  }
}
