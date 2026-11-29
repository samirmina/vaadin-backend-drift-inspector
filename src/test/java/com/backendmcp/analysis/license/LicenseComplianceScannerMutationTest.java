package com.backendmcp.analysis.license;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LicenseComplianceScannerMutationTest {

    @Test
    void resultCountsFlagsAndSummary(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), """
                <project><licenses>
                  <license><name>GNU General Public License v3.0</name></license>
                  <license><name>MIT License</name></license>
                  <license><name>Apache License 2.0</name></license>
                </licenses></project>
                """);
        LicenseComplianceScanner.LicenseComplianceAnalysisResult r = new LicenseComplianceScanner().analyze(root);
        assertEquals(r.findings().size(), r.totalFindings());
        assertEquals(r.criticalCount() > 0, r.hasCritical());
        assertEquals(r.highCount() > 0, r.hasHigh());
        assertEquals(r.criticalCount() + r.highCount() + r.mediumCount() + r.lowCount(), r.totalFindings());
        assertTrue(r.totalDependenciesWithLicense() >= 3);
        String s = r.toSummary();
        assertTrue(s.contains("GPL licenses:"));
        assertTrue(s.contains("MIT licenses:"));
        assertTrue(s.contains("Apache licenses:"));
        assertTrue(s.contains("Critical:"));
    }

    @Test
    void dependencyLicenseInfoAccessors() {
        LicenseComplianceScanner.DependencyLicenseInfo i = new LicenseComplianceScanner.DependencyLicenseInfo("g","a","MIT","maven");
        assertEquals("g", i.groupId());
        assertEquals("a", i.artifactId());
        assertEquals("MIT", i.licenseName());
        assertEquals("maven", i.buildSystem());
    }
}
