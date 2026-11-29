package com.backendmcp.platform;

import com.backendmcp.model.DriftReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;

class PlatformAnalyzerSurvivorTest {
    @TempDir Path tempDir;

    @Test
    void generateJsonReportUsesCache() throws Exception {
        Path backend = tempDir.resolve("backend");
        Files.createDirectories(backend);
        Files.writeString(backend.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>x</groupId><artifactId>a</artifactId><version>1</version></project>");
        PlatformAnalyzer analyzer = PlatformAnalyzer.forBackend(backend).build();
        DriftReport report = new DriftReport(List.of(), List.of(), List.of(), List.of(), null, List.of(), null, new com.backendmcp.model.Summary(0,0,0,0,0,0,0,0,0,0,0,0,""));
        var f = PlatformAnalyzer.class.getDeclaredField("analysisCache");
        f.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<String,Object> cache = (Map<String,Object>) f.get(analyzer);
        cache.put("driftReport", report);
        String json = analyzer.generateJsonReport();
        assertThat(json).isNotNull();
        assertThat(json).isNotEqualTo("{}");
        assertThat(json).contains("orphanedVaadinBindings");
        assertThat(json).contains("\"summary\"");
    }

    @Test
    void collectCoverageFindsJacocoFiles() throws Exception {
        Path backend = tempDir.resolve("backend");
        Files.createDirectories(backend.resolve("target/site/jacoco"));
        Files.writeString(backend.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>x</groupId><artifactId>a</artifactId><version>1</version></project>");
        Files.writeString(backend.resolve("target/jacoco.exec"), "dummy");
        Files.writeString(backend.resolve("target/site/jacoco/jacoco.xml"), "<report/>");
        Path vaadin = tempDir.resolve("vaadin");
        Files.createDirectories(vaadin.resolve("target"));
        Files.writeString(vaadin.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>x</groupId><artifactId>v</artifactId><version>1</version></project>");
        Files.writeString(vaadin.resolve("target/jacoco.exec"), "dummy");
        PlatformAnalyzer analyzer = PlatformAnalyzer.forBackend(backend).vaadinRoot(vaadin).build();
        var m = PlatformAnalyzer.class.getDeclaredMethod("collectCoverage", Map.class);
        m.setAccessible(true);
        java.util.HashMap<String,Object> results = new java.util.HashMap<>();
        m.invoke(analyzer, results);
        assertThat(results).containsKey("jacocoExec");
        assertThat(results).containsKey("jacocoReport");
        assertThat(results).containsKey("vaadinJacocoExec");
    }

    @Test
    void generateJsonReportNoVaadinNoCacheReturnsEmpty() throws Exception {
        Path backend = tempDir.resolve("backend");
        Files.createDirectories(backend);
        Files.writeString(backend.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>x</groupId><artifactId>a</artifactId><version>1</version></project>");
        PlatformAnalyzer analyzer = PlatformAnalyzer.forBackend(backend).build();
        String json = analyzer.generateJsonReport();
        assertThat(json).isEqualTo("{}");
    }
}
