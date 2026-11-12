package com.backendmcp.property;

import com.backendmcp.analysis.OpenApiAnalyzer;
import com.backendmcp.model.OpenApiSpec;
import net.jqwik.api.*;
import org.assertj.core.api.Assertions;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Property-based tests for OpenApiAnalyzer.
 */
class OpenApiAnalyzerPropertyTest {

    private final OpenApiAnalyzer analyzer = new OpenApiAnalyzer();

    @Example
    void analyze_shouldReturnDefaultSpecForNonExistentFile() throws IOException {
        // Test with a path that won't exist and won't find any spec files
        Path nonExistent = Path.of("non/existent/path/openapi.yaml");
        
        OpenApiSpec spec = analyzer.analyze(nonExistent, Path.of("."));
        
        // Should return default spec when no spec files found
        assertThat(spec.openApiVersion()).isEqualTo("3.0.0");
        // Title may be from found spec or default
        assertThat(spec.infoVersion()).isEqualTo("1.0.0");
    }

    @Example
    void analyze_shouldReturnSpecForValidYamlFile() throws IOException {
        // Use a fixed test directory
        Path tempDir = Files.createTempDirectory("openapi-test-");
        try {
            // Create a valid OpenAPI spec file
            Path specFile = tempDir.resolve("openapi.yaml");
            String specContent = """
                openapi: 3.0.0
                info:
                  title: Test API
                  version: 1.0.0
                paths: {}
                components:
                  schemas: {}
                """;
            Files.writeString(specFile, specContent);
            
            OpenApiSpec spec = analyzer.analyze(specFile);
            
            assertThat(spec.openApiVersion()).isEqualTo("3.0.0");
            assertThat(spec.infoTitle()).isEqualTo("Test API");
            assertThat(spec.infoVersion()).isEqualTo("1.0.0");
        } finally {
            // Cleanup
            Files.walk(tempDir)
                .sorted((a, b) -> b.compareTo(a))
                .forEach(p -> {
                    try { Files.delete(p); } catch (IOException ignored) {}
                });
        }
    }

    @Example
    void analyze_shouldReturnSpecForValidJsonFile() throws IOException {
        Path tempDir = Files.createTempDirectory("openapi-test-");
        try {
            // Create a valid OpenAPI spec file in JSON format
            Path specFile = tempDir.resolve("openapi.json");
            String specContent = """
                {
                  "openapi": "3.0.0",
                  "info": {
                    "title": "Test API JSON",
                    "version": "2.0.0"
                  },
                  "paths": {}
                }
                """;
            Files.writeString(specFile, specContent);
            
            OpenApiSpec spec = analyzer.analyze(specFile);
            
            assertThat(spec.openApiVersion()).isEqualTo("3.0.0");
            assertThat(spec.infoTitle()).isEqualTo("Test API JSON");
            assertThat(spec.infoVersion()).isEqualTo("2.0.0");
        } finally {
            // Cleanup
            Files.walk(tempDir)
                .sorted((a, b) -> b.compareTo(a))
                .forEach(p -> {
                    try { Files.delete(p); } catch (IOException ignored) {}
                });
        }
    }
}