package com.backendmcp.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class SecurityDeepScanAnalyzerMutationTest {

    @Test
    void analyze_detectsInsecureRandomPathTraversalXxeSsrfAndSecrets(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Vuln.java"), """
            package com.example;
            import java.io.File;
            import java.util.Random;
            public class Vuln {
                public void m(String user, javax.servlet.http.HttpServletRequest request) throws Exception {
                    double a = Math.random();
                    Random r = new Random();
                    java.security.SecureRandom s = new java.security.SecureRandom();
                    new File(request.getParameter("p"));
                    javax.xml.parsers.DocumentBuilderFactory.newInstance();
                    new java.net.URL(request.getParameter("u")).openConnection();
                    String apiKey = "AKIAIOSFODNN7EXAMPLE";
                }
            }
            """);

        SecurityDeepScanAnalyzer analyzer = new SecurityDeepScanAnalyzer();
        SecurityDeepScanReport report = analyzer.analyze(tempDir);

        assertThat(report.getFindings()).isNotEmpty();
        assertThat(report.getFindings()).extracting(SecurityFinding::getRuleId)
            .contains("INSECURE_RANDOM", "POTENTIAL_PATH_TRAVERSAL", "POTENTIAL_XXE", "POTENTIAL_SSRF");
        assertThat(report.getFindings()).anyMatch(f -> f.getCategory() == SecurityCategory.ENCRYPTION);
        assertThat(report.getFindings()).anyMatch(f -> f.getCategory() == SecurityCategory.SQL_INJECTION);
        assertThat(report.getFindings()).anyMatch(f -> f.getCategory() == SecurityCategory.DESERIALIZATION);
        assertThat(report.getTotalFindings()).isEqualTo(report.getFindings().size());
        assertThat(report.getCriticalCount() + report.getHighCount() + report.getMediumCount() + report.getLowCount())
            .isEqualTo(report.getTotalFindings());
        assertThat(report.getFindings()).allMatch(f -> f.getClassName() != null && !f.getClassName().isBlank());
        assertThat(report.getFindings()).allMatch(f -> f.getMethodName() != null && f.getMethodName().startsWith("line "));
        assertThat(report.getFindings()).allMatch(f -> f.getDescription() != null && !f.getDescription().isBlank());
        assertThat(report.getFindings()).allMatch(f -> f.getRecommendation() != null && !f.getRecommendation().isBlank());
        assertThat(report.getFindingsByCategory()).isNotEmpty();
        assertThat(report.getFindingsBySeverity()).isNotEmpty();
    }

    @Test
    void analyze_noFalsePositiveWhenNoUserInputOrProtected(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Safe.java"), """
            package com.example;
            public class Safe {
                public void m() throws Exception {
                    new java.io.File("/tmp/fixed.txt");
                    javax.xml.parsers.DocumentBuilderFactory dbf = javax.xml.parsers.DocumentBuilderFactory.newInstance();
                    dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
                    new java.net.URL("https://example.com").openConnection();
                    java.security.SecureRandom sr = new java.security.SecureRandom();
                }
            }
            """);
        SecurityDeepScanReport report = new SecurityDeepScanAnalyzer().analyze(tempDir);
        assertThat(report.getFindings()).noneMatch(f -> "POTENTIAL_PATH_TRAVERSAL".equals(f.getRuleId()));
        assertThat(report.getFindings()).noneMatch(f -> "POTENTIAL_SSRF".equals(f.getRuleId()));
        assertThat(report.getFindings()).noneMatch(f -> "INSECURE_RANDOM".equals(f.getRuleId()));
    }

    @Test
    void analyze_handlesEmptyAndBroken(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Empty.java"), "package com.example; public class Empty {}");
        SecurityDeepScanReport report = new SecurityDeepScanAnalyzer().analyze(tempDir);
        assertThat(report.getFindings()).isNotNull();
    }
}
