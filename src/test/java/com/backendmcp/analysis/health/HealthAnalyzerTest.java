package com.backendmcp.analysis.health;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class HealthAnalyzerTest {

    @Test
    void emptyProjectReportsMissingDependency(@TempDir Path root) {
        HealthAnalyzer analyzer = new HealthAnalyzer();
        HealthAnalyzer.HealthAnalysisResult r = analyzer.analyze(root);
        assertNotNull(r);
        assertFalse(r.hasActuatorDep());
        assertTrue(r.totalFindings() >= 1);
        assertTrue(r.mediumCount() >= 1);
        assertTrue(r.toSummary().contains("Health Analysis"));
        assertFalse(r.hasCritical());
        assertFalse(r.hasHigh());
    }

    @Test
    void actuatorDependencyWithoutConfigsAndIndicators(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "spring-boot-starter-actuator");
        HealthAnalyzer analyzer = new HealthAnalyzer();
        HealthAnalyzer.HealthAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.hasActuatorDep());
        assertFalse(r.hasHealthIndicator());
        assertFalse(r.hasManagementEndpointsConfig());
        assertFalse(r.hasHealthEndpointConfig());
        assertFalse(r.hasEndpointExposureConfig());
        assertTrue(r.totalFindings() >= 1);
        assertTrue(r.lowCount() >= 1);
    }

    @Test
    void detectsConfigsAndCustomIndicator(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("build.gradle"), "implementation 'org.springframework.boot:spring-boot-starter-actuator'");
        Files.writeString(root.resolve("application.properties"),
                "management.endpoints.web.exposure.include=health,info\n" +
                "management.endpoint.health.show-details=always\n");
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("MyHealth.java"),
                "import org.springframework.boot.actuate.health.HealthIndicator;\n" +
                "public class MyHealth implements HealthIndicator {}\n");
        HealthAnalyzer analyzer = new HealthAnalyzer();
        HealthAnalyzer.HealthAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.hasActuatorDep());
        assertTrue(r.hasManagementEndpointsConfig());
        assertTrue(r.hasHealthEndpointConfig());
        assertTrue(r.hasEndpointExposureConfig());
        assertTrue(r.hasHealthIndicator());
        assertTrue(r.customHealthIndicatorCount() >= 1);
        assertTrue(r.toSummary().contains("Custom HealthIndicators"));
    }

    @Test
    void yamlFileWithConfigKeysDetected(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "spring-boot-starter-actuator");
        // Analyzer matches config key substrings in file content.
        Files.writeString(root.resolve("application.yaml"),
                "management.endpoints.web.exposure.include=health\n" +
                "management.endpoint.health.show-details=always\n");
        HealthAnalyzer analyzer = new HealthAnalyzer();
        HealthAnalyzer.HealthAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.hasActuatorDep());
        assertTrue(r.hasManagementEndpointsConfig());
        assertTrue(r.hasHealthEndpointConfig());
        assertTrue(r.hasEndpointExposureConfig());
    }

    @Test
    void findingAndResultAccessors() {
        HealthAnalyzer.HealthFinding f = new HealthAnalyzer.HealthFinding("R", "Critical", "fp", "d", "rec");
        assertEquals("R", f.ruleId());
        assertEquals("Critical", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        HealthAnalyzer.HealthAnalysisResult r = new HealthAnalyzer.HealthAnalysisResult(
                java.util.List.of(f), 1, 2, true, true, true, true, true);
        assertEquals(1, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(0, r.highCount());
        assertEquals(0, r.mediumCount());
        assertEquals(0, r.lowCount());
        assertEquals(1, r.customHealthIndicatorCount());
        assertEquals(2, r.sensitiveEndpointCount());
        assertTrue(r.hasActuatorDep());
        assertTrue(r.hasHealthIndicator());
        assertTrue(r.hasManagementEndpointsConfig());
        assertTrue(r.hasHealthEndpointConfig());
        assertTrue(r.hasEndpointExposureConfig());
        assertTrue(r.hasCritical());
        assertFalse(r.hasHigh());
        assertTrue(r.toSummary().contains("R"));
    }
}
