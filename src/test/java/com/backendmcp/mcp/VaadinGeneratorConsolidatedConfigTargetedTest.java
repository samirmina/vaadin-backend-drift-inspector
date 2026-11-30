package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class VaadinGeneratorConsolidatedConfigTargetedTest {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private Path project(String name) throws Exception {
        Path p = tempDir.resolve(name);
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>"+name+"</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("src/main/java/com/example/MainView.java"), "package com.example; import com.vaadin.flow.router.Route; import com.vaadin.flow.component.orderedlayout.VerticalLayout; @Route(\"\") public class MainView extends VerticalLayout{}");
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/MainView\" sourcefilename=\"MainView.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"MainView.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        return p;
    }

    @Test
    void generateTypes() throws Exception {
        Path v = project("v");
        Path b = project("b");
        VaadinGeneratorConsolidatedConfig cfg = new VaadinGeneratorConsolidatedConfig();
        for (String type : new String[]{"theme","layout_system","navigation","components","accessibility_fixes","responsive_system"}) {
            java.util.HashMap<String,Object> args = new java.util.HashMap<>();
            args.put("type", type);
            args.put("vaadinRoot", v.toString());
            args.put("multi_module", false);
            if ("navigation".equals(type) || "components".equals(type)) args.put("backendRoot", b.toString());
            String out = cfg.generateVaadin().call(mapper.writeValueAsString(args));
            JsonNode root = mapper.readTree(out);
            assertTrue(root.has("modules"), out);
            JsonNode m = root.get("modules").get(0);
            assertEquals(type, m.has("type") ? m.get("type").asText() : m.get("error").asText());
            assertTrue(m.has("success") || m.has("error"), out);
        }
    }

    @Test
    void multiModuleDiscovery() throws Exception {
        Path parent = tempDir.resolve("parent");
        Files.createDirectories(parent);
        Files.writeString(parent.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>parent</artifactId><version>1</version><packaging>pom</packaging><modules><module>v</module></modules></project>");
        Path v = project("parent/v");
        Files.createDirectories(parent.resolve("v/src/main/java/com/example"));
        Files.copy(v.resolve("pom.xml"), parent.resolve("v/pom.xml"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        Files.copy(v.resolve("src/main/java/com/example/MainView.java"), parent.resolve("v/src/main/java/com/example/MainView.java"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        Path j = parent.resolve("v/target/site/jacoco"); Files.createDirectories(j);
        Files.copy(v.resolve("target/site/jacoco/jacoco.xml"), j.resolve("jacoco.xml"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        Path pj = parent.resolve("target/site/jacoco"); Files.createDirectories(pj);
        Files.copy(v.resolve("target/site/jacoco/jacoco.xml"), pj.resolve("jacoco.xml"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);

        VaadinGeneratorConsolidatedConfig cfg = new VaadinGeneratorConsolidatedConfig();
        String out = cfg.generateVaadin().call(mapper.writeValueAsString(Map.of("type","theme","vaadinRoot", parent.toString(), "multi_module", true)));
        JsonNode root = mapper.readTree(out);
        assertTrue(root.path("modules").size() >= 1, out);
    }

    @Test
    void unknownType() throws Exception {
        Path v = project("v2");
        VaadinGeneratorConsolidatedConfig cfg = new VaadinGeneratorConsolidatedConfig();
        String out = cfg.generateVaadin().call(mapper.writeValueAsString(Map.of("type","nope","vaadinRoot",v.toString(),"multi_module",false)));
        JsonNode root = mapper.readTree(out);
        JsonNode mod = root.path("modules").get(0);
        assertTrue(mod.has("error"));
        assertTrue(mod.path("error").asText().contains("Unknown type: nope"), out);
    }

    @Test
    void navigationWithoutBackendRootAndFormatResultError() throws Exception {
        Path v = project("vnav");
        VaadinGeneratorConsolidatedConfig cfg = new VaadinGeneratorConsolidatedConfig();
        String out = cfg.generateVaadin().call(mapper.writeValueAsString(Map.of("type","navigation","vaadinRoot",v.toString(),"multi_module",false)));
        JsonNode root = mapper.readTree(out);
        JsonNode mod = root.path("modules").get(0);
        assertEquals("navigation", mod.path("type").asText(), out);
        assertTrue(mod.has("success"));

        var m = VaadinGeneratorConsolidatedConfig.class.getDeclaredMethod("formatResult", Map.class);
        m.setAccessible(true);
        Object bad = new Object() { public String getBoom() { throw new RuntimeException("boom"); } };
        String err = (String) m.invoke(null, Map.of("bad", bad));
        assertTrue(err.contains("\"error\""));
        assertTrue(err.contains("boom"));
    }

    @Test
    void multiModuleTrueButNoProject() throws Exception {
        Path empty = tempDir.resolve("empty"); Files.createDirectories(empty);
        VaadinGeneratorConsolidatedConfig cfg = new VaadinGeneratorConsolidatedConfig();
        String out = cfg.generateVaadin().call(mapper.writeValueAsString(Map.of("type","theme","vaadinRoot",empty.toString(),"multi_module",true)));
        JsonNode root = mapper.readTree(out);
        assertTrue(root.has("modules") || root.has("error"), out);
        if (root.has("modules")) {
            assertEquals(1, root.path("modules").size(), out);
        }
    }

    @Test
    void multiModuleFalseOnDiscoveredProjectGeneratesSingleModule() throws Exception {
        Path parent = tempDir.resolve("parent2");
        Files.createDirectories(parent);
        Files.writeString(parent.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>parent</artifactId><version>1</version><packaging>pom</packaging><modules><module>v</module></modules></project>");
        Path v = project("parent2/v");
        Files.createDirectories(parent.resolve("v/src/main/java/com/example"));
        Files.copy(v.resolve("pom.xml"), parent.resolve("v/pom.xml"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        Files.copy(v.resolve("src/main/java/com/example/MainView.java"), parent.resolve("v/src/main/java/com/example/MainView.java"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        Path j = parent.resolve("v/target/site/jacoco"); Files.createDirectories(j);
        Files.copy(v.resolve("target/site/jacoco/jacoco.xml"), j.resolve("jacoco.xml"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        Path pj2 = parent.resolve("target/site/jacoco"); Files.createDirectories(pj2);
        Files.copy(v.resolve("target/site/jacoco/jacoco.xml"), pj2.resolve("jacoco.xml"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        VaadinGeneratorConsolidatedConfig cfg = new VaadinGeneratorConsolidatedConfig();
        String out = cfg.generateVaadin().call(mapper.writeValueAsString(Map.of("type","theme","vaadinRoot", parent.toString(), "multi_module", false)));
        JsonNode root = mapper.readTree(out);
        assertTrue(root.has("modules"), out);
        assertEquals(1, root.path("modules").size(), out);
        JsonNode mod = root.path("modules").get(0);
        assertEquals("theme", mod.path("type").asText(), out);
        assertEquals(parent.getFileName().toString(), mod.path("module").asText(), out);
    }

    @Test
    void multiModuleTrueOnDiscoveredProjectGeneratesAllModules() throws Exception {
        Path parent = tempDir.resolve("parent3");
        Files.createDirectories(parent);
        Files.writeString(parent.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>parent</artifactId><version>1</version><packaging>pom</packaging><modules><module>v</module></modules></project>");
        Path v = project("parent3/v");
        Files.createDirectories(parent.resolve("v/src/main/java/com/example"));
        Files.copy(v.resolve("pom.xml"), parent.resolve("v/pom.xml"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        Files.copy(v.resolve("src/main/java/com/example/MainView.java"), parent.resolve("v/src/main/java/com/example/MainView.java"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        Path j = parent.resolve("v/target/site/jacoco"); Files.createDirectories(j);
        Files.copy(v.resolve("target/site/jacoco/jacoco.xml"), j.resolve("jacoco.xml"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        Path pj = parent.resolve("target/site/jacoco"); Files.createDirectories(pj);
        Files.copy(v.resolve("target/site/jacoco/jacoco.xml"), pj.resolve("jacoco.xml"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        VaadinGeneratorConsolidatedConfig cfg = new VaadinGeneratorConsolidatedConfig();
        String out = cfg.generateVaadin().call(mapper.writeValueAsString(Map.of("type","theme","vaadinRoot", parent.toString(), "multi_module", true)));
        JsonNode root = mapper.readTree(out);
        assertTrue(root.has("modules"), out);
        assertTrue(root.path("modules").size() >= 2, out);
        boolean hasParentModule = false;
        for (JsonNode mod : root.path("modules")) {
            if ("parent3".equals(mod.path("module").asText())) hasParentModule = true;
            assertEquals("theme", mod.path("type").asText(), out);
            assertTrue(mod.has("success") || mod.has("error"), out);
        }
        assertTrue(hasParentModule, out);
    }

    @Test
    void componentsMissingBackendRootReturnsErrorMap() throws Exception {
        Path v = project("v-components-missing");
        VaadinGeneratorConsolidatedConfig cfg = new VaadinGeneratorConsolidatedConfig();
        String out = cfg.generateVaadin().call(mapper.writeValueAsString(Map.of(
                "type", "components",
                "vaadinRoot", v.toString(),
                "multi_module", false)));
        JsonNode root = mapper.readTree(out);
        boolean rootError = root.has("error");
        boolean moduleError = root.has("modules") && root.path("modules").size() > 0 && root.path("modules").get(0).has("error");
        // components requires backendRoot; tool may return structured error or top-level TOOL_EXECUTION_ERROR depending on handler
        if (rootError) {
            assertFalse(root.path("error").path("message").asText(root.path("error").asText()).isBlank(), out);
        } else {
            assertTrue(moduleError, out);
            assertFalse(root.path("modules").get(0).path("success").asBoolean(false), out);
        }
    }

    @Test
    void generateVaadinModuleCatchesExceptionAndReturnsErrorMap() throws Exception {
        Path v = project("v-catch");
        VaadinGeneratorConsolidatedConfig cfg = new VaadinGeneratorConsolidatedConfig();
        var m = VaadinGeneratorConsolidatedConfig.class.getDeclaredMethod(
                "generateVaadinModule", Path.class, String.class, Path.class, Map.class);
        m.setAccessible(true);
        java.util.HashMap<String, Object> args = new java.util.HashMap<>();
        args.put("backendRoot", "\0bad");
        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>) m.invoke(cfg, v, "components", null, args);
        assertTrue(result.containsKey("error"), String.valueOf(result));
        assertNotNull(result.get("error"));
    }
}
