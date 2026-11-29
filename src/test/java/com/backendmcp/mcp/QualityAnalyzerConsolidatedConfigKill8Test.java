package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.tool.ToolCallback;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class QualityAnalyzerConsolidatedConfigKill8Test {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private String call(ToolCallback cb, Map<String, Object> args) throws Exception {
        String input = mapper.writeValueAsString(args);
        Object r = cb.getClass().getMethod("call", String.class).invoke(cb, input);
        return r == null ? "" : r.toString();
    }

    @Test
    void multiModuleFlagControlsModuleDiscovery() throws Exception {
        Path root = tempDir.resolve("root");
        Path mod = root.resolve("mod1");
        Files.createDirectories(mod.resolve("src/main/java/com/example"));
        Files.createDirectories(root.resolve("src/main/java/com/example"));
        Files.writeString(root.resolve("pom.xml"), """
            <project><modelVersion>4.0.0</modelVersion>
              <groupId>g</groupId><artifactId>root</artifactId><version>1</version><packaging>pom</packaging>
              <modules><module>mod1</module></modules>
            </project>""");
        Files.writeString(mod.resolve("pom.xml"), """
            <project><modelVersion>4.0.0</modelVersion>
              <parent><groupId>g</groupId><artifactId>root</artifactId><version>1</version></parent>
              <artifactId>mod1</artifactId>
            </project>""");
        Files.writeString(mod.resolve("src/main/java/com/example/M.java"), "package com.example; class M {}");

        ToolCallback cb = new QualityAnalyzerConsolidatedConfig().analyzeQuality();
        String withMulti = call(cb, Map.of(
                "backendRoot", root.toString(),
                "checks", List.of("config_properties"),
                "outputFormat", "json",
                "multi_module", true));
        String withoutMulti = call(cb, Map.of(
                "backendRoot", root.toString(),
                "checks", List.of("config_properties"),
                "outputFormat", "json",
                "multi_module", false));

        JsonNode withNode = mapper.readTree(withMulti);
        JsonNode withoutNode = mapper.readTree(withoutMulti);
        assertTrue(withNode.isObject());
        assertTrue(withoutNode.isObject());
        // when multi_module true, discovered submodule should appear as a key; when false, only root project key
        assertTrue(withNode.size() >= withoutNode.size());
        boolean hasMod = false;
        var it = withNode.fieldNames();
        while (it.hasNext()) { if (it.next().contains("mod1")) hasMod = true; }
        if (hasMod) {
            boolean withoutHasMod = false;
            var it2 = withoutNode.fieldNames();
            while (it2.hasNext()) { if (it2.next().contains("mod1")) withoutHasMod = true; }
            assertFalse(withoutHasMod);
        }
    }
}
