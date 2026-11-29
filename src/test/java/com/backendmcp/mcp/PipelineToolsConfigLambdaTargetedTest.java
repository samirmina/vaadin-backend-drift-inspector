package com.backendmcp.mcp;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test; import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*; import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class PipelineToolsConfigLambdaTargetedTest {
  @TempDir Path tempDir; ObjectMapper mapper=new ObjectMapper();
  Path backend() throws Exception {
    Path p=tempDir.resolve("b"); Files.createDirectories(p.resolve("src/main/java/com/example"));
    Files.writeString(p.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
    Files.writeString(p.resolve("src/main/java/com/example/A.java"),"package com.example; public class A { private B b; public void m(){ b.n(); } } class B { void n(){} }");
    Path j=p.resolve("target/site/jacoco"); Files.createDirectories(j);
    Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    return p;
  }
  @Test void multiModuleDiscovery() throws Exception {
    Path parent = tempDir.resolve("parent"); Files.createDirectories(parent);
    Files.writeString(parent.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>parent</artifactId><version>1</version><packaging>pom</packaging><modules><module>m1</module></modules></project>");
    Path m1 = parent.resolve("m1"); Files.createDirectories(m1.resolve("src/main/java/com/example"));
    Files.writeString(m1.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><parent><groupId>g</groupId><artifactId>parent</artifactId><version>1</version></parent><artifactId>m1</artifactId><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
    Files.writeString(m1.resolve("src/main/java/com/example/A.java"),"package com.example; public class A{}");
    Path j=m1.resolve("target/site/jacoco"); Files.createDirectories(j);
    Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    Path pj=parent.resolve("target/site/jacoco"); Files.createDirectories(pj);
    Files.writeString(pj.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    PipelineToolsConfig c=new PipelineToolsConfig();
    String dep=c.analyzeDependencies().call(mapper.writeValueAsString(Map.of("backendRoot",parent.toString(),"multi_module",true)));
    assertTrue(dep.contains("\"modules\""), dep);
    assertTrue(dep.contains("\"module\" : \"m1\"") || dep.contains("\"module\":\"m1\""), dep);
    String pip=c.analyzePipeline().call(mapper.writeValueAsString(Map.of("backendRoot",parent.toString(),"multi_module",true)));
    assertTrue(pip.contains("\"modules\""), pip);
    assertTrue(pip.contains("\"module\" : \"m1\"") || pip.contains("\"module\":\"m1\""), pip);
    // multi_module false on discovered parent should analyze single root only
    String depSingle=c.analyzeDependencies().call(mapper.writeValueAsString(Map.of("backendRoot",parent.toString(),"multi_module",false)));
    assertTrue(depSingle.contains("\"module\" : \"parent\"") || depSingle.contains("\"module\":\"parent\""), depSingle);
    assertFalse(depSingle.contains("\"module\" : \"m1\"") || depSingle.contains("\"module\":\"m1\""), depSingle);
    String pipSingle=c.analyzePipeline().call(mapper.writeValueAsString(Map.of("backendRoot",parent.toString(),"multi_module",false)));
    assertTrue(pipSingle.contains("\"module\" : \"parent\"") || pipSingle.contains("\"module\":\"parent\""), pipSingle);
    assertFalse(pipSingle.contains("\"module\" : \"m1\"") || pipSingle.contains("\"module\":\"m1\""), pipSingle);
  }

  @Test void pipelineAndDeps() throws Exception {
    Path p=backend(); PipelineToolsConfig c=new PipelineToolsConfig();
    String dep=c.analyzeDependencies().call(mapper.writeValueAsString(Map.of("backendRoot",p.toString(),"multi_module",false)));
    assertNotNull(dep); assertTrue(dep.contains("modules"));
    String pip=c.analyzePipeline().call(mapper.writeValueAsString(Map.of("backendRoot",p.toString(),"multi_module",false)));
    assertNotNull(pip); assertTrue(pip.contains("modules"));
    // error/edge path
    String bad=c.analyzeDependencies().call(mapper.writeValueAsString(Map.of("backendRoot",tempDir.resolve("missing").toString(),"multi_module",false)));
    assertNotNull(bad);
  }
}
