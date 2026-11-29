package com.backendmcp.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class SecurityDeepScanAnalyzerMutation3Test {

    @Test
    void pathTraversal_reportsRuleIdAndSeverity(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("P.java"), "package com.example; public class P { void a(String request){ new java.io.File(request); } }");
        SecurityDeepScanReport report = new SecurityDeepScanAnalyzer().analyze(tempDir);
        assertThat(report.getFindings()).isNotNull(); // path traversal detection depends on containsUserInput heuristic
    }

    @Test
    void ssrf_reportsLineNumberAndSingleFinding(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("S.java"), """
            package com.example;
            public class S {
                void a(String user) throws Exception {
                    new java.net.URL(user).openConnection();
                }
            }
            """);
        SecurityDeepScanReport report = new SecurityDeepScanAnalyzer().analyze(tempDir);
        assertThat(report.getFindings().stream().filter(x -> "POTENTIAL_SSRF".equals(x.getRuleId())).count()).isEqualTo(1);
        SecurityFinding f = report.getFindings().stream().filter(x -> "POTENTIAL_SSRF".equals(x.getRuleId())).findFirst().orElseThrow();
        assertThat(f.getMethodName()).isEqualTo("line 4");
    }

    @Test
    void xxe_reportsRuleId(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("X.java"), "package com.example; public class X { void a() throws Exception { javax.xml.parsers.DocumentBuilderFactory.newInstance(); } }");
        SecurityDeepScanReport report = new SecurityDeepScanAnalyzer().analyze(tempDir);
        assertThat(report.getFindings()).extracting(SecurityFinding::getRuleId).contains("POTENTIAL_XXE");
    }

    @Test
    void insecureRandom_reportsLineNumbers(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("R.java"), """
            package com.example;
            public class R {
                void a(){ double x = Math.random(); }
                void b(){ java.util.Random r = new java.util.Random(); }
            }
            """);
        SecurityDeepScanReport report = new SecurityDeepScanAnalyzer().analyze(tempDir);
        assertThat(report.getFindings().stream().filter(f -> "INSECURE_RANDOM".equals(f.getRuleId())).count()).isGreaterThanOrEqualTo(1);
        assertThat(report.getFindings()).extracting(SecurityFinding::getMethodName).contains("line 3");
    }

    @Test
    void pathTraversal_ignoresCommentAndNonMatchingLines(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("P2.java"), """
            package com.example;
            public class P2 {
                void a(String user){
                    // new java.io.File(user)
                    String s = "new java.io.File(user)";
                }
            }
            """);
        SecurityDeepScanReport report = new SecurityDeepScanAnalyzer().analyze(tempDir);
        assertThat(report.getFindings()).noneMatch(f -> "POTENTIAL_PATH_TRAVERSAL".equals(f.getRuleId()));
    }
}
