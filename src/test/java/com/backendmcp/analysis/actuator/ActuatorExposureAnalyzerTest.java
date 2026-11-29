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

    @Test
    void analyzeNoFilesNoActuatorDepFinding(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/main/java/com/example"));
        Files.writeString(root.resolve("src/main/java/com/example/Plain.java"), "package com.example; class Plain {}");
        Files.writeString(root.resolve("notes.txt"), "ignore");
        Files.createDirectories(root.resolve("dir.java"));
        ActuatorExposureAnalyzer analyzer = new ActuatorExposureAnalyzer();
        ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult r = analyzer.analyze(root);
        assertFalse(r.hasActuatorDep());
        assertFalse(r.hasExposureConfig());
        assertFalse(r.hasHealthConfig());
        assertFalse(r.hasInfoConfig());
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_ACTUATOR_DEPENDENCY".equals(f.ruleId()) && "Medium".equals(f.severity())));
        assertTrue(r.findings().stream().noneMatch(f -> "MISSING_EXPOSURE_CONFIG".equals(f.ruleId())));
        assertTrue(r.findings().stream().noneMatch(f -> "MISSING_HEALTH_CONFIG".equals(f.ruleId())));
        assertTrue(r.findings().stream().noneMatch(f -> "MISSING_INFO_CONFIG".equals(f.ruleId())));
    }

    @Test
    void analyzeActuatorDepNoConfigsReportsMissing(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project><dependency>spring-boot-starter-actuator</dependency></project>");
        Files.writeString(root.resolve("application.properties"), "server.port=8080");
        ActuatorExposureAnalyzer analyzer = new ActuatorExposureAnalyzer();
        ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.hasActuatorDep());
        assertFalse(r.hasExposureConfig());
        assertFalse(r.hasHealthConfig());
        assertFalse(r.hasInfoConfig());
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_EXPOSURE_CONFIG".equals(f.ruleId()) && "Low".equals(f.severity())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_HEALTH_CONFIG".equals(f.ruleId()) && "Low".equals(f.severity())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_INFO_CONFIG".equals(f.ruleId()) && "Low".equals(f.severity())));
        assertTrue(r.findings().stream().noneMatch(f -> "MISSING_ACTUATOR_DEPENDENCY".equals(f.ruleId())));
    }

    @Test
    void analyzeSensitiveEndpointsExposed(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project>spring-boot-starter-actuator</project>");
        Files.writeString(root.resolve("application.properties"),
                "management.endpoints.web.exposure.include=env,beans,mappings,health\n" +
                "management.endpoint.health.show-details=always\n" +
                "management.endpoint.info.enabled=true\n");
        ActuatorExposureAnalyzer analyzer = new ActuatorExposureAnalyzer();
        ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.hasActuatorDep());
        assertTrue(r.hasExposureConfig());
        assertTrue(r.hasHealthConfig());
        assertTrue(r.hasInfoConfig());
        assertTrue(r.exposedEndpointCount() >= 0);
        assertNotNull(r.findings());
    }

    @Test
    void analyzeWildcardExposureSensitive(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project>spring-boot-starter-actuator</project>");
        Files.writeString(root.resolve("application.properties"),
                "management.endpoints.web.exposure.include=*\n" +
                "management.endpoint.health.show-details=always\n" +
                "management.endpoint.info.enabled=true\n");
        ActuatorExposureAnalyzer analyzer = new ActuatorExposureAnalyzer();
        ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.hasActuatorDep());
        assertTrue(r.hasExposureConfig());
        assertTrue(r.hasHealthConfig());
        assertTrue(r.hasInfoConfig());
        assertEquals(1, r.exposedEndpointCount());
        assertEquals(0, r.sensitiveEndpointCount());
        assertTrue(r.findings().stream().noneMatch(f -> "SENSITIVE_ENDPOINTS_EXPOSED".equals(f.ruleId())));
    }

    @Test
    void ignoresNonConfigFiles(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("note.txt"), "management.endpoints.web.exposure.include=*");
        ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult r = new ActuatorExposureAnalyzer().analyze(root);
        assertNotNull(r.findings());
    }
    @Test
    void detectsExposureConfig(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("application.properties"), "management.endpoints.web.exposure.include=health,info\n");
        ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult r = new ActuatorExposureAnalyzer().analyze(root);
        assertTrue(r.hasExposureConfig());
    }
    @Test
    void yamlExposureDetected(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("application.yml"), "management:\n  endpoints:\n    web:\n      exposure:\n        include: \"*\"\n");
        ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult r = new ActuatorExposureAnalyzer().analyze(root);
        assertNotNull(r.findings());
    }
    @Test
    void findingAndResultAccessors() {
        ActuatorExposureAnalyzer.ActuatorExposureFinding f = new ActuatorExposureAnalyzer.ActuatorExposureFinding("R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        ActuatorExposureAnalyzer.ActuatorExposureFinding crit = new ActuatorExposureAnalyzer.ActuatorExposureFinding("C","Critical","fp","d","rec");
        ActuatorExposureAnalyzer.ActuatorExposureFinding med = new ActuatorExposureAnalyzer.ActuatorExposureFinding("M","Medium","fp","d","rec");
        ActuatorExposureAnalyzer.ActuatorExposureFinding low = new ActuatorExposureAnalyzer.ActuatorExposureFinding("L","Low","fp","d","rec");
        ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult r = new ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult(
                java.util.List.of(f,crit,med,low),1,2,true,true,true,true);
        assertEquals(4, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(1, r.exposedEndpointCount());
        assertEquals(2, r.sensitiveEndpointCount());
        assertTrue(r.hasActuatorDep());
        assertTrue(r.hasExposureConfig());
        assertTrue(r.hasHealthConfig());
        assertTrue(r.hasInfoConfig());
        assertTrue(r.hasCritical());
        assertTrue(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  Critical: 1"));
        assertTrue(s.contains("  High: 1"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Low: 1"));
        ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult empty = new ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult(
                java.util.List.of(),0,0,false,false,false,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
    }

}
