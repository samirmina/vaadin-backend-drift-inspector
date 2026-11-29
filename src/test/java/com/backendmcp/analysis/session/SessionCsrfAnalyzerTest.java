package com.backendmcp.analysis.session;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SessionCsrfAnalyzerTest {

    @Test
    void emptyProjectProducesSafeDefaults(@TempDir Path root) {
        SessionCsrfAnalyzer analyzer = new SessionCsrfAnalyzer();
        SessionCsrfAnalyzer.SessionCsrfAnalysisResult r = analyzer.analyze(root);
        assertNotNull(r);
        assertEquals(0, r.totalFindings());
        assertEquals(0, r.securityConfigClassCount());
        assertFalse(r.hasSecurityConfig());
        assertFalse(r.hasCsrfConfig());
        assertFalse(r.hasCsrfDisabled());
        assertFalse(r.hasSessionTimeout());
        assertFalse(r.hasSameSiteConfig());
        assertFalse(r.hasSecureCookieConfig());
        assertFalse(r.hasHttpOnlyCookieConfig());
        assertFalse(r.hasCritical());
        assertFalse(r.hasHigh());
        assertNotNull(r.toSummary());
        assertNotNull(r.findings());
    }

    @Test
    void detectsSecurityConfigAndCookieSettings(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/main/java/com/example"));
        Files.createDirectories(root.resolve("src/main/resources"));

        Files.writeString(root.resolve("src/main/java/com/example/SecurityConfig.java"),
                "package com.example;\n" +
                "import org.springframework.context.annotation.Bean;\n" +
                "import org.springframework.security.config.annotation.web.builders.HttpSecurity;\n" +
                "import org.springframework.security.web.SecurityFilterChain;\n" +
                "public class SecurityConfig {\n" +
                "  @Bean SecurityFilterChain filterChain(HttpSecurity http) throws Exception {\n" +
                "    http.csrf(csrf -> csrf.disable());\n" +
                "    return http.build();\n" +
                "  }\n" +
                "}\n");

        Files.writeString(root.resolve("src/main/resources/application.properties"),
                "server.servlet.session.timeout=30m\n" +
                "server.servlet.session.cookie.same-site=lax\n" +
                "server.servlet.session.cookie.secure=true\n" +
                "server.servlet.session.cookie.http-only=true\n");

        SessionCsrfAnalyzer analyzer = new SessionCsrfAnalyzer();
        SessionCsrfAnalyzer.SessionCsrfAnalysisResult r = analyzer.analyze(root);

        assertTrue(r.securityConfigClassCount() >= 1);
        assertTrue(r.hasSecurityConfig());
        assertTrue(r.hasCsrfConfig());
        assertTrue(r.hasCsrfDisabled());
        assertTrue(r.hasSessionTimeout());
        assertTrue(r.hasSameSiteConfig());
        assertTrue(r.hasSecureCookieConfig());
        assertTrue(r.hasHttpOnlyCookieConfig());
        assertTrue(r.totalFindings() >= 1, "expected CSRF disabled finding");
        assertTrue(r.findings().stream().anyMatch(f -> "CSRF_DISABLED".equals(f.ruleId())));
        assertTrue(r.highCount() >= 1);

        String summary = r.toSummary();
        assertNotNull(summary);
        assertTrue(summary.contains("Session & CSRF"));
        assertTrue(summary.contains("Total findings"));
    }

    @Test
    void reportsMissingCsrfAndCookieHardening(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/main/java/com/example"));
        Files.writeString(root.resolve("src/main/java/com/example/Sec.java"),
                "package com.example;\n" +
                "import org.springframework.security.web.SecurityFilterChain;\n" +
                "public class Sec { SecurityFilterChain chain; }\n");

        SessionCsrfAnalyzer analyzer = new SessionCsrfAnalyzer();
        SessionCsrfAnalyzer.SessionCsrfAnalysisResult r = analyzer.analyze(root);

        assertTrue(r.hasSecurityConfig());
        assertFalse(r.hasCsrfConfig());
        assertFalse(r.hasSessionTimeout());
        assertFalse(r.hasSameSiteConfig());
        assertFalse(r.hasSecureCookieConfig());
        assertFalse(r.hasHttpOnlyCookieConfig());

        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_CSRF_CONFIG".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_SESSION_TIMEOUT".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_SAME_SITE_COOKIE".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_SECURE_COOKIE".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_HTTPONLY_COOKIE".equals(f.ruleId())));
        assertTrue(r.mediumCount() >= 1 || r.lowCount() >= 1);
    }

    @Test
    void configPropertiesNotPickedFromJavaAndDirsIgnored(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/main/java/com/example"));
        Files.createDirectories(root.resolve("src/main/resources/application.properties")); // dir, not file
        Files.writeString(root.resolve("src/main/java/com/example/Sec.java"),
                "package com.example;\n" +
                "import org.springframework.security.web.SecurityFilterChain;\n" +
                "public class Sec { SecurityFilterChain chain; " +
                "String t=\"server.servlet.session.timeout=30m\"; " +
                "String s=\"same-site=lax\"; " +
                "String sc=\"cookie.secure=true\"; " +
                "String h=\"httpOnly=true\"; }\n");
        SessionCsrfAnalyzer.SessionCsrfAnalysisResult r = new SessionCsrfAnalyzer().analyze(root);
        assertTrue(r.hasSecurityConfig());
        assertFalse(r.hasSessionTimeout());
        assertFalse(r.hasSameSiteConfig());
        assertFalse(r.hasSecureCookieConfig());
        assertFalse(r.hasHttpOnlyCookieConfig());
    }

    @Test
    void findingAccessors() {
        SessionCsrfAnalyzer.SessionCsrfFinding f = new SessionCsrfAnalyzer.SessionCsrfFinding("R", "Low", "fp", "d", "rec");
        assertEquals("R", f.ruleId());
        assertEquals("Low", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
    }

    @Test
    void findingAndResultAccessors() {
        SessionCsrfAnalyzer.SessionCsrfFinding f = new SessionCsrfAnalyzer.SessionCsrfFinding("R", "High", "fp", "d", "rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        SessionCsrfAnalyzer.SessionCsrfFinding crit = new SessionCsrfAnalyzer.SessionCsrfFinding("C","Critical","fp","d","rec");
        SessionCsrfAnalyzer.SessionCsrfFinding med = new SessionCsrfAnalyzer.SessionCsrfFinding("M","Medium","fp","d","rec");
        SessionCsrfAnalyzer.SessionCsrfFinding low = new SessionCsrfAnalyzer.SessionCsrfFinding("L","Low","fp","d","rec");
        SessionCsrfAnalyzer.SessionCsrfAnalysisResult r = new SessionCsrfAnalyzer.SessionCsrfAnalysisResult(
                java.util.List.of(f, crit, med, low), 1,true,true,true,true,true,true,true);
        assertEquals(4, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(1, r.securityConfigClassCount());
        assertTrue(r.hasSecurityConfig());
        assertTrue(r.hasCsrfConfig());
        assertTrue(r.hasCsrfDisabled());
        assertTrue(r.hasSessionTimeout());
        assertTrue(r.hasSameSiteConfig());
        assertTrue(r.hasSecureCookieConfig());
        assertTrue(r.hasHttpOnlyCookieConfig());
        assertTrue(r.hasCritical());
        assertTrue(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  Critical: 1"));
        assertTrue(s.contains("  High: 1"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Low: 1"));
        SessionCsrfAnalyzer.SessionCsrfAnalysisResult empty = new SessionCsrfAnalyzer.SessionCsrfAnalysisResult(
                java.util.List.of(), 0,false,false,false,false,false,false,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
        assertEquals(0, empty.criticalCount());
        assertEquals(0, empty.highCount());
    }

}
