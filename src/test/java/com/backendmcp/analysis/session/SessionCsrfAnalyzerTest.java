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
    void findingAccessors() {
        SessionCsrfAnalyzer.SessionCsrfFinding f = new SessionCsrfAnalyzer.SessionCsrfFinding("R", "Low", "fp", "d", "rec");
        assertEquals("R", f.ruleId());
        assertEquals("Low", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
    }
}
