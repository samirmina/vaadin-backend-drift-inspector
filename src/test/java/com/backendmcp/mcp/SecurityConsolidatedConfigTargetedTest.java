package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SecurityConsolidatedConfigTargetedTest {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private Path project() throws Exception {
        Path p = tempDir.resolve("sec");
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("src/main/java/com/example/App.java"), "package com.example; import org.springframework.web.bind.annotation.*; @RestController public class App { @GetMapping(\"/x\") public String x(@RequestParam String q){ return q; } }");
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        return p;
    }

    @Test
    void multiModuleFalseUsesSingleProject() throws Exception {
        Path p = project();
        SecurityConsolidatedConfig cfg = new SecurityConsolidatedConfig();
        String out = cfg.analyzeSecurity().call(mapper.writeValueAsString(Map.of(
                "backendRoot", p.toString(), "mode", "intent", "multi_module", false, "outputFormat", "json")));
        JsonNode root = mapper.readTree(out);
        assertTrue(root.isArray());
        assertEquals(1, root.size());
        assertEquals("sec", root.get(0).get("module").asText());
        assertEquals(p.toString(), root.get(0).get("modulePath").asText());
    }

    @Test
    void multiModuleDiscoveryTrue() throws Exception {
        Path parent = tempDir.resolve("parent");
        Files.createDirectories(parent);
        Files.writeString(parent.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>parent</artifactId><version>1</version><packaging>pom</packaging><modules><module>m1</module></modules></project>");
        Path m1 = parent.resolve("m1");
        Files.createDirectories(m1.resolve("src/main/java/com/example"));
        Files.writeString(m1.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><parent><groupId>g</groupId><artifactId>parent</artifactId><version>1</version></parent><artifactId>m1</artifactId><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(m1.resolve("src/main/java/com/example/App.java"), "package com.example; public class App{}");
        String jacocoXml = "<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>";
        Path pj = parent.resolve("target/site/jacoco"); Files.createDirectories(pj); Files.writeString(pj.resolve("jacoco.xml"), jacocoXml);
        Path mj = m1.resolve("target/site/jacoco"); Files.createDirectories(mj); Files.writeString(mj.resolve("jacoco.xml"), jacocoXml);
        SecurityConsolidatedConfig cfg = new SecurityConsolidatedConfig();
        String out = cfg.analyzeSecurity().call(mapper.writeValueAsString(Map.of(
                "backendRoot", parent.toString(), "mode", "intent", "multi_module", true, "outputFormat", "json")));
        JsonNode root = mapper.readTree(out);
        assertTrue(root.isArray());
        assertTrue(root.size() >= 1);
        boolean sawM1 = false;
        for (JsonNode n : root) if ("m1".equals(n.path("module").asText())) sawM1 = true;
        assertTrue(sawM1, out);
    }

    @Test
    void deepDetailedIncludesRecommendationWhenFindingsPresent() throws Exception {
        Path p = tempDir.resolve("secdeep");
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("src/main/java/com/example/Vuln.java"),
                "package com.example;\n" +
                "public class Vuln {\n" +
                "  public double bad() { return Math.random(); }\n" +
                "}\n");
        writeJacoco(p);
        SecurityConsolidatedConfig cfg = new SecurityConsolidatedConfig();
        String out = cfg.analyzeSecurity().call(mapper.writeValueAsString(Map.of(
                "backendRoot", p.toString(), "mode", "deep", "multi_module", false, "outputFormat", "detailed")));
        assertTrue(out.contains("=== Module: secdeep ==="));
        assertTrue(out.contains("Security Deep Scan"));
        assertTrue(out.contains("Total findings:"));
        assertTrue(out.contains("Recommendation:"), "detailed deep scan should include recommendation for findings: " + out);
    }

    @Test
    void bothModeAndSummaryFormattingCoversBranches() throws Exception {
        Path p = project();
        SecurityConsolidatedConfig cfg = new SecurityConsolidatedConfig();
        String both = cfg.analyzeSecurity().call(mapper.writeValueAsString(Map.of(
                "backendRoot", p.toString(), "mode", "both", "multi_module", false, "outputFormat", "summary")));
        assertTrue(both.contains("=== Module: sec ==="));
        assertTrue(both.contains("Security Intent Analysis"));
        assertTrue(both.contains("Security Deep Scan"));

        String intentSummary = cfg.analyzeSecurity().call(mapper.writeValueAsString(Map.of(
                "backendRoot", p.toString(), "mode", "intent", "multi_module", false, "outputFormat", "summary")));
        assertTrue(intentSummary.contains("Security Intent Analysis"));
        assertFalse(intentSummary.contains("Security Deep Scan"));

        String deepSummary = cfg.analyzeSecurity().call(mapper.writeValueAsString(Map.of(
                "backendRoot", p.toString(), "mode", "deep", "multi_module", false, "outputFormat", "summary")));
        assertTrue(deepSummary.contains("Security Deep Scan"));
        assertFalse(deepSummary.contains("Security Intent Analysis"));
    }

    private void writeJacoco(Path p) throws Exception {
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    }

    @Test
    void toJsonErrorPath() throws Exception {
        SecurityConsolidatedConfig cfg = new SecurityConsolidatedConfig();
        java.lang.reflect.Method m = SecurityConsolidatedConfig.class.getDeclaredMethod("toJson", Object.class);
        m.setAccessible(true);
        Object selfRef = new Object() {
            @Override public String toString() { return "x"; }
            public Object getSelf() { return this; }
        };
        // Jackson can serialize this bean, so use a type that fails: a cyclic map or a stream; easier: pass an object whose getter throws
        Object bad = new Object() {
            public String getBoom() { throw new RuntimeException("boom"); }
        };
        String out = (String) m.invoke(cfg, bad);
        assertTrue(out.contains("\"error\""));
        assertTrue(out.contains("boom"));
    }
}
