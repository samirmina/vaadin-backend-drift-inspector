package com.backendmcp.mcp;
import com.fasterxml.jackson.databind.JsonNode; import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test; import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*; import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class SpringToolsConfigDeepTargetedTest {
  @TempDir Path tempDir; ObjectMapper mapper=new ObjectMapper();
  Path backend() throws Exception {
    Path p=tempDir.resolve("backend"); Files.createDirectories(p.resolve("src/main/java/com/example"));
    Files.writeString(p.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
    Files.writeString(p.resolve("src/main/java/com/example/MyController.java"),
      "package com.example;\nimport org.springframework.web.bind.annotation.*;\n@RestController\n@RequestMapping(\"/api\")\npublic class MyController {\n  @GetMapping(\"/hello\") public String hello(@RequestParam String name){return name;}\n  @PostMapping(\"/save\") public String save(@RequestBody String body){return body;}\n}\n");
    Files.writeString(p.resolve("src/main/java/com/example/MyService.java"),
      "package com.example;\nimport org.springframework.stereotype.Service;\n@Service\npublic class MyService {}\n");
    Files.createDirectories(p.resolve("src/main/resources")); Files.writeString(p.resolve("src/main/resources/application.properties"),"server.port=8080\nunknown.prop=x\n");
    Path j=p.resolve("target/site/jacoco"); Files.createDirectories(j);
    Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    return p;
  }
  Path vaadin() throws Exception {
    Path p=tempDir.resolve("vaadin"); Files.createDirectories(p.resolve("src/main/java/com/example"));
    Files.writeString(p.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>v</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
    Files.writeString(p.resolve("src/main/java/com/example/MainView.java"),"package com.example; import com.vaadin.flow.router.Route; import com.vaadin.flow.component.orderedlayout.VerticalLayout; @Route(\"main\") public class MainView extends VerticalLayout {}");
    Path j=p.resolve("target/site/jacoco"); Files.createDirectories(j);
    Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/MainView\" sourcefilename=\"MainView.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"MainView.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    return p;
  }
  @Test void beansEndpointsConfigPaths() throws Exception {
    Path b=backend(); SpringToolsConfig c=new SpringToolsConfig();
    String beans=c.springFindBeans().call(mapper.writeValueAsString(Map.of("project_path",b.toString(),"include_dependencies",true,"include_cycles",true,"multi_module",false)));
    JsonNode bn=mapper.readTree(beans); assertTrue(bn.has("modules")); assertFalse(bn.get("modules").isEmpty());
    JsonNode bmod=bn.get("modules").get(0);
    assertTrue(bmod.get("beans").isArray());
    assertTrue(bmod.get("endpoints").isArray());
    assertFalse(bmod.get("endpoints").isEmpty(), "endpoints should be discovered");

    String eps=c.springFindEndpoints().call(mapper.writeValueAsString(Map.of("project_path",b.toString(),"group_by_controller",true,"multi_module",false)));
    JsonNode en=mapper.readTree(eps); assertTrue(en.get("modules").get(0).has("endpoints"));
    JsonNode grouped=en.get("modules").get(0).get("endpoints");
    assertTrue(grouped.isObject());
    assertFalse(grouped.isEmpty(), "grouped endpoints must not be empty");
    assertTrue(grouped.size() >= 1);
    grouped.fields().forEachRemaining(e -> {
      assertFalse(e.getKey().isBlank());
      assertTrue(e.getValue().isArray());
      assertFalse(e.getValue().isEmpty());
      JsonNode first=e.getValue().get(0);
      assertTrue(first.has("method"));
      assertTrue(first.has("httpMethod"));
      assertTrue(first.has("path"));
      assertTrue(first.has("returnType"));
      assertTrue(first.has("params"));
      assertTrue(first.has("serviceCalled"));
    });

    String eps2=c.springFindEndpoints().call(mapper.writeValueAsString(Map.of("project_path",b.toString(),"group_by_controller",false,"multi_module",false)));
    JsonNode flat=mapper.readTree(eps2).get("modules").get(0).get("endpoints");
    assertTrue(flat.isArray());
    assertFalse(flat.isEmpty());

    // multi_module true on single project should still work
    String eps3=c.springFindEndpoints().call(mapper.writeValueAsString(Map.of("project_path",b.toString(),"group_by_controller",true,"multi_module",true)));
    assertFalse(mapper.readTree(eps3).get("modules").get(0).get("endpoints").isEmpty());

    String cfg=c.springValidateConfig().call(mapper.writeValueAsString(Map.of("project_path",b.toString(),"profile","","multi_module",false)));
    JsonNode cn=mapper.readTree(cfg); assertTrue(cn.get("modules").get(0).has("valid"));
  }
  @Test void vaadinRoutesAndHelper() throws Exception {
    Path b=backend(); Path v=vaadin(); SpringToolsConfig c=new SpringToolsConfig();
    String out=c.springAnalyzeVaadinRoutes().call(mapper.writeValueAsString(Map.of("project_path",v.toString(),"backend_path",b.toString(),"multi_module",false)));
    JsonNode n=mapper.readTree(out); assertTrue(n.has("vaadinViews")); assertTrue(n.has("mappings"));
    assertTrue(n.has("backendModules"));
    assertTrue(n.get("backendModules").isArray());
    assertFalse(n.get("backendModules").isEmpty());
    assertTrue(n.get("totalBackendEndpoints").asInt() >= 1);
    JsonNode mappings=n.get("mappings");
    assertTrue(mappings.isArray());
    assertFalse(mappings.isEmpty());
    JsonNode firstMapping=mappings.get(0);
    assertTrue(firstMapping.has("view"));
    assertTrue(firstMapping.has("route"));
    assertTrue(firstMapping.has("injectedServices"));
    assertTrue(firstMapping.has("hasBackendEndpoint"));
    assertTrue(firstMapping.get("hasBackendEndpoint").isBoolean());

    // multi_module=true should also discover backend modules and include endpoint totals
    String outMulti=c.springAnalyzeVaadinRoutes().call(mapper.writeValueAsString(Map.of("project_path",v.toString(),"backend_path",b.toString(),"multi_module",true)));
    JsonNode nm=mapper.readTree(outMulti);
    assertTrue(nm.get("backendModules").isArray());
    assertFalse(nm.get("backendModules").isEmpty());
    assertTrue(nm.get("totalBackendEndpoints").asInt() >= 1);
    assertEquals(nm.get("backendModules").get(0).get("endpoints").asInt(), nm.get("totalBackendEndpoints").asInt());
    assertTrue(nm.get("mappings").isArray());

    // multi_module=false with discoverable project should NOT take multi-module branch
    String outSingle=c.springAnalyzeVaadinRoutes().call(mapper.writeValueAsString(Map.of("project_path",v.toString(),"backend_path",b.toString(),"multi_module",false)));
    JsonNode ns=mapper.readTree(outSingle);
    assertEquals(1, ns.get("backendModules").size());
    assertEquals(ns.get("totalBackendEndpoints").asInt(), ns.get("backendModules").get(0).get("endpoints").asInt());

    // multi_module=true but backend path with no discoverable target project falls back to single
    Path plain=tempDir.resolve("plain-backend");
    Files.createDirectories(plain.resolve("src/main/java/com/example"));
    Files.writeString(plain.resolve("src/main/java/com/example/C.java"),"package com.example; import org.springframework.web.bind.annotation.*; @RestController class C { @GetMapping(\"/x\") String x(){return \"x\";} }");
    Path plainJacoco=plain.resolve("target/site/jacoco"); Files.createDirectories(plainJacoco);
    Files.writeString(plainJacoco.resolve("jacoco.xml"), Files.readString(b.resolve("target/site/jacoco/jacoco.xml")));
    String outPlain=c.springAnalyzeVaadinRoutes().call(mapper.writeValueAsString(Map.of("project_path",v.toString(),"backend_path",plain.toString(),"multi_module",true)));
    JsonNode np=mapper.readTree(outPlain);
    assertTrue(np.get("backendModules").isArray());
    assertFalse(np.get("backendModules").isEmpty());

    String h=SpringToolsConfig.invokeSpringFindBeans(b,true,false,false);
    JsonNode hm=mapper.readTree(h);
    assertTrue(hm.has("modules"));
    assertTrue(hm.get("modules").isArray());
    assertFalse(hm.get("modules").isEmpty());
    JsonNode mod=hm.get("modules").get(0);
    assertTrue(mod.has("beans"));
    assertTrue(mod.has("endpoints"));
  }

  @Test void endpointGroupingAndErrorBranches() throws Exception {
    Path b=backend(); SpringToolsConfig c=new SpringToolsConfig();
    // multi_module true + group_by_controller false exercises lambda$springFindEndpoints$1 negated conditional
    String epsFlatMulti=c.springFindEndpoints().call(mapper.writeValueAsString(Map.of("project_path",b.toString(),"group_by_controller",false,"multi_module",true)));
    JsonNode flatMulti=mapper.readTree(epsFlatMulti).get("modules").get(0).get("endpoints");
    assertTrue(flatMulti.isArray());
    assertFalse(flatMulti.isEmpty());

    // grouped params must contain name/type/annotation (kills EmptyObjectReturnValsMutator in lambda$groupEndpointsByController$4)
    String epsGrouped=c.springFindEndpoints().call(mapper.writeValueAsString(Map.of("project_path",b.toString(),"group_by_controller",true,"multi_module",false)));
    JsonNode grouped=mapper.readTree(epsGrouped).get("modules").get(0).get("endpoints");
    boolean sawParam=false;
    for (var it=grouped.fields(); it.hasNext();) {
      JsonNode arr=it.next().getValue();
      for (JsonNode ep: arr) {
        JsonNode params=ep.get("params");
        assertTrue(params.isArray());
        for (JsonNode pnode: params) {
          assertTrue(pnode.has("name"));
          assertTrue(pnode.has("type"));
          assertTrue(pnode.has("annotation"));
          assertFalse(pnode.get("name").asText().isBlank());
          sawParam=true;
        }
      }
    }
    assertTrue(sawParam, "expected at least one endpoint parameter");

    // invokeSpringFindBeans should return JSON object even on broken/missing project paths
    String bad=SpringToolsConfig.invokeSpringFindBeans(tempDir.resolve("missing-project"), true, false, false);
    JsonNode badNode=mapper.readTree(bad);
    assertNotNull(badNode);
    assertTrue(badNode.isObject());

    Path broken=tempDir.resolve("broken"); Files.createDirectories(broken.resolve("src/main/java"));
    Files.writeString(broken.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>b</artifactId><version>1</version></project>");
    Files.writeString(broken.resolve("src/main/java/Broken.java"),"class Broken { void x( { }");
    String brokenOut=SpringToolsConfig.invokeSpringFindBeans(broken, false, false, false);
    JsonNode brokenNode=mapper.readTree(brokenOut);
    assertTrue(brokenNode.isObject());
  }
}
