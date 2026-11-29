package com.backendmcp.platform;

import com.backendmcp.model.DriftReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;

class PlatformAnalyzerKill3Test {
    @TempDir Path tempDir;

    @Test
    void generateJsonReportWithVaadinAndNoCacheGeneratesReport(@TempDir Path temp) throws Exception {
        Path backend = temp.resolve("backend");
        Path vaadin = temp.resolve("vaadin");
        Files.createDirectories(backend.resolve("src/main/java"));
        Files.createDirectories(vaadin.resolve("src/main/java"));
        Files.writeString(backend.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>x</groupId><artifactId>b</artifactId><version>1</version></project>");
        Files.writeString(vaadin.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>x</groupId><artifactId>v</artifactId><version>1</version></project>");
        PlatformAnalyzer analyzer = PlatformAnalyzer.forBackend(backend).vaadinRoot(vaadin).build();
        String json = analyzer.generateJsonReport();
        assertThat(json).isNotNull();
        assertThat(json).contains("orphanedVaadinBindings");
    }

    @Test
    void collectCoverageWithoutFilesLeavesResultsUnchanged() throws Exception {
        Path backend = tempDir.resolve("backend");
        Files.createDirectories(backend);
        Files.writeString(backend.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>x</groupId><artifactId>a</artifactId><version>1</version></project>");
        PlatformAnalyzer analyzer = PlatformAnalyzer.forBackend(backend).build();
        Method m = PlatformAnalyzer.class.getDeclaredMethod("collectCoverage", Map.class);
        m.setAccessible(true);
        Map<String,Object> results = new HashMap<>();
        m.invoke(analyzer, results);
        assertThat(results).doesNotContainKey("jacocoExec");
        assertThat(results).doesNotContainKey("jacocoReport");
    }

    @Test
    void collectCoverageWithVaadinButNoVaadinExecOnlyAddsBackend() throws Exception {
        Path backend = tempDir.resolve("backend2");
        Path vaadin = tempDir.resolve("vaadin2");
        Files.createDirectories(backend.resolve("target/site/jacoco"));
        Files.createDirectories(vaadin.resolve("target"));
        Files.writeString(backend.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>x</groupId><artifactId>b</artifactId><version>1</version></project>");
        Files.writeString(vaadin.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>x</groupId><artifactId>v</artifactId><version>1</version></project>");
        Files.writeString(backend.resolve("target/jacoco.exec"), "x");
        Files.writeString(backend.resolve("target/site/jacoco/jacoco.xml"), "<report/>");
        PlatformAnalyzer analyzer = PlatformAnalyzer.forBackend(backend).vaadinRoot(vaadin).build();
        Method m = PlatformAnalyzer.class.getDeclaredMethod("collectCoverage", Map.class);
        m.setAccessible(true);
        Map<String,Object> results = new HashMap<>();
        m.invoke(analyzer, results);
        assertThat(results).containsKey("jacocoExec").containsKey("jacocoReport");
        assertThat(results).doesNotContainKey("vaadinJacocoExec");
    }
}
