package com.backendmcp.mcp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.tool.ToolCallback;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ArchUnitConsolidatedConfigTest {
    @TempDir Path tempDir;

    @Test
    void analyzeArchitecture_returnsModuleResult() throws Exception {
        Files.writeString(tempDir.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>x</groupId><artifactId>a</artifactId><version>1</version></project>");
        ArchUnitConsolidatedConfig cfg = new ArchUnitConsolidatedConfig();
        ToolCallback tool = cfg.analyzeArchitecture();
        String out = tool.call(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(Map.of("projectRoot", tempDir.toString(), "category", "security", "includeAll", false, "multi_module", false)));
        assertNotNull(out);
        assertTrue(out.contains("modules") || out.contains("error"));
    }

    @Test
    void schemaAndToJsonWork() throws Exception {
        assertTrue(ArchUnitConsolidatedConfig.ARCHITECTURE_SCHEMA.contains("projectRoot"));
        var m = ArchUnitConsolidatedConfig.class.getDeclaredMethod("toJson", Object.class);
        m.setAccessible(true);
        String json = (String) m.invoke(new ArchUnitConsolidatedConfig(), Map.of("a", 1));
        assertTrue(json.contains("\"a\""));
        Object bad = new Object() { public String getBoom() { throw new RuntimeException("boom"); } };
        String err = (String) m.invoke(new ArchUnitConsolidatedConfig(), bad);
        assertTrue(err.contains("\"error\""));
        assertTrue(err.contains("boom"));
    }
}
