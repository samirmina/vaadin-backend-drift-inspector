package com.backendmcp.mcp;
import com.fasterxml.jackson.databind.*; import org.junit.jupiter.api.Test; import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*; import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class PipelineToolsConfigSurvivorTest {
  @TempDir Path tempDir; ObjectMapper m=new ObjectMapper();
  Path backend() throws Exception {
    Path p=tempDir.resolve("b"); Files.createDirectories(p.resolve("src/main/java/com/example"));
    Files.writeString(p.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>b</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
    Files.writeString(p.resolve("src/main/java/com/example/A.java"),"package com.example; import org.springframework.stereotype.*; @Service public class A { private final B b; public A(B b){this.b=b;} public String go(String x){return b.run(x);} }");
    Files.writeString(p.resolve("src/main/java/com/example/B.java"),"package com.example; import org.springframework.stereotype.*; @Repository public class B { public String run(String x){return x;} }");
    Path j=p.resolve("target/site/jacoco"); Files.createDirectories(j);
    Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"c\"><class name=\"c/A\" sourcefilename=\"A.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"A.java\"><line nr=\"1\" mi=\"0\" ci=\"1\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    return p;
  }
  @Test void summariesContainNodesAndStages() throws Exception {
    Path b=backend(); PipelineToolsConfig c=new PipelineToolsConfig();
    String deps=c.analyzeDependencies().call(m.writeValueAsString(Map.of("backendRoot",b.toString(),"multi_module",false)));
    JsonNode dn=m.readTree(deps).get("modules").get(0); String dr=dn.get("result").asText();
    assertTrue(dr.contains("Dependency Analysis Report")); assertTrue(dr.contains("Total Classes:")); assertTrue(dr.contains("Nodes:"));
    String pipe=c.analyzePipeline().call(m.writeValueAsString(Map.of("backendRoot",b.toString(),"multi_module",false)));
    JsonNode pn=m.readTree(pipe).get("modules").get(0); String pr=pn.get("result").asText();
    assertTrue(pr.contains("Pipeline Analysis Report")); assertTrue(pr.contains("Total Stages:")); assertTrue(pr.contains("Pipeline Stages:"));
  }
  @Test void toJsonError() throws Exception {
    PipelineToolsConfig c=new PipelineToolsConfig();
    var method=PipelineToolsConfig.class.getDeclaredMethod("toJson", Object.class); method.setAccessible(true);
    Object bad=new Object(){ public Object self=this; };
    String err=(String)method.invoke(c,bad);
    assertTrue(err.contains("error"));
  }
}
