package com.backendmcp.verification;

import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DeadCodeAutoPRTest {

    @Test
    void configAndResultRecords() {
        DeadCodeAutoPR.PRConfig cfg = new DeadCodeAutoPR.PRConfig();
        assertFalse(cfg.autoDelete());
        assertNull(cfg.githubToken());
        assertEquals("main", cfg.baseBranch());
        assertEquals(Set.of(), cfg.excludePatterns());

        DeadCodeAutoPR.PRConfig custom = new DeadCodeAutoPR.PRConfig(true, "tok", "develop", Set.of("x"));
        assertTrue(custom.autoDelete());
        assertEquals("tok", custom.githubToken());
        assertEquals("develop", custom.baseBranch());
        assertEquals(Set.of("x"), custom.excludePatterns());

        DeadCodeAutoPR.PRResult ok = new DeadCodeAutoPR.PRResult(true, "url", "msg");
        assertTrue(ok.success());
        assertEquals("url", ok.prUrl());
        assertEquals("msg", ok.message());
    }

    @Test
    void generateReport_noJacoco_includesErrorAndSummary(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>x</artifactId></project>");
        TargetProject project = TargetProject.discover(root).orElseThrow();
        DeadCodeAutoPR pr = new DeadCodeAutoPR(project);
        String report = pr.generateReport();
        assertNotNull(report);
        assertTrue(report.contains("Dead Code Analysis Report"));
        assertTrue(report.contains("Dead Classes: 0") || report.contains("Dead Classes"));
        assertTrue(report.contains("Coverage") || report.contains("Summary"));
    }

    @Test
    void generatePR_noJacoco_returnsErrorWithoutGit(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>x</artifactId></project>");
        TargetProject project = TargetProject.discover(root).orElseThrow();
        DeadCodeAutoPR pr = new DeadCodeAutoPR(project, new DeadCodeAutoPR.PRConfig());
        DeadCodeAutoPR.PRResult result = pr.generatePR();
        assertNotNull(result);
        assertFalse(result.success());
        assertNull(result.prUrl());
        assertTrue(result.message().contains("Error:") || result.message().contains("No JaCoCo report"));
    }

    @Test
    void generatePR_fullCoverageNoDeadCode_returnsNoPrNeeded(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>x</artifactId></project>");
        Path jacocoDir = root.resolve("target/site/jacoco");
        Files.createDirectories(jacocoDir);
        Files.writeString(jacocoDir.resolve("jacoco.xml"), fullCoverageJacocoXml());
        TargetProject project = TargetProject.discover(root).orElseThrow();
        DeadCodeAutoPR pr = new DeadCodeAutoPR(project);
        DeadCodeAutoPR.PRResult result = pr.generatePR();
        assertNotNull(result);
        assertTrue(result.success(), "message=" + result.message());
        assertNull(result.prUrl());
        assertTrue(result.message().contains("No dead code found") || result.message().contains("no PR needed"));
    }

    @Test
    void generateReport_fullCoverage_listsZeroDeadItems(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>x</artifactId></project>");
        Path jacocoDir = root.resolve("target/site/jacoco");
        Files.createDirectories(jacocoDir);
        Files.writeString(jacocoDir.resolve("jacoco.xml"), fullCoverageJacocoXml());
        TargetProject project = TargetProject.discover(root).orElseThrow();
        DeadCodeAutoPR pr = new DeadCodeAutoPR(project);
        String report = pr.generateReport();
        assertTrue(report.contains("Dead Classes: 0"));
        assertTrue(report.contains("Dead Methods: 0"));
        assertTrue(report.contains("Dead Lines: 0"));
        assertTrue(report.contains("Class Coverage: 100.0%") || report.contains("100.0%"));
        assertFalse(report.contains("### Dead Classes"));
        assertFalse(report.contains("### Dead Methods"));
        assertFalse(report.contains("### Dead Lines"));
    }

    private static String fullCoverageJacocoXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<report name=\"t\">\n" +
                "  <package name=\"com/example\">\n" +
                "    <class name=\"com/example/App\">\n" +
                "      <method name=\"run\" desc=\"()V\">\n" +
                "        <counter type=\"METHOD\" missed=\"0\" covered=\"1\"/>\n" +
                "      </method>\n" +
                "      <line nr=\"10\" mi=\"0\" ci=\"1\" mb=\"0\" cb=\"0\"/>\n" +
                "      <counter type=\"CLASS\" missed=\"0\" covered=\"1\"/>\n" +
                "    </class>\n" +
                "  </package>\n" +
                "</report>\n";
    }
}
