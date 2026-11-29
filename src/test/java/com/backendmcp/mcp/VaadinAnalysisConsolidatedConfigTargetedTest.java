package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class VaadinAnalysisConsolidatedConfigTargetedTest {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private Path vaadinProject() throws Exception {
        Path p = tempDir.resolve("v");
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>v</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("src/main/java/com/example/MainView.java"),
                "package com.example; import com.vaadin.flow.router.Route; import com.vaadin.flow.component.orderedlayout.VerticalLayout; @Route(\"\") public class MainView extends VerticalLayout { public MainView(){ add(new com.vaadin.flow.component.button.Button(\"Go\")); } }");
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/MainView\" sourcefilename=\"MainView.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"MainView.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        return p;
    }

    @Test
    void analyzeModes() throws Exception {
        Path p = vaadinProject();
        VaadinAnalysisConsolidatedConfig cfg = new VaadinAnalysisConsolidatedConfig();
        for (String mode : new String[]{"full","user_flow","navigation","layout","styling","accessibility"}) {
            String out = cfg.analyzeVaadin().call(mapper.writeValueAsString(Map.of("vaadinRoot", p.toString(), "mode", mode, "multi_module", false)));
            JsonNode root = mapper.readTree(out);
            assertTrue(root.has("modules"));
            assertEquals(1, root.get("modules").size());
            JsonNode m = root.get("modules").get(0);
            assertEquals(mode, m.get("mode").asText());
            assertFalse(m.get("result").asText().isBlank(), out);
        }
        String mermaid = cfg.analyzeVaadin().call(mapper.writeValueAsString(Map.of("vaadinRoot", p.toString(), "mode", "user_flow", "outputFormat", "mermaid", "multi_module", false)));
        String summary = cfg.analyzeVaadin().call(mapper.writeValueAsString(Map.of("vaadinRoot", p.toString(), "mode", "user_flow", "outputFormat", "summary", "multi_module", false)));
        JsonNode mm = mapper.readTree(mermaid).get("modules").get(0);
        JsonNode sm = mapper.readTree(summary).get("modules").get(0);
        String mr = mm.get("result").asText();
        String sr = sm.get("result").asText();
        assertFalse(mr.isBlank(), mr);
        assertFalse(sr.isBlank(), sr);
        assertNotEquals(mr, sr, "mermaid and summary formats should differ");
        assertTrue(mr.contains("graph") || mr.contains("flowchart") || mr.contains("```") || mr.toLowerCase().contains("mermaid") || mr.contains("-->"), mr);
    }

    @Test
    void multiModuleDiscoveryAndSingleModule() throws Exception {
        Path root = tempDir.resolve("root");
        Files.createDirectories(root);
        Files.writeString(root.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>root</artifactId><version>1</version><packaging>pom</packaging><modules><module>ui</module></modules></project>");
        Path ui = root.resolve("ui");
        Files.createDirectories(ui.resolve("src/main/java/com/example"));
        Files.writeString(ui.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><parent><groupId>g</groupId><artifactId>root</artifactId><version>1</version></parent><artifactId>ui</artifactId></project>");
        Files.writeString(ui.resolve("src/main/java/com/example/MainView.java"),
                "package com.example; import com.vaadin.flow.router.Route; import com.vaadin.flow.component.orderedlayout.VerticalLayout; @Route(\"\") public class MainView extends VerticalLayout {}");
        for (Path m : new Path[]{root, ui}) {
            Path jacoco = m.resolve("target/site/jacoco"); Files.createDirectories(jacoco);
            Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        }
        VaadinAnalysisConsolidatedConfig cfg = new VaadinAnalysisConsolidatedConfig();
        String multi = cfg.analyzeVaadin().call(mapper.writeValueAsString(Map.of("vaadinRoot", root.toString(), "mode", "full", "multi_module", true)));
        JsonNode mroot = mapper.readTree(multi);
        assertTrue(mroot.get("modules").size() >= 1);
        boolean sawUi = false;
        for (JsonNode n : mroot.get("modules")) if ("ui".equals(n.path("module").asText())) sawUi = true;
        assertTrue(sawUi, multi);

        String single = cfg.analyzeVaadin().call(mapper.writeValueAsString(Map.of("vaadinRoot", root.toString(), "mode", "full", "multi_module", false)));
        JsonNode sroot = mapper.readTree(single);
        assertEquals(1, sroot.get("modules").size());
        assertEquals("root", sroot.get("modules").get(0).get("module").asText());

        String verifyMulti = cfg.verifyVaadin().call(mapper.writeValueAsString(Map.of("vaadinRoot", root.toString(), "check", "all", "multi_module", true)));
        boolean sawUiV = false;
        for (JsonNode n : mapper.readTree(verifyMulti).get("modules")) if ("ui".equals(n.path("module").asText())) sawUiV = true;
        assertTrue(sawUiV, verifyMulti);
        String verifySingle = cfg.verifyVaadin().call(mapper.writeValueAsString(Map.of("vaadinRoot", root.toString(), "check", "all", "multi_module", false)));
        assertEquals(1, mapper.readTree(verifySingle).get("modules").size());
    }

    @Test
    void toJsonErrorPath() throws Exception {
        VaadinAnalysisConsolidatedConfig cfg = new VaadinAnalysisConsolidatedConfig();
        java.lang.reflect.Method m = VaadinAnalysisConsolidatedConfig.class.getDeclaredMethod("toJson", Object.class);
        m.setAccessible(true);
        Object bad = new Object() { public String getBoom() { throw new RuntimeException("boom"); } };
        String out = (String) m.invoke(cfg, bad);
        assertTrue(out.contains("\"error\""));
        assertTrue(out.contains("boom"));
    }

    @Test
    void analyzeVaadinWithMultiModuleFalse() throws Exception {
        Path p = vaadinProject();
        VaadinAnalysisConsolidatedConfig cfg = new VaadinAnalysisConsolidatedConfig();
        String out = cfg.analyzeVaadin().call(mapper.writeValueAsString(Map.of("vaadinRoot", p.toString(), "mode", "full", "multi_module", false)));
        JsonNode root = mapper.readTree(out);
        assertTrue(root.has("modules"));
    }

    @Test
    void multiModuleTrueNoProject() throws Exception {
        Path empty = tempDir.resolve("empty2"); Files.createDirectories(empty);
        VaadinAnalysisConsolidatedConfig cfg = new VaadinAnalysisConsolidatedConfig();
        String out = cfg.analyzeVaadin().call(mapper.writeValueAsString(Map.of("vaadinRoot", empty.toString(), "mode", "full", "multi_module", true)));
        assertTrue(out.contains("modules") || out.contains("error"), out);
    }
}
