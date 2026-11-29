package com.backendmcp.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import java.util.List;
import java.util.Map;
import static org.assertj.core.api.Assertions.*;

class SecurityDeepScanAnalyzerMutation2Test {

    @Test
    void insecureRandom_detectsMathAndNewRandomButNotSecureRandom(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("R.java"), """
            package com.example;
            import java.util.Random;
            public class R {
                void a(){ double x = Math.random(); }
                void b(){ Random r = new Random(); }
                void c(){ java.security.SecureRandom s = new java.security.SecureRandom(); }
                void d(){ Random r = new Random(); int y = r.nextInt(); /* SecureRandom mentioned */ }
            }
            """);
        SecurityDeepScanReport report = new SecurityDeepScanAnalyzer().analyze(tempDir);
        assertThat(report.getFindings().stream().filter(f -> "INSECURE_RANDOM".equals(f.getRuleId())).count()).isEqualTo(2);
        assertThat(report.getFindings()).allMatch(f -> !"INSECURE_RANDOM".equals(f.getRuleId()) || f.getCategory() == SecurityCategory.ENCRYPTION);
    }

    @Test
    void pathTraversal_detectsOnlyWhenUserInputPresent(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("P.java"), """
            package com.example;
            public class P {
                void a(String user){ new java.io.File(user); }
                void b(String input){ java.nio.file.Paths.get(input); }
                void c(String param){ new java.io.FileReader(param); }
                void d(String request){ new java.io.FileWriter(request); }
                void e(String v){ new java.io.FileInputStream(v); }
                void f(String v){ new java.io.FileOutputStream(v); }
                void g(){ new java.io.File("/tmp/fixed"); }
            }
            """);
        SecurityDeepScanReport report = new SecurityDeepScanAnalyzer().analyze(tempDir);
        assertThat(report.getFindings()).anyMatch(f -> "POTENTIAL_PATH_TRAVERSAL".equals(f.getRuleId()));
        assertThat(report.getFindings()).allMatch(f -> !"POTENTIAL_PATH_TRAVERSAL".equals(f.getRuleId()) || f.getSeverity() == SecuritySeverity.HIGH);
    }

    @Test
    void xxe_detectsFactoriesWithoutProtection(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("X.java"), """
            package com.example;
            public class X {
                void a() throws Exception { javax.xml.parsers.DocumentBuilderFactory.newInstance(); }
                void b() throws Exception { javax.xml.parsers.SAXParserFactory.newInstance(); }
                void c() throws Exception { javax.xml.stream.XMLInputFactory.newFactory(); }
                void d() throws Exception { javax.xml.parsers.DocumentBuilderFactory dbf = javax.xml.parsers.DocumentBuilderFactory.newInstance(); dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true); }
            }
            """);
        SecurityDeepScanReport report = new SecurityDeepScanAnalyzer().analyze(tempDir);
        assertThat(report.getFindings().stream().filter(f -> "POTENTIAL_XXE".equals(f.getRuleId())).count()).isEqualTo(3);
        assertThat(report.getFindings()).allMatch(f -> !"POTENTIAL_XXE".equals(f.getRuleId()) || f.getCategory() == SecurityCategory.DESERIALIZATION);
    }

    @Test
    void ssrf_detectsHttpClientsWithUserInput(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("S.java"), """
            package com.example;
            public class S {
                void a(String url){ new org.springframework.web.client.RestTemplate().getForObject(url, String.class); }
                void b(String input){ org.springframework.web.reactive.function.client.WebClient.create(input); }
                void c(String u) throws Exception { ((java.net.HttpURLConnection)new java.net.URL(u).openConnection()).connect(); }
                void d(String p) throws Exception { new java.net.URL(p).openConnection(); }
                void e() throws Exception { new java.net.URL("https://example.com").openConnection(); }
            }
            """);
        SecurityDeepScanReport report = new SecurityDeepScanAnalyzer().analyze(tempDir);
        assertThat(report.getFindings()).anyMatch(f -> "POTENTIAL_SSRF".equals(f.getRuleId()));
        assertThat(report.getFindings()).allMatch(f -> !"POTENTIAL_SSRF".equals(f.getRuleId()) || f.getSeverity() == SecuritySeverity.HIGH);
    }

    @Test
    void secretsAreMappedIntoReport(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Secrets.java"), """
            package com.example;
            public class Secrets {
                String apiKey = "AKIAIOSFODNN7EXAMPLE";
            }
            """);
        SecurityDeepScanReport report = new SecurityDeepScanAnalyzer().analyze(tempDir);
        assertThat(report.getFindings()).anyMatch(f -> f.getCategory() == SecurityCategory.DATA_EXPOSURE);
        assertThat(report.getFindings()).allMatch(f -> f.getClassName() != null && !f.getClassName().isBlank());
    }

    @Test
    void reportCountsAndMapsAreConsistent(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Mix.java"), """
            package com.example;
            public class Mix {
                void a(String user) throws Exception {
                    Math.random();
                    new java.io.File(user);
                    javax.xml.parsers.DocumentBuilderFactory.newInstance();
                    new java.net.URL(user).openConnection();
                }
            }
            """);
        SecurityDeepScanReport report = new SecurityDeepScanAnalyzer().analyze(tempDir);
        assertThat(report.getTotalFindings()).isEqualTo(report.getFindings().size());
        long bySeverity = report.getCriticalCount() + report.getHighCount() + report.getMediumCount() + report.getLowCount();
        assertThat(bySeverity).isEqualTo((long) report.getTotalFindings());
        assertThat(report.getFindingsByCategory().values().stream().mapToLong(Long::longValue).sum()).isEqualTo((long) report.getTotalFindings());
        assertThat(report.getFindingsBySeverity().values().stream().mapToLong(Long::longValue).sum()).isEqualTo((long) report.getTotalFindings());
    }
}
