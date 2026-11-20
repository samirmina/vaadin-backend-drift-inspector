package com.backendmcp.analysis.actuator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ActuatorExposureAnalyzerTest {

    @Test
    void emptyProjectReportsMissingDependency(@TempDir Path root) {
        ActuatorExposureAnalyzer analyzer = new ActuatorExposureAnalyzer();
        ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult r = analyzer.analyze(root);
        assertNotNull(r);
        assertFalse(r.hasActuatorDep());
        assertTrue(r.totalFindings() >= 1);
        assertTrue(r.mediumCount() >= 1);
        assertTrue(r.toSummary().contains("Actuator Exposure"));
        assertFalse(r.hasCritical());
    }

    @Test
    void detectsActuatorDependencyAndMissingConfigs(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project><dependencies><dependency>spring-boot-starter-actuator</dependency></dependencies></project>");
        ActuatorExposureAnalyzer analyzer = new ActuatorExposureAnalyzer();
        ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.hasActuatorDep());
        assertFalse(r.hasExposureConfig());
        assertFalse(r.hasHealthConfig());
        assertFalse(r.hasInfoConfig());
        assertTrue(r.totalFindings() >= 1);
        assertTrue(r.lowCount() >= 1);
        assertTrue(r.toSummary().contains("MISSING_EXPOSURE_CONFIG") || r.toSummary().contains("MISSING"));
    }

    @Test
    void detectsExposureAndConfigsProperties(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project>spring-boot-starter-actuator</project>");
        Files.writeString(root.resolve("application.properties"),
                "management.endpoints.web.exposure.include=health,info\n" +
                "management.endpoint.health.show-details=always\n" +
                "management.endpoint.info.enabled=true\n");
        ActuatorExposureAnalyzer analyzer = new ActuatorExposureAnalyzer();
        ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.hasActuatorDep());
        assertTrue(r.hasExposureConfig());
        assertTrue(r.hasHealthConfig());
        assertTrue(r.hasInfoConfig());
        assertEquals(0, r.highCount());
        assertTrue(r.toSummary().contains("Has actuator dependency"));
    }

    @Test
    void detectsExposureConfigInYamlStyleContent(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("build.gradle"), "spring-boot-starter-actuator");
        // Analyzer matches config keys as substrings/patterns in file content.
        Files.writeString(root.resolve("application.yml"),
                "management.endpoints.web.exposure.include=health\n" +
                "management.endpoint.health.show-details=always\n" +
                "management.endpoint.info.enabled=true\n");
        ActuatorExposureAnalyzer analyzer = new ActuatorExposureAnalyzer();
        ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.hasActuatorDep());
        assertTrue(r.hasExposureConfig());
        assertTrue(r.hasHealthConfig());
        assertTrue(r.hasInfoConfig());
        assertNotNull(r.findings());
        assertTrue(r.toSummary().contains("Exposed endpoints"));
    }

    @Test
    void findingAccessorsWork() {
        ActuatorExposureAnalyzer.ActuatorExposureFinding f = new ActuatorExposureAnalyzer.ActuatorExposureFinding(
                "R", "Critical", "p", "d", "rec");
        assertEquals("R", f.ruleId());
        assertEquals("Critical", f.severity());
        assertEquals("p", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
    }

    @Test
    void resultCountsAndSummary() {
        ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult r = new ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult(
                java.util.List.of(new ActuatorExposureAnalyzer.ActuatorExposureFinding("X", "High", "f", "d", "r")),
                1, 1, true, true, true, true);
        assertEquals(1, r.totalFindings());
        assertEquals(0, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(0, r.mediumCount());
        assertEquals(0, r.lowCount());
        assertEquals(1, r.exposedEndpointCount());
        assertEquals(1, r.sensitiveEndpointCount());
        assertTrue(r.hasActuatorDep());
        assertTrue(r.hasExposureConfig());
        assertTrue(r.hasHealthConfig());
        assertTrue(r.hasInfoConfig());
        assertFalse(r.hasCritical());
        assertTrue(r.hasHigh());
        assertTrue(r.toSummary().contains("High"));
    }
}
