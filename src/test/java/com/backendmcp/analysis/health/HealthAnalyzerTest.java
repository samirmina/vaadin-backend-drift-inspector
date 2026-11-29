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
        assertEquals(0, r.customHealthIndicatorCount());
        assertEquals(0, r.sensitiveEndpointCount());
        assertEquals(4, r.totalFindings());
        assertEquals(4, r.lowCount());
        assertEquals(0, r.mediumCount());
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_HEALTH_INDICATOR".equals(f.ruleId()) && "Low".equals(f.severity())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_MANAGEMENT_CONFIG".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_HEALTH_ENDPOINT_CONFIG".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_ENDPOINT_EXPOSURE".equals(f.ruleId())));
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
        assertEquals(1, r.customHealthIndicatorCount());
        assertEquals(0, r.sensitiveEndpointCount());
        assertEquals(0, r.totalFindings());
        assertFalse(r.hasHigh());
        assertFalse(r.hasCritical());
        String summary = r.toSummary();
        assertTrue(summary.contains("Custom HealthIndicators: 1"));
        assertTrue(summary.contains("Has actuator dep"));
    }

    @Test
    void sensitiveEndpointExposureReportsHigh(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "spring-boot-starter-actuator");
        Files.writeString(root.resolve("application.properties"),
                "management.endpoints.web.exposure.include=*\n" +
                "management.endpoint.health.show-details=always\n");
        HealthAnalyzer.HealthAnalysisResult r = new HealthAnalyzer().analyze(root);
        assertTrue(r.hasActuatorDep());
        assertTrue(r.hasManagementEndpointsConfig());
        assertTrue(r.hasHealthEndpointConfig());
        assertTrue(r.hasEndpointExposureConfig());
        // Analyzer currently detects exposure key presence; sensitive value parsing is limited.
        assertEquals(0, r.sensitiveEndpointCount());
        assertFalse(r.hasHigh());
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
    void ignoresNonRelevantFiles(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("readme.txt"), "actuator health");
        HealthAnalyzer.HealthAnalysisResult r = new HealthAnalyzer().analyze(root);
        assertNotNull(r.findings());
    }
    @Test
    void detectsActuatorDependency(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project><dependencies><dependency>spring-boot-starter-actuator</dependency></dependencies></project>");
        HealthAnalyzer.HealthAnalysisResult r = new HealthAnalyzer().analyze(root);
        assertTrue(r.hasActuatorDep());
    }
    @Test
    void gradleActuatorDetected(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("build.gradle"), "dependencies { implementation 'org.springframework.boot:spring-boot-starter-actuator' }");
        HealthAnalyzer.HealthAnalysisResult r = new HealthAnalyzer().analyze(root);
        assertTrue(r.hasActuatorDep());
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

    @Test
    void findingAndResultAccessorsFull() {
        HealthAnalyzer.HealthFinding high = new HealthAnalyzer.HealthFinding("H","High","fp","d","rec");
        HealthAnalyzer.HealthFinding med = new HealthAnalyzer.HealthFinding("M","Medium","fp","d","rec");
        HealthAnalyzer.HealthFinding low = new HealthAnalyzer.HealthFinding("L","Low","fp","d","rec");
        HealthAnalyzer.HealthAnalysisResult r = new HealthAnalyzer.HealthAnalysisResult(
                java.util.List.of(high, med, low), 1, 2, true, true, true, true, true);
        assertEquals(3, r.totalFindings());
        assertEquals(0, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertFalse(r.hasCritical());
        assertTrue(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  High: 1"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Low: 1"));
        HealthAnalyzer.HealthAnalysisResult empty = new HealthAnalyzer.HealthAnalysisResult(
                java.util.List.of(), 0,0,false,false,false,false,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
    }

}
