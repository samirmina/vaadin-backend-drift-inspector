package com.backendmcp.mcp;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test; import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*; import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
class ArchUnitToolsConfigDeepTargetedTest {
  @TempDir Path tempDir; ObjectMapper mapper=new ObjectMapper();
  Path backend() throws Exception { Path p=tempDir.resolve("b"); Files.createDirectories(p.resolve("src/main/java/com/example"));
    Files.writeString(p.resolve("pom.xml"),"<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
    Files.writeString(p.resolve("src/main/java/com/example/App.java"),"package com.example; public class App{}");
    // intentionally no jacoco.xml so coverage gate fails and archUnit lambda body executes error path? actually archUnit does not check gate; McpToolsConfig.tool does before calling. We need to satisfy gate and then exercise lambda. create jacoco
    Path j=p.resolve("target/site/jacoco"); Files.createDirectories(j);
    Files.writeString(j.resolve("jacoco.xml"),"<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    return p; }
  @Test void categories() throws Exception {
    Path p=backend(); String json=mapper.writeValueAsString(Map.of("projectRoot",p.toString()));
    ArchUnitToolsConfig c=new ArchUnitToolsConfig();
    String all = c.analyzeArchUnit().call(json);
    assertNotNull(all);
    assertTrue(all.contains("ArchUnit Analysis Report"));
    assertFalse(all.contains("Unknown category"));
    assertFalse(all.contains("Total Violations: -1"), all);
    assertFalse(all.contains("Success: NO\nTotal Violations: -1"), all);

    for (String cat : new String[]{"transaction","security","repository","architecture"}) {
      String out = switch (cat) {
        case "transaction" -> c.analyzeArchUnitTransaction().call(json);
        case "security" -> c.analyzeArchUnitSecurity().call(json);
        case "repository" -> c.analyzeArchUnitRepository().call(json);
        default -> c.analyzeArchUnitArchitecture().call(json);
      };
      assertNotNull(out);
      assertTrue(out.contains("ArchUnit Analysis Report"), cat + ": " + out);
      assertFalse(out.contains("Unknown category"), cat + ": " + out);
    }
  }
}
