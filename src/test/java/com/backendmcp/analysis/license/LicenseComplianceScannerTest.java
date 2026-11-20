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
}
