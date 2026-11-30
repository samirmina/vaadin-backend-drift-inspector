package com.backendmcp.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ConfigLoaderTest {

    @Test
    void testLoadValidConfig(@TempDir Path tempDir) throws Exception {
        String yaml = """
            exclude:
              paths:
                - "**/health/**"
              methods:
                - "count*"
              fields:
                - "password"
            severity:
              ENTITY_FIELD: "MEDIUM"
              ORPHANED_BINDING: "CRITICAL"
              SERVICE_METHOD: "MEDIUM"
              CONTROLLER_ENDPOINT: "HIGH"
            output:
              file: "report.json"
              format: "JSON"
              prettyPrint: true
            annotation:
              enabled: true
              className: "com.test.Annotation"
            """;
        
        Path configFile = tempDir.resolve("valid.yaml");
        Files.writeString(configFile, yaml);
        
        DriftInspectorConfig config = ConfigLoader.load(configFile);
        
        assertEquals(1, config.exclude.paths.size());
        assertEquals("**/health/**", config.exclude.paths.get(0));
        assertEquals("MEDIUM", config.severity.ENTITY_FIELD);
        assertEquals("CRITICAL", config.severity.ORPHANED_BINDING);
        assertEquals("JSON", config.output.format);
        assertTrue(config.annotation.enabled);
        assertEquals("com.test.Annotation", config.annotation.className);
    }

    @Test
    void testLoadMinimalConfigUsesDefaults(@TempDir Path tempDir) throws Exception {
        String yaml = """
            exclude:
              paths:
                - "**/custom/**"
            """;
        
        Path configFile = tempDir.resolve("minimal.yaml");
        Files.writeString(configFile, yaml);
        
        DriftInspectorConfig config = ConfigLoader.load(configFile);
        
        assertEquals(1, config.exclude.paths.size());
        assertEquals("**/custom/**", config.exclude.paths.get(0));
        // Defaults should be used for missing sections
        assertEquals("MEDIUM", config.severity.ENTITY_FIELD);
        assertEquals("CRITICAL", config.severity.ORPHANED_BINDING);
        assertEquals("JSON", config.output.format);
        assertTrue(config.annotation.enabled);
    }

    @Test
    void testNonExistentFileReturnsDefaults() {
        DriftInspectorConfig config = ConfigLoader.load(Path.of("/nonexistent/path.yaml"));
        
        assertEquals(6, config.exclude.paths.size());
        assertTrue(config.exclude.paths.contains("**/actuator/**"));
        assertEquals("MEDIUM", config.severity.ENTITY_FIELD);
        assertEquals("JSON", config.output.format);
    }

    @Test
    void testInvalidSeverityRejected(@TempDir Path tempDir) throws Exception {
        String yaml = """
            severity:
              ENTITY_FIELD: "INVALID"
            """;
        
        Path configFile = tempDir.resolve("invalid.yaml");
        Files.writeString(configFile, yaml);
        
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            ConfigLoader.load(configFile);
        });
        
        String msg = ex.getMessage();
        assertTrue(msg.contains("ENTITY_FIELD"));
        assertTrue(msg.contains("LOW") && msg.contains("MEDIUM") && msg.contains("HIGH") && msg.contains("CRITICAL"));
    }

    @Test
    void testInvalidOutputFormatRejected(@TempDir Path tempDir) throws Exception {
        String yaml = """
            output:
              format: "XML"
            """;
        
        Path configFile = tempDir.resolve("invalid.yaml");
        Files.writeString(configFile, yaml);
        
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            ConfigLoader.load(configFile);
        });
        
        String msg = ex.getMessage();
        assertTrue(msg.contains("output.format"));
        assertTrue(msg.contains("JSON") && msg.contains("TEXT") && msg.contains("MERMAID"));
    }

    @Test
    void testAnnotationEnabledWithoutClassNameRejected(@TempDir Path tempDir) throws Exception {
        String yaml = """
            annotation:
              enabled: true
              className: ""
            """;
        
        Path configFile = tempDir.resolve("invalid.yaml");
        Files.writeString(configFile, yaml);
        
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            ConfigLoader.load(configFile);
        });
        
        assertTrue(ex.getMessage().contains("annotation.className"));
    }

    @Test
    void testAllValidSeveritiesAccepted(@TempDir Path tempDir) throws Exception {
        for (String severity : new String[]{"LOW", "MEDIUM", "HIGH", "CRITICAL"}) {
            String yaml = """
                severity:
                  ENTITY_FIELD: "%s"
                  ORPHANED_BINDING: "%s"
                  SERVICE_METHOD: "%s"
                  CONTROLLER_ENDPOINT: "%s"
                """.formatted(severity, severity, severity, severity);
            
            Path configFile = tempDir.resolve("valid-" + severity.toLowerCase() + ".yaml");
            Files.writeString(configFile, yaml);
            
            DriftInspectorConfig config = ConfigLoader.load(configFile);
            assertEquals(severity, config.severity.ENTITY_FIELD);
            assertEquals(severity, config.severity.ORPHANED_BINDING);
            assertEquals(severity, config.severity.SERVICE_METHOD);
            assertEquals(severity, config.severity.CONTROLLER_ENDPOINT);
        }
    }

    @Test
    void testAllValidFormatsAccepted(@TempDir Path tempDir) throws Exception {
        for (String format : new String[]{"JSON", "TEXT", "MERMAID"}) {
            String yaml = """
                output:
                  format: "%s"
                """.formatted(format);
            
            Path configFile = tempDir.resolve("valid-" + format.toLowerCase() + ".yaml");
            Files.writeString(configFile, yaml);
            
            DriftInspectorConfig config = ConfigLoader.load(configFile);
            assertEquals(format, config.output.format);
        }
    }

    @Test
    void testCaseInsensitiveValidation(@TempDir Path tempDir) throws Exception {
        String yaml = """
            severity:
              ENTITY_FIELD: "medium"
              ORPHANED_BINDING: "critical"
            output:
              format: "json"
            """;
        
        Path configFile = tempDir.resolve("case-insensitive.yaml");
        Files.writeString(configFile, yaml);
        
        DriftInspectorConfig config = ConfigLoader.load(configFile);
        assertEquals("MEDIUM", config.severity.ENTITY_FIELD);
        assertEquals("CRITICAL", config.severity.ORPHANED_BINDING);
        assertEquals("JSON", config.output.format);
    }

    @Test
    void testIOExceptionDuringLoad(@TempDir Path tempDir) throws Exception {
        Path configFile = tempDir.resolve("corrupted.yaml");
        Files.writeString(configFile, "invalid: yaml: content: [");
        
        RuntimeException ex = assertThrows(RuntimeException.class, () -> {
            ConfigLoader.load(configFile);
        });
        
        assertTrue(ex.getMessage().contains("Failed to load config from"));
        assertTrue(ex.getCause() instanceof IOException);
    }

    @Test
    void testNullConfigFileReturnsDefaults() {
        DriftInspectorConfig config = ConfigLoader.load(null);
        
        assertEquals(6, config.exclude.paths.size());
        assertTrue(config.exclude.paths.contains("**/actuator/**"));
    }

    @Test
    void testNullClassNameWhenAnnotationEnabledRejected(@TempDir Path tempDir) throws Exception {
        String yaml = """
            annotation:
              enabled: true
              className: ""
            """;
        
        Path configFile = tempDir.resolve("null-classname.yaml");
        Files.writeString(configFile, yaml);
        
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            ConfigLoader.load(configFile);
        });
        
        assertTrue(ex.getMessage().contains("annotation.className"));
    }

    @Test
    void testNullSeverityValueRejected(@TempDir Path tempDir) throws Exception {
        String yaml = """
            severity:
              ENTITY_FIELD: null
              ORPHANED_BINDING: "CRITICAL"
              SERVICE_METHOD: "MEDIUM"
              CONTROLLER_ENDPOINT: "HIGH"
            """;
        
        Path configFile = tempDir.resolve("null-severity.yaml");
        Files.writeString(configFile, yaml);
        
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            ConfigLoader.load(configFile);
        });
        
        assertTrue(ex.getMessage().contains("ENTITY_FIELD"));
        assertTrue(ex.getMessage().contains("LOW") && ex.getMessage().contains("MEDIUM") && ex.getMessage().contains("HIGH") && ex.getMessage().contains("CRITICAL"));
    }

    @Test
    void testMissingSeveritySectionUsesDefaults(@TempDir Path tempDir) throws Exception {
        String yaml = """
            exclude:
              paths:
                - "**/custom/**"
            # severity section omitted - should use defaults
            """;
        
        Path configFile = tempDir.resolve("missing-severity.yaml");
        Files.writeString(configFile, yaml);
        
        DriftInspectorConfig config = ConfigLoader.load(configFile);
        
        // Should use default severity values
        assertEquals("MEDIUM", config.severity.ENTITY_FIELD);
        assertEquals("CRITICAL", config.severity.ORPHANED_BINDING);
        assertEquals("MEDIUM", config.severity.SERVICE_METHOD);
        assertEquals("HIGH", config.severity.CONTROLLER_ENDPOINT);
    }

    @Test
    void testAnnotationDisabledSkipsClassNameValidation(@TempDir Path tempDir) throws Exception {
        String yaml = """
            annotation:
              enabled: false
              className: ""
            """;
        
        Path configFile = tempDir.resolve("annotation-disabled.yaml");
        Files.writeString(configFile, yaml);
        
        DriftInspectorConfig config = ConfigLoader.load(configFile);
        
        assertFalse(config.annotation.enabled);
        assertEquals("", config.annotation.className);
    }

    @Test
    void testNullClassNameExplicitInYamlWhenEnabledRejected(@TempDir Path tempDir) throws Exception {
        String yaml = """
            annotation:
              enabled: true
              className: null
            """;
        
        Path configFile = tempDir.resolve("null-classname-explicit.yaml");
        Files.writeString(configFile, yaml);
        
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> {
            ConfigLoader.load(configFile);
        });
        
        assertTrue(ex.getMessage().contains("annotation.className"));
    }

    @Test
    void testConfigLoaderInstantiation() {
        ConfigLoader loader = new ConfigLoader();
        assertNotNull(loader);
    }

    @Test
    void testConfigSchemaGeneratorInstantiation() {
        ConfigSchemaGenerator generator = new ConfigSchemaGenerator();
        assertNotNull(generator);
    }

    @Test
    void testPrecisionDefaultsWhenMissing(@TempDir Path tempDir) throws Exception {
        String yaml = """
            output:
              format: "JSON"
            """;
        Path configFile = tempDir.resolve("no-precision.yaml");
        Files.writeString(configFile, yaml);

        DriftInspectorConfig config = ConfigLoader.load(configFile);
        assertNotNull(config.precision);
        assertEquals("INFO", config.precision.minSeverity);
        assertEquals("LOW", config.precision.minConfidence);
        assertTrue(config.precision.includeRuleIds.isEmpty());
        assertTrue(config.precision.excludeRuleIds.isEmpty());
    }

    @Test
    void testPrecisionConfigLoadedAndNormalized(@TempDir Path tempDir) throws Exception {
        String yaml = """
            precision:
              minSeverity: "high"
              minConfidence: "medium"
              includeRuleIds:
                - "R1"
              excludeRuleIds:
                - "R2"
            """;
        Path configFile = tempDir.resolve("precision.yaml");
        Files.writeString(configFile, yaml);

        DriftInspectorConfig config = ConfigLoader.load(configFile);
        assertEquals("HIGH", config.precision.minSeverity);
        assertEquals("MEDIUM", config.precision.minConfidence);
        assertEquals(java.util.List.of("R1"), config.precision.includeRuleIds);
        assertEquals(java.util.List.of("R2"), config.precision.excludeRuleIds);
    }

    @Test
    void testInvalidPrecisionSeverityRejected(@TempDir Path tempDir) throws Exception {
        String yaml = """
            precision:
              minSeverity: "SEVERE"
            """;
        Path configFile = tempDir.resolve("bad-precision-severity.yaml");
        Files.writeString(configFile, yaml);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> ConfigLoader.load(configFile));
        assertTrue(ex.getMessage().contains("precision.minSeverity"));
    }

    @Test
    void testInvalidPrecisionConfidenceRejected(@TempDir Path tempDir) throws Exception {
        String yaml = """
            precision:
              minConfidence: "CERTAIN"
            """;
        Path configFile = tempDir.resolve("bad-precision-confidence.yaml");
        Files.writeString(configFile, yaml);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> ConfigLoader.load(configFile));
        assertTrue(ex.getMessage().contains("precision.minConfidence"));
    }
}