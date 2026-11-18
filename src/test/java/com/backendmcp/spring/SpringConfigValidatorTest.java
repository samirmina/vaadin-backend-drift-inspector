package com.backendmcp.spring;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SpringConfigValidatorTest {

    @TempDir
    Path tempDir;

    private SpringConfigValidator validator;

    @BeforeEach
    void setUp() throws Exception {
        createTestProject();
        validator = new SpringConfigValidator();
    }

    private void createTestProject() throws Exception {
        Path resources = tempDir.resolve("src/main/resources");
        Files.createDirectories(resources);

        Files.writeString(resources.resolve("application.yml"), """
            server:
              port: 8080
            spring:
              application:
                name: test-app
              datasource:
                url: jdbc:h2:mem:testdb
                username: sa
                password: 
            app:
              name: "Test App"
              version: 1
              features:
                enable-new-api: false
                enable-metrics: true
            """);
    }

    @Test
    void shouldValidateValidConfig() {
        SpringConfigValidator.ConfigValidationResult result = validator.validate(tempDir, "");

        assertTrue(result.valid(), "Valid config should pass validation");
        assertTrue(result.errors().isEmpty(), "Should have no errors");
    }

    @Test
    void shouldDetectUnknownProperties() throws Exception {
        // Add unknown property
        Path config = tempDir.resolve("src/main/resources/application.yml");
        String content = Files.readString(config) + "\nunknown-property: value\n";
        Files.writeString(config, content);

        SpringConfigValidator.ConfigValidationResult result = validator.validate(tempDir, "");

        assertFalse(result.unknownProperties().isEmpty(), "Should detect unknown property");
        assertTrue(result.unknownProperties().stream()
            .anyMatch(p -> p.contains("unknown-property")), "Should report unknown-property");
    }

    @Test
    void shouldHandleMissingConfigFile() throws Exception {
        Path emptyDir = tempDir.resolve("empty");
        Files.createDirectories(emptyDir);

        SpringConfigValidator.ConfigValidationResult result = validator.validate(emptyDir, "");

        assertFalse(result.valid(), "Missing config should be invalid");
        assertTrue(result.errors().stream()
            .anyMatch(e -> e.contains("No application.yml")), "Should report missing config");
    }

    @Test
    void shouldSupportProfileSpecificConfig() throws Exception {
        Path resources = tempDir.resolve("src/main/resources");
        Files.writeString(resources.resolve("application-dev.yml"), """
            spring:
              datasource:
                url: jdbc:h2:mem:devdb
            """);

        SpringConfigValidator.ConfigValidationResult result = validator.validate(tempDir, "dev");

        assertTrue(result.valid(), "Profile-specific config should be valid");
    }
}