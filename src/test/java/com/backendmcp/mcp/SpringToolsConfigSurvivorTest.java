package com.backendmcp.mcp;
import com.fasterxml.jackson.databind.*; import org.junit.jupiter.api.Test; import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*; import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class SpringToolsConfigSurvivorTest {
  @TempDir Path tempDir; ObjectMapper m=new ObjectMapper();
  Path backend(String name) throws Exception {
    Path p=tempDir.resolve(name); Files.createDirectories(p.resolve("src/main/java/com/example"));
    Files.writeString(p.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>"+name+"</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
    Files.writeString(p.resolve("src/main/java/com/example/C.java"),"package com.example; import org.springframework.web.bind.annotation.*; @RestController @RequestMapping(\"/api\") public class C { @GetMapping(\"/h\") public String h(@RequestParam String n){return n;} }");
    Files.createDirectories(p.resolve("src/main/resources")); Files.writeString(p.resolve("src/main/resources/application.properties"),"server.port=8080\n");
    Path j=p.resolve("target/site/jacoco"); Files.createDirectories(j);
    Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"c\"><class name=\"c/A\" sourcefilename=\"A.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"A.java\"><line nr=\"1\" mi=\"0\" ci=\"1\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    return p;
  }
  @Test void singleModuleShapes() throws Exception {
    Path b=backend("b"); SpringToolsConfig c=new SpringToolsConfig();
    JsonNode beans=m.readTree(c.springFindBeans().call(m.writeValueAsString(Map.of("project_path",b.toString(),"include_dependencies",false,"include_cycles",false,"multi_module",false))));
    assertEquals("b", beans.get("modules").get(0).get("module").asText());
    assertEquals(b.toString(), beans.get("modules").get(0).get("modulePath").asText());
    JsonNode eps=m.readTree(c.springFindEndpoints().call(m.writeValueAsString(Map.of("project_path",b.toString(),"group_by_controller",false,"multi_module",false))));
    assertEquals("b", eps.get("modules").get(0).get("module").asText());
    JsonNode cfg=m.readTree(c.springValidateConfig().call(m.writeValueAsString(Map.of("project_path",b.toString(),"profile","","multi_module",false))));
    assertEquals("b", cfg.get("modules").get(0).get("module").asText());
    assertTrue(cfg.get("modules").get(0).has("errors"));
  }
  @Test void invokeHelperAndToJsonError() throws Exception {
    Path b=backend("h"); String out=SpringToolsConfig.invokeSpringFindBeans(b,false,false,false);
    JsonNode n=m.readTree(out); assertTrue(n.has("modules")); assertEquals("h", n.get("modules").get(0).get("module").asText());
  }
}
