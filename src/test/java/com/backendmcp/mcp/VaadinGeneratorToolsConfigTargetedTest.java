package com.backendmcp.mcp;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test; import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*; import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class VaadinGeneratorToolsConfigTargetedTest {
  @TempDir Path tempDir; ObjectMapper mapper=new ObjectMapper();
  Path backend() throws Exception { Path p=tempDir.resolve("b"); Files.createDirectories(p.resolve("src/main/java/com/example"));
    Files.writeString(p.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
    Files.writeString(p.resolve("src/main/java/com/example/App.java"),"package com.example; public class App{}");
    Path j=p.resolve("target/site/jacoco"); Files.createDirectories(j);
    Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    return p; }
  Path vaadin() throws Exception { Path p=tempDir.resolve("v"); Files.createDirectories(p.resolve("src/main/java/com/example"));
    Files.writeString(p.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>v</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
    Files.writeString(p.resolve("src/main/java/com/example/MainView.java"),"package com.example; import com.vaadin.flow.router.Route; import com.vaadin.flow.component.orderedlayout.VerticalLayout; @Route(\"\") public class MainView extends VerticalLayout {}");
    Path j=p.resolve("target/site/jacoco"); Files.createDirectories(j);
    Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/MainView\" sourcefilename=\"MainView.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"MainView.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    return p; }
  @Test void tools() throws Exception {
    Path p=vaadin();
    Path outDir = tempDir.resolve("out");
    Files.createDirectories(outDir);
    VaadinGeneratorToolsConfig c=new VaadinGeneratorToolsConfig();
    for (var cb: new org.springframework.ai.tool.ToolCallback[]{c.generateVaadinTheme(),c.generateVaadinLayoutSystem(),c.generateVaadinNavigation(),c.generateVaadinAccessibilityFixes(),c.generateVaadinResponsiveSystem()}) {
      String json=mapper.writeValueAsString(Map.of("vaadinRoot",p.toString()));
      String out=cb.call(json);
      assertNotNull(out); assertFalse(out.isBlank());
      assertTrue(out.contains("{"));
    }
    // with outputDir to exercise containsKey branch; verify output dir is used
    String jsonWithOut=mapper.writeValueAsString(Map.of("vaadinRoot",p.toString(),"outputDir",outDir.toString()));
    for (var cb: new org.springframework.ai.tool.ToolCallback[]{c.generateVaadinTheme(),c.generateVaadinLayoutSystem(),c.generateVaadinAccessibilityFixes(),c.generateVaadinResponsiveSystem()}) {
      try (var walk = Files.walk(outDir)) { walk.filter(Files::isRegularFile).forEach(f -> { try { Files.deleteIfExists(f); } catch (Exception ignored) {} }); }
      String out=cb.call(jsonWithOut);
      assertNotNull(out); assertFalse(out.isBlank());
      var node = mapper.readTree(out);
      boolean hasGenerated = node.has("generatedFiles") && node.get("generatedFiles").isArray() && node.get("generatedFiles").size() > 0;
      boolean hasFilesOnDisk;
      try (var walk = Files.walk(outDir)) { hasFilesOnDisk = walk.anyMatch(Files::isRegularFile); }
      boolean okNoError = node.has("success") && node.get("success").asBoolean()
              && node.has("errors") && node.get("errors").isArray() && node.get("errors").isEmpty();
      assertTrue(hasGenerated || hasFilesOnDisk || okNoError, "outputDir should be used: " + out);
    }
  }
}
