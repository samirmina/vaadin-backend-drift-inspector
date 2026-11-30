package com.backendmcp.security;


import com.fasterxml.jackson.annotation.JsonProperty;import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.model.FindingFilter;
import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Scans Java source files for hardcoded secrets (AWS keys, GitHub tokens, JWTs,
 * private keys, JDBC passwords, generic API keys).
 */
public class SecretsScanner {

    private record SecretPattern(
        Pattern pattern,
        String name,
        Severity severity,
        int groupIndex,
        Predicate<String> skipPredicate
    ) {
        public SecretPattern(Pattern pattern, String name, Severity severity) {
            this(pattern, name, severity, 0, value -> false);
        }

        public SecretPattern(Pattern pattern, String name, Severity severity, int groupIndex) {
            this(pattern, name, severity, groupIndex, value -> false);
        }
    }

    private static final List<SecretPattern> PATTERNS = List.of(
        new SecretPattern(
            Pattern.compile("AKIA[0-9A-Z]{16}"),
            "AWS Access Key ID",
            Severity.CRITICAL
        ),
        new SecretPattern(
            Pattern.compile("ghp_[0-9A-Za-z]{36,40}"),
            "GitHub Personal Access Token",
            Severity.CRITICAL
        ),
        new SecretPattern(
            Pattern.compile("(?i)(eyJ[a-zA-Z0-9_-]{5,}\\.eyJ[a-zA-Z0-9_-]{5,}\\.[a-zA-Z0-9_-]{5,})"),
            "JWT Token",
            Severity.HIGH
        ),
        new SecretPattern(
            Pattern.compile("-----BEGIN [A-Z ]*PRIVATE KEY-----"),
            "RSA Private Key",
            Severity.CRITICAL
        ),
        new SecretPattern(
            Pattern.compile("(?i)jdbc:[^\\s'\"<>]*password=[^\\s'\"&<>]+"),
            "JDBC URL with Password",
            Severity.CRITICAL
        ),
        new SecretPattern(
            Pattern.compile(
                "(?i)(api.?key|apikey|secret.?key|access.?token|auth.?token)\\s*[:=]\\s*[\"']([^\"']{8,})[\"']"
            ),
            "Generic API Key",
            Severity.HIGH,
            2,
            SecretsScanner::isPlaceholder
        )
    );

    public SecretsScanner() {}

    public ScanResult scan(TargetProject project) {
        return scan(project.root());
    }

    public ScanResult scan(TargetProject project, DriftInspectorConfig config) {
        return scan(project.root(), config);
    }

    public ScanResult scan(Path root) {
        return scan(root, null);
    }

    public ScanResult scan(Path root, DriftInspectorConfig config) {
        List<SecretFinding> findings = new ArrayList<>();
        try {
            Files.walk(root)
                .filter(Files::isRegularFile)
                .filter(p -> !isTestFile(p))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        int lineNum = 0;
                        for (String line : lines) {
                            lineNum++;
                            checkLine(file, lineNum, line, findings);
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to scan secrets in: " + root, e);
        }
        return new ScanResult(FindingFilter.filter(findings,
                f -> f.severity().name(), f -> f.confidence(), f -> f.ruleId(), config));
    }

    private boolean isTestFile(Path file) {
        String path = file.toString();
        return path.contains("/test/") || path.contains("\\test\\") ||
               file.getFileName().toString().contains("Test") ||
               file.getFileName().toString().contains("test");
    }

    private void checkLine(Path file, int lineNum, String line, List<SecretFinding> findings) {
        String trimmed = line.trim();

        // Skip comments and empty lines
        if (trimmed.isEmpty() || trimmed.startsWith("//") ||
            trimmed.startsWith("#") || trimmed.startsWith("*")) {
            return;
        }

        for (SecretPattern pattern : PATTERNS) {
            Matcher m = pattern.pattern().matcher(trimmed);
            if (m.find()) {
                String matchedText = m.group(pattern.groupIndex());
                if (pattern.skipPredicate().test(matchedText)) continue;
                findings.add(new SecretFinding(
                    pattern.name(),
                    matchedText,
                    lineNum,
                    file.toString(),
                    pattern.severity()
                ));
            }
        }
    }

    private static boolean isPlaceholder(String value) {
        return value.matches("(?i).*[xX]{8,}.*") ||
               value.matches("(?i).*placeholder.*") ||
               value.matches("(?i).*example.*") ||
               value.matches("(?i).*todo.*") ||
               value.equals("xxxxxxxxxxxxxxxxxxxx");
    }

    public enum Severity {
        CRITICAL, HIGH, MEDIUM, LOW
    }

    public static class SecretFinding {
        private final String patternName;
        private final String matchedText;
        private final int lineNumber;
        private final String filePath;
        private final Severity severity;
        private final String confidence;
        private final String ruleId;
        private final List<String> evidence;
        private final java.util.Map<String, String> metadata;

        public SecretFinding(String patternName, String matchedText, int lineNumber, String filePath, Severity severity) {
            this(patternName, matchedText, lineNumber, filePath, severity, severity == Severity.CRITICAL ? "HIGH" : "MEDIUM",
                    "SECRET_" + patternName.toUpperCase().replaceAll("[^A-Z0-9]+","_"),
                    List.of(filePath + ":" + lineNumber), java.util.Map.of("pattern", patternName));
        }

        public SecretFinding(String patternName, String matchedText, int lineNumber, String filePath, Severity severity,
                             String confidence, String ruleId, List<String> evidence, java.util.Map<String, String> metadata) {
            this.patternName = patternName;
            this.matchedText = matchedText;
            this.lineNumber = lineNumber;
            this.filePath = filePath;
            this.severity = severity;
            this.confidence = confidence == null || confidence.isBlank() ? "MEDIUM" : confidence;
            this.ruleId = ruleId == null || ruleId.isBlank() ? "SECRET_FINDING" : ruleId;
            this.evidence = evidence == null ? List.of() : List.copyOf(evidence);
            this.metadata = metadata == null ? java.util.Map.of() : java.util.Map.copyOf(metadata);
        }

        @JsonProperty("patternName") public String patternName() { return patternName; }
        @JsonProperty("matchedText") public String matchedText() { return matchedText; }
        @JsonProperty("lineNumber") public int lineNumber() { return lineNumber; }
        @JsonProperty("filePath") public String filePath() { return filePath; }
        @JsonProperty("severity") public Severity severity() { return severity; }
        @JsonProperty("confidence") public String confidence() { return confidence; }
        @JsonProperty("ruleId") public String ruleId() { return ruleId; }
        @JsonProperty("evidence") public List<String> evidence() { return evidence; }
        @JsonProperty("metadata") public java.util.Map<String, String> metadata() { return metadata; }
        @JsonProperty("schemaVersion") public String schemaVersion() { return "2.0"; }
        public boolean isCritical() { return severity == Severity.CRITICAL; }
        public boolean isHigh() { return severity == Severity.HIGH; }
    }

    public static class ScanResult {
        @JsonProperty("schemaVersion")
        public String schemaVersion() { return "2.0"; }

        private final List<SecretFinding> findings;

        public ScanResult(List<SecretFinding> findings) {
            this.findings = findings;
        }

        @JsonProperty("findings") public List<SecretFinding> findings() { return findings; }
        public int totalCount() { return findings.size(); }
        public int criticalCount() {
            return (int) findings.stream().filter(SecretFinding::isCritical).count();
        }
        public int highCount() {
            return (int) findings.stream().filter(SecretFinding::isHigh).count();
        }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

        public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Secrets Scan Summary ===\n");
            sb.append("Schema Version: ").append(schemaVersion()).append("\n");
            sb.append("Total findings: ").append(totalCount()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            for (SecretFinding f : findings) {
                sb.append("  [").append(f.severity()).append("] ")
                    .append(f.patternName()).append(" (").append(f.matchedText()).append(") - ")
                    .append(f.filePath()).append(":")
                    .append(f.lineNumber()).append("\n");
            }
            return sb.toString();
        }
    }
}
