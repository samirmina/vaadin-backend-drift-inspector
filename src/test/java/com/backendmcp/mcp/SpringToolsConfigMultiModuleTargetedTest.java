package com.backendmcp.mcp;
import com.fasterxml.jackson.databind.JsonNode; import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test; import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*; import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class SpringToolsConfigMultiModuleTargetedTest {
  @TempDir Path tempDir; ObjectMapper mapper=new ObjectMapper();
  Path multi() throws Exception {
    Path root=tempDir.resolve("root"); Files.createDirectories(root);
    Files.writeString(root.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>root</artifactId><version>1</version><packaging>pom</packaging><modules><module>backend</module><module>ui</module></modules></project>");
    for (String n: new String[]{"backend","ui"}) {
      Path m=root.resolve(n); Files.createDirectories(m.resolve("src/main/java/com/example"));
      Files.writeString(m.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><parent><groupId>g</groupId><artifactId>root</artifactId><version>1</version></parent><artifactId>"+n+"</artifactId><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
      Files.writeString(m.resolve("src/main/java/com/example/C.java"),"package com.example; import org.springframework.web.bind.annotation.*; import org.springframework.stereotype.Service; @RestController class C { @GetMapping(\"/x\") String x(){return \"x\";} } @Service class S {}");
      Path j=m.resolve("target/site/jacoco"); Files.createDirectories(j);
      Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    }
    Files.createDirectories(root.resolve("backend/src/main/resources"));
    Files.writeString(root.resolve("backend/src/main/resources/application.properties"),"server.port=8080\n");
    return root;
  }
  @Test void multiModulePaths() throws Exception {
    Path root=multi(); SpringToolsConfig c=new SpringToolsConfig();
    JsonNode beans=mapper.readTree(c.springFindBeans().call(mapper.writeValueAsString(Map.of("project_path",root.toString(),"include_dependencies",false,"include_cycles",false,"multi_module",true))));
    assertTrue(beans.get("modules").size() >= 2);
    JsonNode beansSingle=mapper.readTree(c.springFindBeans().call(mapper.writeValueAsString(Map.of("project_path",root.resolve("backend").toString(),"include_dependencies",true,"include_cycles",false,"multi_module",true))));
    assertEquals(1, beansSingle.get("modules").size());

    JsonNode eps=mapper.readTree(c.springFindEndpoints().call(mapper.writeValueAsString(Map.of("project_path",root.toString(),"group_by_controller",true,"multi_module",true))));
    assertTrue(eps.get("modules").size() >= 2);
    JsonNode epsFlat=mapper.readTree(c.springFindEndpoints().call(mapper.writeValueAsString(Map.of("project_path",root.toString(),"group_by_controller",false,"multi_module",true))));
    assertTrue(epsFlat.get("modules").size() >= 2);
    assertTrue(epsFlat.get("modules").get(0).get("endpoints").isArray() || epsFlat.get("modules").get(0).get("endpoints").isObject());

    JsonNode cfg=mapper.readTree(c.springValidateConfig().call(mapper.writeValueAsString(Map.of("project_path",root.toString(),"profile","","multi_module",true))));
    assertTrue(cfg.get("modules").size() >= 2);
    JsonNode cfgSingle=mapper.readTree(c.springValidateConfig().call(mapper.writeValueAsString(Map.of("project_path",root.resolve("backend").toString(),"profile","","multi_module",true))));
    assertEquals(1, cfgSingle.get("modules").size());

    String h=SpringToolsConfig.invokeSpringFindBeans(root,true,false,true);
    JsonNode hn=mapper.readTree(h);
    assertTrue(hn.get("modules").size() >= 2);
    String hSingle=SpringToolsConfig.invokeSpringFindBeans(root.resolve("backend"),true,false,true);
    assertEquals(1, mapper.readTree(hSingle).get("modules").size());
  }
}
