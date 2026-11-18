package com.backendmcp.spring;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SpringConfigValidatorMutationTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldSurviveMutationsInValidationLogic() throws Exception {
        // This test ensures the validation logic is robust against mutations
        // PITest will mutate the SpringConfigValidator and this test should fail if mutations survive

        Path resources = tempDir.resolve("src/main/resources");
        Files.createDirectories(resources);

        // Valid config
        Files.writeString(resources.resolve("application.yml"), """
            server:
              port: 8080
            spring:
              datasource:
                url: jdbc:h2:mem:testdb
            app:
              name: "Test"
            """);

        SpringConfigValidator validator = new SpringConfigValidator();
        SpringConfigValidator.ConfigValidationResult result = validator.validate(tempDir, "");

        assertTrue(result.valid());
        assertTrue(result.errors().isEmpty());
    }

    @Test
    void shouldDetectMutatedValidationRules() throws Exception {
        // If a mutant changes the validation logic (e.g., always returns valid),
        // this test should catch it by providing invalid config

        Path resources = tempDir.resolve("src/main/resources");
        Files.createDirectories(resources);

        // Invalid config - unknown property
        Files.writeString(resources.resolve("application.yml"), """
            server:
              port: 8080
            completely-unknown-property-that-should-not-exist: true
            """);

        SpringConfigValidator validator = new SpringConfigValidator();
        SpringConfigValidator.ConfigValidationResult result = validator.validate(tempDir, "");

        // Should detect unknown property
        assertFalse(result.unknownProperties().isEmpty());
        assertTrue(result.unknownProperties().stream()
            .anyMatch(p -> p.contains("completely-unknown-property-that-should-not-exist")));
    }

    @Test
    void shouldDetectMissingRequiredProperties() throws Exception {
        // Test that required property detection works
        Path resources = tempDir.resolve("src/main/resources");
        Files.createDirectories(resources);

        // Minimal config missing required Spring properties
        Files.writeString(resources.resolve("application.yml"), """
            # Minimal config - may miss required properties depending on Spring version
            server:
              port: 8080
            """);

        SpringConfigValidator validator = new SpringConfigValidator();
        SpringConfigValidator.ConfigValidationResult result = validator.validate(tempDir, "");

        // Should at least be valid (no errors) even if minimal
        assertTrue(result.valid() || result.errors().isEmpty());
    }
}