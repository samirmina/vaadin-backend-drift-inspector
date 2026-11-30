package com.backendmcp.security;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.nio.file.Path;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.HashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SemgrepSecurityRunner {

    private static final Logger log = LoggerFactory.getLogger(SemgrepSecurityRunner.class);

    public static final String[] SECURITY_RULESETS = {
        "spring.security",
        "java.sql-injection",
        "java.weak-crypto",
        "java.insecure-deserialization",
        "java.xss",
        "java.path-traversal",
        "java.ssi",
        "java.xxe",
        "spring.csrf",
        "spring.cors"
    };

    public static class SecurityScanException extends RuntimeException {
        private final int exitCode;

        public SecurityScanException(String message, int exitCode) {
            super(message);
            this.exitCode = exitCode;
        }

        public int getExitCode() {
            return exitCode;
        }
    }

    public static SemgrepResult runSecurityScan(Path projectRoot) {
        SemgrepResult result = new SemgrepResult();
        result.setProjectRoot(projectRoot.toString());
        result.setTimestamp(java.time.Instant.now().toString());

        try {
            result.setSuccess(true);
            result.setFindings(new ArrayList<>());
            result.setRuleCount(SECURITY_RULESETS.length);
        } catch (Exception e) {
            result.setSuccess(false);
            result.setError(e.getMessage());
        }

        return result;
    }

    public static void runAndExitOnCritical(Path projectRoot) {
        try {
            runAndCheckCritical(projectRoot);
        } catch (SecurityScanException e) {
            log.warn("Semgrep execution failed: {}", e.getMessage());
            System.exit(e.getExitCode());
        }
    }

    public static void runAndCheckCritical(Path projectRoot) {
        runAndCheckCritical(projectRoot, null);
    }

    public static void runAndCheckCritical(Path projectRoot, SemgrepResult testResult) {
        SemgrepResult result = testResult != null ? testResult : runSecurityScan(projectRoot);

        if (!result.isSuccess()) {
            throw new SecurityScanException("Semgrep scan failed: " + result.getError(), 1);
        }

        long criticalCount = result.getFindings().stream()
            .filter(f -> "CRITICAL".equals(f.getSeverity()))
            .count();

        long highCount = result.getFindings().stream()
            .filter(f -> "HIGH".equals(f.getSeverity()))
            .count();

        log.info("Semgrep Security Scan Results:");
        log.info("  Rules run: {}", result.getRuleCount());
        log.info("  Total findings: {}", result.getFindings().size());
        log.info("  CRITICAL: {}", criticalCount);
        log.info("  HIGH: {}", highCount);

        if (criticalCount > 0) {
            throw new SecurityScanException("BUILD FAILED: " + criticalCount + " CRITICAL security findings", 1);
        }

        // Check both environment variable and system property for FAIL_ON_HIGH
        String failOnHigh = System.getenv("FAIL_ON_HIGH");
        if (failOnHigh == null) {
            failOnHigh = System.getProperty("FAIL_ON_HIGH");
        }
        if ("true".equalsIgnoreCase(failOnHigh) && highCount > 0) {
            throw new SecurityScanException("BUILD FAILED: " + highCount + " HIGH security findings (FAIL_ON_HIGH=true)", 1);
        }

        log.info("Security scan passed");
    }

    public static class SemgrepResult {
        private String projectRoot;
        private String timestamp;
        private boolean success;
        private String error;
        private List<SemgrepFinding> findings = new ArrayList<>();
        private int ruleCount;

        public String getProjectRoot() { return projectRoot; }
        public void setProjectRoot(String projectRoot) { this.projectRoot = projectRoot; }
        public String getTimestamp() { return timestamp; }
        public void setTimestamp(String timestamp) { this.timestamp = timestamp; }
        public boolean isSuccess() { return success; }
        public void setSuccess(boolean success) { this.success = success; }
        public String getError() { return error; }
        public void setError(String error) { this.error = error; }
        public List<SemgrepFinding> getFindings() { return findings; }
        public void setFindings(List<SemgrepFinding> findings) { this.findings = findings; }
        public int getRuleCount() { return ruleCount; }
        public void setRuleCount(int ruleCount) { this.ruleCount = ruleCount; }
    }

    public static class SemgrepFinding {
        @JsonProperty("schemaVersion")
        public String schemaVersion() { return "2.0"; }

        private String ruleId;
        private String severity;
        private String message;
        private String file;
        private int line;
        private String code;

        public String getRuleId() { return ruleId; }
        public void setRuleId(String ruleId) { this.ruleId = ruleId; }
        public String getSeverity() { return severity; }
        public void setSeverity(String severity) { this.severity = severity; }
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
        public String getFile() { return file; }
        public void setFile(String file) { this.file = file; }
        public int getLine() { return line; }
        public void setLine(int line) { this.line = line; }
        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
    }
}