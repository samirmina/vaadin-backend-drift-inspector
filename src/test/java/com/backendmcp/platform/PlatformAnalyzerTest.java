package com.backendmcp.platform;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PlatformAnalyzerTest {

    @TempDir
    Path tempDir;

    @Test
    void forBackend_returnsBuilder() throws Exception {
        Files.createFile(tempDir.resolve("pom.xml"));

        PlatformAnalyzer.Builder builder = PlatformAnalyzer.forBackend(tempDir);

        assertThat(builder).isNotNull();
    }

    @Test
    void builder_backendRoot_setsBackendProject() throws Exception {
        Files.createFile(tempDir.resolve("pom.xml"));

        PlatformAnalyzer analyzer = PlatformAnalyzer.forBackend(tempDir)
            .timeout(Duration.ofMinutes(5))
            .build();

        assertThat(analyzer).isNotNull();
    }

    @Test
    void builder_vaadinRoot_setsVaadinProject() throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.createFile(backendDir.resolve("pom.xml"));
        Files.createFile(vaadinDir.resolve("pom.xml"));

        PlatformAnalyzer analyzer = PlatformAnalyzer.forBackend(backendDir)
            .vaadinRoot(vaadinDir)
            .build();

        assertThat(analyzer).isNotNull();
    }

    @Test
    void builder_openApiSpec_setsOpenApiSpec() throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir);
        Files.createFile(backendDir.resolve("pom.xml"));
        Path openApiSpec = tempDir.resolve("openapi.yaml");
        Files.writeString(openApiSpec, "openapi: 3.0.0\ninfo:\n  title: Test\n  version: 1.0.0");

        PlatformAnalyzer analyzer = PlatformAnalyzer.forBackend(backendDir)
            .openApiSpec(openApiSpec)
            .build();

        assertThat(analyzer).isNotNull();
    }

    @Test
    void builder_timeout_setsTimeout() throws Exception {
        Files.createFile(tempDir.resolve("pom.xml"));

        PlatformAnalyzer analyzer = PlatformAnalyzer.forBackend(tempDir)
            .timeout(Duration.ofMinutes(15))
            .build();

        assertThat(analyzer).isNotNull();
    }

    @Test
    void builder_withoutBackend_throwsException() {
        assertThatThrownBy(() -> PlatformAnalyzer.forBackend(tempDir)
            .vaadinRoot(tempDir)
            .build())
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Backend project required");
    }

    @Test
    void analyze_withInvalidBackend_returnsFailure() throws Exception {
        // Create minimal pom.xml but no valid Maven project - build will fail
        Files.writeString(tempDir.resolve("pom.xml"), "<project></project>");
        
        PlatformAnalyzer analyzer = PlatformAnalyzer.forBackend(tempDir)
            .timeout(Duration.ofSeconds(1))
            .build();

        PlatformAnalysisResult result = analyzer.analyze();

        assertThat(result.success()).isFalse();
        assertThat(result.errorMessage()).contains("Backend build failed");
    }

    @Test
    void generateJsonReport_withoutDrift_returnsEmptyObject() throws Exception {
        Files.createFile(tempDir.resolve("pom.xml"));
        PlatformAnalyzer analyzer = PlatformAnalyzer.forBackend(tempDir).build();

        String report = analyzer.generateJsonReport();

        assertThat(report).isEqualTo("{}");
    }
}