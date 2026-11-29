package com.backendmcp.mcp;
import com.fasterxml.jackson.databind.*; import org.junit.jupiter.api.Test; import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*; import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class DataFlowToolsConfigSurvivorTest {
  @TempDir Path tempDir; ObjectMapper m=new ObjectMapper();
  Path proj(String name) throws Exception {
    Path p=tempDir.resolve(name); Files.createDirectories(p.resolve("src/main/java/com/example"));
    Files.writeString(p.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>"+name+"</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
    Files.writeString(p.resolve("src/main/java/com/example/A.java"),"package com.example; import org.springframework.web.bind.annotation.*; @RestController public class A { @GetMapping(\"/x\") public String x(){return \"x\";} }");
    Path j=p.resolve("target/site/jacoco"); Files.createDirectories(j);
    Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"c\"><class name=\"c/A\" sourcefilename=\"A.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"A.java\"><line nr=\"1\" mi=\"0\" ci=\"1\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    return p;
  }
  @Test void singleModuleSummary() throws Exception {
    Path b=proj("b"); Path v=proj("v"); Files.writeString(b.resolve("drift-inspector.yaml"),"exclude:\n  paths: []\n");
    DataFlowToolsConfig c=new DataFlowToolsConfig();
    String out=c.analyzeDataflow().call(m.writeValueAsString(Map.of("backendRoot",b.toString(),"vaadinRoot",v.toString(),"multi_module",false,"configFile",b.resolve("drift-inspector.yaml").toString())));
    JsonNode n=m.readTree(out).get("modules").get(0);
    assertEquals("b", n.get("module").asText());
    String r=n.get("result").asText();
    assertTrue(r.contains("Data Flow Analysis Report")); assertTrue(r.contains("Total traces:")); assertTrue(r.contains("Critical:"));
  }
  @Test void toJsonError() throws Exception {
    DataFlowToolsConfig c=new DataFlowToolsConfig();
    var method=DataFlowToolsConfig.class.getDeclaredMethod("toJson", Object.class); method.setAccessible(true);
    Object bad=new Object(){ public Object self=this; };
    String err=(String)method.invoke(c,bad);
    assertTrue(err.contains("error"));
  }
}
