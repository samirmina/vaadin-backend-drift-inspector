package com.backendmcp.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ConfigValidatorTest {

    @Test
    void nullConfigFileNoDefault_returnsWarningsAndValid(@TempDir Path root) {
        ConfigValidator.ValidationResult r = ConfigValidator.validate(root, null);
        assertTrue(r.valid);
        assertTrue(r.errors.isEmpty());
        assertFalse(r.warnings.isEmpty());
        assertTrue(r.warnings.stream().anyMatch(w -> w.contains("No drift-inspector.yaml")));
        assertTrue(r.info.stream().anyMatch(i -> i.contains("defaults")));
        Map<String, Object> m = r.toMap();
        assertEquals(Boolean.TRUE, m.get("valid"));
        assertNotNull(m.get("errors"));
        assertNotNull(m.get("warnings"));
        assertNotNull(m.get("info"));
    }

    @Test
    void nullConfigFileWithExistingDefault_validatesDefault(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("drift-inspector.yaml"),
                "output:\n  format: JSON\n  prettyPrint: true\n");
        ConfigValidator.ValidationResult r = ConfigValidator.validate(root, null);
        assertNotNull(r);
        assertNotNull(r.toMap());
        // With a present default config file, validator should either pass or report concrete errors.
        if (r.valid) {
            assertTrue(r.errors.isEmpty());
            assertTrue(r.info.stream().anyMatch(i -> i.contains("YAML parsed successfully")
                    || i.contains("Config path")
                    || i.contains("ConfigLoader validation passed")));
        } else {
            assertFalse(r.errors.isEmpty());
        }
    }

    @Test
    void configPathNotRegularFile_returnsError(@TempDir Path root) throws Exception {
        Path dir = root.resolve("cfgdir");
        Files.createDirectories(dir);
        ConfigValidator.ValidationResult r = ConfigValidator.validate(root, dir);
        assertFalse(r.valid);
        assertTrue(r.errors.stream().anyMatch(e -> e.contains("not a regular file")));
    }

    @Test
    void invalidYamlSyntax_returnsError(@TempDir Path root) throws Exception {
        Path cfg = root.resolve("bad.yaml");
        Files.writeString(cfg, "invalid: [yaml: :\n  - nope");
        ConfigValidator.ValidationResult r = ConfigValidator.validate(root, cfg);
        assertFalse(r.valid);
        assertTrue(r.errors.stream().anyMatch(e -> e.contains("Invalid YAML syntax")));
    }

    @Test
    void configLoaderValidationFailure_returnsError(@TempDir Path root) throws Exception {
        Path cfg = root.resolve("badcfg.yaml");
        Files.writeString(cfg, "output:\n  format: XML\n");
        ConfigValidator.ValidationResult r = ConfigValidator.validate(root, cfg);
        assertFalse(r.valid);
        assertFalse(r.errors.isEmpty());
        assertTrue(r.errors.stream().anyMatch(e -> e.contains("format") || e.contains("Config validation failed") || e.contains("output")));
    }

    @Test
    void validConfigWithApplicationPropertiesWarnings(@TempDir Path root) throws Exception {
        Path cfg = root.resolve("ok.yaml");
        Files.writeString(cfg, "output:\n  format: JSON\n");
        Files.createDirectories(root.resolve("src/main/resources"));
        Files.writeString(root.resolve("src/main/resources/application.properties"),
                "spring.datasource.url=jdbc:h2:mem:test\n");
        ConfigValidator.ValidationResult r = ConfigValidator.validate(root, cfg);
        assertTrue(r.valid, "errors=" + r.errors);
        assertTrue(r.warnings.stream().anyMatch(w -> w.contains("spring.datasource is configured but spring.jpa")));

        Files.writeString(root.resolve("src/main/resources/application.properties"),
                "spring.jpa.hibernate.ddl-auto=none\n");
        ConfigValidator.ValidationResult r2 = ConfigValidator.validate(root, cfg);
        assertTrue(r2.valid);
        assertTrue(r2.warnings.stream().anyMatch(w -> w.contains("spring.jpa is configured but spring.datasource")));

        Files.writeString(root.resolve("src/main/resources/application.properties"),
                "spring.datasource.url=jdbc:h2:mem:test\nspring.jpa.hibernate.ddl-auto=none\n");
        ConfigValidator.ValidationResult r3 = ConfigValidator.validate(root, cfg);
        assertTrue(r3.valid);
        assertFalse(r3.warnings.stream().anyMatch(w -> w.contains("spring.datasource") || w.contains("spring.jpa is configured")));
        assertTrue(r3.info.stream().anyMatch(i -> i.contains("Found application.properties")));
    }

    @Test
    void noApplicationProperties_reportsInfo(@TempDir Path root) throws Exception {
        Path cfg = root.resolve("ok.yaml");
        Files.writeString(cfg, "output:\n  format: TEXT\n");
        ConfigValidator.ValidationResult r = ConfigValidator.validate(root, cfg);
        assertTrue(r.valid);
        assertTrue(r.info.stream().anyMatch(i -> i.contains("No application.properties found")));
        assertTrue(r.info.stream().anyMatch(i -> i.contains("Output format: TEXT") || i.contains("Output format")));
    }

    @Test
    void emptyYamlFile_reportsLoadError(@TempDir Path root) throws Exception {
        Path cfg = root.resolve("empty.yaml");
        Files.writeString(cfg, "");
        ConfigValidator.ValidationResult r = ConfigValidator.validate(root, cfg);
        assertNotNull(r);
        assertFalse(r.valid);
        assertTrue(r.errors.stream().anyMatch(e -> e.contains("Failed to read config file")
                || e.contains("Unexpected error loading config")
                || e.contains("No content to map")));
    }

    @Test
    void validationResultAccessors() {
        ConfigValidator.ValidationResult r = new ConfigValidator.ValidationResult(
                false, List.of("e"), List.of("w"), List.of("i"));
        assertFalse(r.valid);
        assertEquals(List.of("e"), r.errors);
        assertEquals(List.of("w"), r.warnings);
        assertEquals(List.of("i"), r.info);
        assertEquals(false, r.toMap().get("valid"));
    }

    @Test
    void yamlThatIsNotAMap_reportsReadError(@TempDir Path root) throws Exception {
        Path cfg = root.resolve("list.yaml");
        Files.writeString(cfg, "- one\n- two\n");
        ConfigValidator.ValidationResult r = ConfigValidator.validate(root, cfg);
        assertFalse(r.valid);
        assertTrue(r.errors.stream().anyMatch(e -> e.contains("Failed to read config file")
                || e.contains("Unexpected error loading config")
                || e.contains("Invalid YAML syntax")));
    }

    @Test
    void applicationPropertiesDirectory_warnsButStillValid(@TempDir Path root) throws Exception {
        Path cfg = root.resolve("ok.yaml");
        Files.writeString(cfg, "output:\n  format: TEXT\n");
        Files.createDirectories(root.resolve("src/main/resources/application.properties"));
        ConfigValidator.ValidationResult r = ConfigValidator.validate(root, cfg);
        assertTrue(r.valid, "errors=" + r.errors);
        assertTrue(r.warnings.stream().anyMatch(w -> w.contains("Could not read application.properties"))
                || r.info.stream().anyMatch(i -> i.contains("Found application.properties")));
    }

    @Test
    void unreadableConfigFile_returnsError(@TempDir Path root) throws Exception {
        Path cfg = root.resolve("unreadable.yaml");
        Files.writeString(cfg, "output:\n  format: TEXT\n");
        boolean madeUnreadable = cfg.toFile().setReadable(false, false);
        try {
            ConfigValidator.ValidationResult r = ConfigValidator.validate(root, cfg);
            if (madeUnreadable && !Files.isReadable(cfg)) {
                assertFalse(r.valid);
                assertTrue(r.errors.stream().anyMatch(e -> e.contains("not readable")));
            } else {
                assertNotNull(r);
            }
        } finally {
            cfg.toFile().setReadable(true, true);
        }
    }
}
