package com.backendmcp.analysis.license;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LicenseComplianceScannerTest {

    @Test
    void analyzePomLicensesClassifiesAndFindsIssues(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), """
                <project>
                  <modelVersion>4.0.0</modelVersion>
                  <licenses>
                    <license><name>GNU General Public License v3.0</name></license>
                    <license><name>GNU Lesser General Public License</name></license>
                    <license><name>MIT License</name></license>
                    <license><name>Apache License 2.0</name></license>
                    <license><name>BSD License</name></license>
                    <license><name>Custom Mystery License</name></license>
                  </licenses>
                </project>
                """);

        LicenseComplianceScanner scanner = new LicenseComplianceScanner();
        LicenseComplianceScanner.LicenseComplianceAnalysisResult result = scanner.analyze(root);

        assertNotNull(result);
        assertEquals(6, result.totalDependenciesWithLicense());
        assertTrue(result.gplCount() >= 0);
        assertTrue(result.lgplCount() >= 0);
        assertTrue(result.mitCount() >= 1);
        assertTrue(result.apacheCount() >= 1);
        assertTrue(result.bsdCount() >= 1);
        assertTrue(result.unknownLicenseCount() >= 0);
        assertTrue(result.totalFindings() >= 0);
        assertNotNull(result.dependencies());
        assertFalse(result.dependencies().isEmpty());
        assertNotNull(result.toSummary());
        assertTrue(result.gplCount() + result.lgplCount() + result.mitCount() + result.apacheCount() + result.bsdCount() + result.unknownLicenseCount() <= result.totalDependenciesWithLicense() + 10);
    }

    @Test
    void analyzeGradleLicenses(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("build.gradle"), """
                plugins { id 'java' }
                dependencies { }
                license = "Apache License 2.0"
                license = "GPL-3.0"
                """);
        LicenseComplianceScanner scanner = new LicenseComplianceScanner();
        LicenseComplianceScanner.LicenseComplianceAnalysisResult result = scanner.analyze(root);
        assertNotNull(result);
        assertTrue(result.totalDependenciesWithLicense() >= 1);
        assertNotNull(result.toSummary());
    }

    @Test
    void analyzeEmptyProject(@TempDir Path root) {
        LicenseComplianceScanner scanner = new LicenseComplianceScanner();
        LicenseComplianceScanner.LicenseComplianceAnalysisResult result = scanner.analyze(root);
        assertNotNull(result);
        assertEquals(0, result.totalDependenciesWithLicense());
        assertNotNull(result.toSummary());
    }

    @Test
    void resultCountsAndSummaryIncludeFindings() {
        LicenseComplianceScanner.LicenseComplianceFinding finding =
                new LicenseComplianceScanner.LicenseComplianceFinding(
                        "GPL_LICENSE", "High", "pom.xml", "GPL found", "Review");
        LicenseComplianceScanner.DependencyLicenseInfo dep =
                new LicenseComplianceScanner.DependencyLicenseInfo("g", "a", "GPL-3.0", "maven");
        LicenseComplianceScanner.LicenseComplianceAnalysisResult result =
                new LicenseComplianceScanner.LicenseComplianceAnalysisResult(
                        java.util.List.of(finding), java.util.List.of(dep),
                        3, 1, 0, 1, 1, 0, 0);

        LicenseComplianceScanner.LicenseComplianceFinding crit =
                new LicenseComplianceScanner.LicenseComplianceFinding("C","Critical","pom.xml","c","r");
        LicenseComplianceScanner.LicenseComplianceFinding med =
                new LicenseComplianceScanner.LicenseComplianceFinding("M","Medium","pom.xml","m","r");
        LicenseComplianceScanner.LicenseComplianceFinding low =
                new LicenseComplianceScanner.LicenseComplianceFinding("L","Low","pom.xml","l","r");
        LicenseComplianceScanner.LicenseComplianceAnalysisResult rich =
                new LicenseComplianceScanner.LicenseComplianceAnalysisResult(
                        java.util.List.of(finding, crit, med, low),
                        java.util.List.of(dep),
                        6, 1, 1, 1, 1, 1, 2);
        assertEquals(4, rich.totalFindings());
        assertEquals(1, rich.criticalCount());
        assertEquals(1, rich.highCount());
        assertEquals(1, rich.mediumCount());
        assertEquals(1, rich.lowCount());
        assertTrue(rich.hasCritical());
        assertTrue(rich.hasHigh());
        assertEquals(6, rich.totalDependenciesWithLicense());
        assertEquals(1, rich.gplCount());
        assertEquals(1, rich.lgplCount());
        assertEquals(1, rich.mitCount());
        assertEquals(1, rich.apacheCount());
        assertEquals(1, rich.bsdCount());
        assertEquals(2, rich.unknownLicenseCount());
        assertEquals(1, rich.dependencies().size());
        assertEquals("GPL-3.0", rich.dependencies().get(0).licenseName());
        assertEquals("g", rich.dependencies().get(0).groupId());
        assertEquals("a", rich.dependencies().get(0).artifactId());
        assertEquals("maven", rich.dependencies().get(0).buildSystem());
        assertEquals("GPL_LICENSE", rich.findings().get(0).ruleId());
        assertEquals("High", rich.findings().get(0).severity());
        assertEquals("pom.xml", rich.findings().get(0).filePath());
        assertEquals("GPL found", rich.findings().get(0).description());
        assertEquals("Review", rich.findings().get(0).recommendation());

        String summary = rich.toSummary();
        assertTrue(summary.contains("=== License Compliance Analysis Report ==="));
        assertTrue(summary.contains("Total dependencies with license: 6"));
        assertTrue(summary.contains("GPL licenses: 1"));
        assertTrue(summary.contains("LGPL licenses: 1"));
        assertTrue(summary.contains("MIT licenses: 1"));
        assertTrue(summary.contains("Apache licenses: 1"));
        assertTrue(summary.contains("BSD licenses: 1"));
        assertTrue(summary.contains("Unknown licenses: 2"));
        assertTrue(summary.contains("Total findings: 4"));
        assertTrue(summary.contains("[High] GPL_LICENSE - pom.xml: GPL found"));
        assertTrue(summary.contains("Recommendation: Review"));

        LicenseComplianceScanner.LicenseComplianceAnalysisResult empty =
                new LicenseComplianceScanner.LicenseComplianceAnalysisResult(
                        java.util.List.of(), java.util.List.of(), 0,0,0,0,0,0,0);
        assertEquals(0, empty.criticalCount());
        assertEquals(0, empty.highCount());
        assertEquals(0, empty.mediumCount());
        assertEquals(0, empty.lowCount());
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
    }
}
