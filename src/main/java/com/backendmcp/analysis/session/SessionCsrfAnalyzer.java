package com.backendmcp.analysis.session;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes session and CSRF security configuration in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing CSRF protection configuration</li>
 *   <li>CSRF protection disabled</li>
 *   <li>Missing session timeout configuration</li>
 *   <li>Missing same-site cookie attribute</li>
 *   <li>Missing secure cookie flag</li>
 *   <li>Missing HttpOnly cookie flag</li>
 *   <li>Weak session management</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class SessionCsrfAnalyzer {

    private static final Pattern CSRF_PATTERN =
        Pattern.compile("csrf|CSRF");
    private static final Pattern CSRF_DISABLE_PATTERN =
        Pattern.compile("csrf\\(\\).disable|csrfDisabled|csrf.*disable");
    private static final Pattern SESSION_TIMEOUT_PATTERN =
        Pattern.compile("session\\.timeout|server\\.servlet\\.session\\.timeout");
    private static final Pattern SAME_SITE_PATTERN =
        Pattern.compile("same-site|sameSite|SameSite");
    private static final Pattern SECURE_COOKIE_PATTERN =
        Pattern.compile("secure.*cookie|cookie.*secure");
    private static final Pattern HTTPONLY_COOKIE_PATTERN =
        Pattern.compile("httpOnly|http-only|HttpOnly");
    private static final Pattern SESSION_CONFIG_PATTERN =
        Pattern.compile("server\\.servlet\\.session");
    private static final Pattern SECURITY_CONFIG_PATTERN =
        Pattern.compile("WebSecurityConfigurerAdapter|SecurityFilterChain|HttpSecurity");

        public SessionCsrfAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public SessionCsrfAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<SessionCsrfFinding> findings = new ArrayList<>();
        List<String> securityConfigClasses = new ArrayList<>();
        AtomicBoolean hasSecurityConfig = new AtomicBoolean(false);
        AtomicBoolean hasCsrfConfig = new AtomicBoolean(false);
        AtomicBoolean hasCsrfDisabled = new AtomicBoolean(false);
        AtomicBoolean hasSessionTimeout = new AtomicBoolean(false);
        AtomicBoolean hasSameSiteConfig = new AtomicBoolean(false);
        AtomicBoolean hasSecureCookieConfig = new AtomicBoolean(false);
        AtomicBoolean hasHttpOnlyCookieConfig = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .forEach(file -> {
                    String fileName = file.getFileName().toString();
                    String filePath = file.toString();

                    // Check application config for security/session settings
                    if (fileName.equals("application.properties") ||
                        fileName.equals("application.yml") ||
                        fileName.equals("application.yaml")) {
                        try {
                            String content = Files.readString(file);
                            if (SESSION_CONFIG_PATTERN.matcher(content).find()) {
                                hasSessionTimeout.set(true);
                            }
                            if (SAME_SITE_PATTERN.matcher(content).find()) {
                                hasSameSiteConfig.set(true);
                            }
                            if (SECURE_COOKIE_PATTERN.matcher(content).find()) {
                                hasSecureCookieConfig.set(true);
                            }
                            if (HTTPONLY_COOKIE_PATTERN.matcher(content).find()) {
                                hasHttpOnlyCookieConfig.set(true);
                            }
                        } catch (IOException e) {
                            // Skip
                        }
                    }

                    if (!file.toString().endsWith(".java")) return;

                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);

                        // Detect security config classes
                            if (SECURITY_CONFIG_PATTERN.matcher(content).find()) {
                                securityConfigClasses.add(filePath);
                                hasSecurityConfig.set(true);
                            }

                            // Detect CSRF configuration
                            if (CSRF_PATTERN.matcher(content).find()) {
                                hasCsrfConfig.set(true);
                            }

                        // Detect CSRF disabled
                        if (CSRF_DISABLE_PATTERN.matcher(content).find()) {
                            hasCsrfDisabled.set(true);
                            findings.add(new SessionCsrfFinding(
                                "CSRF_DISABLED",
                                "High",
                                filePath,
                                "CSRF protection is disabled in security configuration",
                                "Enable CSRF protection or use same-site cookies as alternative"
                            ));
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for missing security config
        if (!securityConfigClasses.isEmpty() && !hasCsrfConfig.get()) {
            findings.add(new SessionCsrfFinding(
                "MISSING_CSRF_CONFIG",
                "Medium",
                backendRoot.toString(),
                "Security config exists but no CSRF configuration found",
                "Configure CSRF protection in WebSecurityConfigurerAdapter or SecurityFilterChain"
            ));
        }

        // Check for missing session timeout
        if (hasSecurityConfig.get() && !hasSessionTimeout.get()) {
            findings.add(new SessionCsrfFinding(
                "MISSING_SESSION_TIMEOUT",
                "Low",
                backendRoot.toString(),
                "No session timeout configured",
                "Set server.servlet.session.timeout for session expiration"
            ));
        }

        // Check for missing same-site cookie
        if (hasSecurityConfig.get() && !hasSameSiteConfig.get()) {
            findings.add(new SessionCsrfFinding(
                "MISSING_SAME_SITE_COOKIE",
                "Medium",
                backendRoot.toString(),
                "No SameSite cookie attribute configured",
                "Set server.servlet.session.cookie.same-site=Strict or Lax"
            ));
        }

        // Check for missing secure cookie
        if (hasSecurityConfig.get() && !hasSecureCookieConfig.get()) {
            findings.add(new SessionCsrfFinding(
                "MISSING_SECURE_COOKIE",
                "Medium",
                backendRoot.toString(),
                "No Secure cookie attribute configured",
                "Set server.servlet.session.cookie.secure=true for HTTPS-only cookies"
            ));
        }

        // Check for missing HttpOnly cookie
        if (hasSecurityConfig.get() && !hasHttpOnlyCookieConfig.get()) {
            findings.add(new SessionCsrfFinding(
                "MISSING_HTTPONLY_COOKIE",
                "Medium",
                backendRoot.toString(),
                "No HttpOnly cookie attribute configured",
                "Set server.servlet.session.cookie.http-only=true to prevent XSS access"
            ));
        }

                List<SessionCsrfFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new SessionCsrfAnalysisResult(
            filteredFindings,
            securityConfigClasses.size(),
            hasSecurityConfig.get(),
            hasCsrfConfig.get(),
            hasCsrfDisabled.get(),
            hasSessionTimeout.get(),
            hasSameSiteConfig.get(),
            hasSecureCookieConfig.get(),
            hasHttpOnlyCookieConfig.get()
        );
    }

    public static class SessionCsrfFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public SessionCsrfFinding(String ruleId, String severity, String filePath,
                                  String description, String recommendation) {
            this.ruleId = ruleId;
            this.severity = severity;
            this.filePath = filePath;
            this.description = description;
            this.recommendation = recommendation;
        }

        public String ruleId() { return ruleId; }
        public String severity() { return severity; }
        public String filePath() { return filePath; }
        public String description() { return description; }
        public String recommendation() { return recommendation; }
    }

    public static class SessionCsrfAnalysisResult {
        private final List<SessionCsrfFinding> findings;
        private final int securityConfigClassCount;
        private final boolean hasSecurityConfig;
        private final boolean hasCsrfConfig;
        private final boolean hasCsrfDisabled;
        private final boolean hasSessionTimeout;
        private final boolean hasSameSiteConfig;
        private final boolean hasSecureCookieConfig;
        private final boolean hasHttpOnlyCookieConfig;
        private final String schemaVersion;

                public SessionCsrfAnalysisResult(List<SessionCsrfFinding> findings,
                                         int securityConfigClassCount,
                                         boolean hasSecurityConfig,
                                         boolean hasCsrfConfig,
                                         boolean hasCsrfDisabled,
                                         boolean hasSessionTimeout,
                                         boolean hasSameSiteConfig,
                                         boolean hasSecureCookieConfig,
                                         boolean hasHttpOnlyCookieConfig) {
            this(findings, securityConfigClassCount, hasSecurityConfig, hasCsrfConfig, hasCsrfDisabled, hasSessionTimeout, hasSameSiteConfig, hasSecureCookieConfig, hasHttpOnlyCookieConfig, "2.0");
        }

        public SessionCsrfAnalysisResult(List<SessionCsrfFinding> findings,
                                         int securityConfigClassCount,
                                         boolean hasSecurityConfig,
                                         boolean hasCsrfConfig,
                                         boolean hasCsrfDisabled,
                                         boolean hasSessionTimeout,
                                         boolean hasSameSiteConfig,
                                         boolean hasSecureCookieConfig,
                                         boolean hasHttpOnlyCookieConfig, String schemaVersion) {
            this.findings = findings;
            this.securityConfigClassCount = securityConfigClassCount;
            this.hasSecurityConfig = hasSecurityConfig;
            this.hasCsrfConfig = hasCsrfConfig;
            this.hasCsrfDisabled = hasCsrfDisabled;
            this.hasSessionTimeout = hasSessionTimeout;
            this.hasSameSiteConfig = hasSameSiteConfig;
            this.hasSecureCookieConfig = hasSecureCookieConfig;
            this.hasHttpOnlyCookieConfig = hasHttpOnlyCookieConfig;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<SessionCsrfFinding> findings() { return findings; }
        public int totalFindings() { return findings.size(); }
        public int criticalCount() {
            return (int) findings.stream().filter(f -> "Critical".equals(f.severity())).count();
        }
        public int highCount() {
            return (int) findings.stream().filter(f -> "High".equals(f.severity())).count();
        }
        public int mediumCount() {
            return (int) findings.stream().filter(f -> "Medium".equals(f.severity())).count();
        }
        public int lowCount() {
            return (int) findings.stream().filter(f -> "Low".equals(f.severity())).count();
        }
        public int securityConfigClassCount() { return securityConfigClassCount; }
        public boolean hasSecurityConfig() { return hasSecurityConfig; }
        public boolean hasCsrfConfig() { return hasCsrfConfig; }
        public boolean hasCsrfDisabled() { return hasCsrfDisabled; }
        public boolean hasSessionTimeout() { return hasSessionTimeout; }
        public boolean hasSameSiteConfig() { return hasSameSiteConfig; }
        public boolean hasSecureCookieConfig() { return hasSecureCookieConfig; }
        public boolean hasHttpOnlyCookieConfig() { return hasHttpOnlyCookieConfig; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Session & CSRF Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Security config classes: ").append(securityConfigClassCount).append("\n");
            sb.append("Has security config: ").append(hasSecurityConfig).append("\n");
            sb.append("Has CSRF config: ").append(hasCsrfConfig).append("\n");
            sb.append("CSRF disabled: ").append(hasCsrfDisabled).append("\n");
            sb.append("Has session timeout: ").append(hasSessionTimeout).append("\n");
            sb.append("Has SameSite cookie: ").append(hasSameSiteConfig).append("\n");
            sb.append("Has Secure cookie: ").append(hasSecureCookieConfig).append("\n");
            sb.append("Has HttpOnly cookie: ").append(hasHttpOnlyCookieConfig).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (SessionCsrfFinding f : findings) {
                sb.append("[").append(f.severity()).append("] ")
                    .append(f.ruleId()).append(" - ")
                    .append(f.filePath()).append(": ")
                    .append(f.description()).append("\n")
                    .append("    Recommendation: ").append(f.recommendation()).append("\n");
            }
            return sb.toString();
        }
    }
}
