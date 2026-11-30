package com.backendmcp.security;

import com.backendmcp.config.DriftInspectorConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SecretsScannerSchemaV2Test {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void scanResultExposesSchemaV2AndPrecisionFields(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("A.java"), "class A { String k = \"AKIA1234567890123456\"; }\n");
        SecretsScanner.ScanResult result = new SecretsScanner().scan(root);
        JsonNode node = MAPPER.readTree(MAPPER.writeValueAsString(result));
        assertEquals("2.0", node.path("schemaVersion").asText());
        assertFalse(node.path("findings").isEmpty());
        JsonNode f = node.path("findings").get(0);
        assertEquals("2.0", f.path("schemaVersion").asText());
        assertFalse(f.path("confidence").asText().isBlank());
        assertFalse(f.path("ruleId").asText().isBlank());
        assertTrue(f.path("evidence").isArray());
        assertTrue(f.path("metadata").isObject());
    }

    @Test
    void precisionConfigCanFilterSecrets(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("A.java"), "class A { String k = \"AKIA1234567890123456\"; String j=\"eyJaaaaa.eyJbbbbb.ccccc\"; }\n");
        DriftInspectorConfig cfg = new DriftInspectorConfig();
        cfg.precision.minSeverity = "CRITICAL";
        SecretsScanner.ScanResult result = new SecretsScanner().scan(root, cfg);
        assertTrue(result.findings().stream().allMatch(f -> f.severity() == SecretsScanner.Severity.CRITICAL));
    }
}
