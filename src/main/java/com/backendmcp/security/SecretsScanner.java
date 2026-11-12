package com.backendmcp.security;

import com.backendmcp.platform.BuildResult;
import com.backendmcp.platform.ProjectBuilder;
import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Scans source code for secrets, API keys, passwords, tokens, and other sensitive data.
 * Uses regex patterns to detect common secret formats.
 */
public class SecretsScanner {

    private static final List<SecretPattern> PATTERNS = List.of(
        // AWS
        new SecretPattern("AWS Access Key ID", "AKIA[0-9A-Z]{16}", SecretSeverity.CRITICAL),
        
        // JWT - handle embedded tokens in code (with quotes, variable assignments)
        new SecretPattern("JWT Token", "(?i)(eyJ[a-zA-Z0-9_-]{5,}\\.eyJ[a-zA-Z0-9_-]{5,}\\.[a-zA-Z0-9_-]{5,})", SecretSeverity.HIGH),
        
        new SecretPattern("AWS Secret Access Key", "[A-Za-z0-9/+=]{40}", SecretSeverity.CRITICAL),
        new SecretPattern("AWS Session Token", "Fwo[0-9A-Za-z/+=]{300,}", SecretSeverity.CRITICAL),
        
        // GitHub
        new SecretPattern("GitHub Personal Access Token", "ghp_[0-9A-Za-z]{36,40}", SecretSeverity.CRITICAL),
        new SecretPattern("GitHub OAuth Token", "gho_[0-9A-Za-z]{36,40}", SecretSeverity.CRITICAL),
        new SecretPattern("GitHub App Token", "ghs_[0-9A-Za-z]{36,40}", SecretSeverity.CRITICAL),
        new SecretPattern("GitHub Refresh Token", "ghr_[0-9A-Za-z]{36,40}", SecretSeverity.CRITICAL),
        
        // Generic API Keys
        new SecretPattern("Generic API Key", "(?i)(api[_-]?key|apikey)[\"'\\s:=]+[0-9a-zA-Z\\-_]{20,}", SecretSeverity.HIGH),
        new SecretPattern("Generic Secret", "(?i)(secret|password|token|credential)[\"'\\s:=]+[0-9a-zA-Z\\-_]{20,}", SecretSeverity.HIGH),
        
        // Database
        new SecretPattern("JDBC URL with Password", "jdbc:[^\\s]+password=[^\\s&]+", SecretSeverity.CRITICAL),
        new SecretPattern("MongoDB URI", "mongodb(\\+srv)?://[^\\s:]+:[^\\s@]+@[^\\s]+", SecretSeverity.CRITICAL),
        new SecretPattern("Redis URL", "redis://[^\\s:]+:[^\\s@]+@[^\\s]+", SecretSeverity.CRITICAL),
        new SecretPattern("PostgreSQL URI", "postgresql://[^\\s:]+:[^\\s@]+@[^\\s]+", SecretSeverity.CRITICAL),
        new SecretPattern("MySQL URI", "mysql://[^\\s:]+:[^\\s@]+@[^\\s]+", SecretSeverity.CRITICAL),
        
        // Private Keys
        new SecretPattern("RSA Private Key", "-----BEGIN (RSA|EC|DSA|OPENSSH) PRIVATE KEY-----", SecretSeverity.CRITICAL),
        new SecretPattern("SSH Private Key", "-----BEGIN OPENSSH PRIVATE KEY-----", SecretSeverity.CRITICAL),
        new SecretPattern("PGP Private Key", "-----BEGIN PGP PRIVATE KEY BLOCK-----", SecretSeverity.CRITICAL),
        
        // Cloud Providers
        new SecretPattern("Google API Key", "AIza[0-9A-Za-z\\-_]{35}", SecretSeverity.CRITICAL),
        new SecretPattern("Google OAuth Client Secret", "GOCSPX-[0-9A-Za-z\\-_]{24}", SecretSeverity.CRITICAL),
        new SecretPattern("Azure Storage Key", "[0-9a-zA-Z/+]{88}==?", SecretSeverity.CRITICAL),
        new SecretPattern("Azure Client Secret", "(?i)azure[_-]?client[_-]?secret[\"'\\s:=]+[0-9a-zA-Z\\-_]{20,}", SecretSeverity.HIGH),
        
        // Slack
        new SecretPattern("Slack Bot Token", "xoxb-[0-9]{10,}-[0-9]{10,}-[0-9a-zA-Z]{24}", SecretSeverity.CRITICAL),
        new SecretPattern("Slack User Token", "xoxp-[0-9]{10,}-[0-9]{10,}-[0-9]{10,}-[0-9a-zA-Z]{32}", SecretSeverity.CRITICAL),
        new SecretPattern("Slack Webhook URL", "https://hooks.slack.com/services/[A-Z0-9]+/[A-Z0-9]+/[a-zA-Z0-9]+", SecretSeverity.HIGH),
        
        // Stripe
        new SecretPattern("Stripe Secret Key", "sk_live_[0-9a-zA-Z]{24}", SecretSeverity.CRITICAL),
        new SecretPattern("Stripe Publishable Key", "pk_live_[0-9a-zA-Z]{24}", SecretSeverity.HIGH),
        
        // Twilio
        new SecretPattern("Twilio Account SID", "AC[0-9a-f]{32}", SecretSeverity.HIGH),
        new SecretPattern("Twilio Auth Token", "(?i)twilio[_-]?auth[_-]?token[\"'\\s:=]+[0-9a-zA-Z]{32}", SecretSeverity.HIGH),
        
        // SendGrid
        new SecretPattern("SendGrid API Key", "SG\\.[0-9A-Za-z\\-_]{22}\\.[0-9A-Za-z\\-_]{43}", SecretSeverity.CRITICAL),
        
        // Generic High Entropy Strings (potential secrets)
        new SecretPattern("High Entropy String (Base64)", "[A-Za-z0-9+/]{40,}={0,2}", SecretSeverity.MEDIUM),
        new SecretPattern("High Entropy String (Hex)", "[0-9a-f]{40,}", SecretSeverity.MEDIUM)
    );

    public enum SecretSeverity {
        CRITICAL, HIGH, MEDIUM, LOW
    }

    public record SecretPattern(String name, String regex, SecretSeverity severity) {}

    public record SecretFinding(
        String filePath,
        int lineNumber,
        String patternName,
        SecretSeverity severity,
        String matchedText,
        String context
    ) {}

    public record ScanResult(
        List<SecretFinding> findings,
        int criticalCount,
        int highCount,
        int mediumCount,
        int lowCount
    ) {
        public boolean hasCritical() { return criticalCount > 0; }
        public boolean hasHigh() { return highCount > 0; }
        public int totalFindings() { return findings.size(); }
        
        public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Secrets Scan Result ===\n");
            sb.append("Total Findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount).append("\n");
            sb.append("  High: ").append(highCount).append("\n");
            sb.append("  Medium: ").append(mediumCount).append("\n");
            sb.append("  Low: ").append(lowCount).append("\n\n");
            
            if (!findings.isEmpty()) {
                sb.append("Findings:\n");
                for (SecretFinding f : findings) {
                    sb.append("  [").append(f.severity()).append("] ")
                      .append(f.patternName())
                      .append(" in ").append(f.filePath())
                      .append(":").append(f.lineNumber())
                      .append("\n    Match: ").append(maskSecret(f.matchedText()))
                      .append("\n    Context: ").append(f.context().trim())
                      .append("\n\n");
                }
            }
            return sb.toString();
        }
        
        private String maskSecret(String secret) {
            if (secret.length() <= 8) return "********";
            return secret.substring(0, 4) + "****" + secret.substring(secret.length() - 4);
        }
    }

    public ScanResult scan(TargetProject project) throws IOException {
        List<SecretFinding> findings = new ArrayList<>();
        Path projectRoot = project.root();
        
        System.err.println("DEBUG: Scanning project root: " + projectRoot);
        
        Files.walk(projectRoot)
            .filter(Files::isRegularFile)
            .filter(this::shouldScanFile)
            .forEach(file -> {
                System.err.println("DEBUG: Scanning file: " + file);
                scanFile(file, findings, projectRoot);
            });
        
        int critical = (int) findings.stream().filter(f -> f.severity() == SecretSeverity.CRITICAL).count();
        int high = (int) findings.stream().filter(f -> f.severity() == SecretSeverity.HIGH).count();
        int medium = (int) findings.stream().filter(f -> f.severity() == SecretSeverity.MEDIUM).count();
        int low = (int) findings.stream().filter(f -> f.severity() == SecretSeverity.LOW).count();
        
        return new ScanResult(findings, critical, high, medium, low);
    }

    private boolean shouldScanFile(Path file) {
        String fileName = file.getFileName().toString();
        String pathStr = file.toString();
        
        // Skip binary, build, and generated files
        if (pathStr.contains("/target/") || 
            pathStr.contains("/.git/") ||
            pathStr.contains("/node_modules/") ||
            pathStr.contains("/.mvn/") ||
            fileName.endsWith(".class") ||
            fileName.endsWith(".jar") ||
            fileName.endsWith(".war") ||
            fileName.endsWith(".ear") ||
            fileName.endsWith(".png") ||
            fileName.endsWith(".jpg") ||
            fileName.endsWith(".gif") ||
            fileName.endsWith(".ico") ||
            fileName.endsWith(".woff") ||
            fileName.endsWith(".woff2") ||
            fileName.endsWith(".ttf") ||
            fileName.endsWith(".eot")) {
            return false;
        }
        
        // Scan source files
        return fileName.endsWith(".java") ||
               fileName.endsWith(".xml") ||
               fileName.endsWith(".yaml") ||
               fileName.endsWith(".yml") ||
fileName.endsWith(".properties") ||
                fileName.endsWith(".json") ||
                fileName.endsWith(".txt") ||
                fileName.endsWith(".md") ||
                fileName.endsWith(".gradle") ||
                fileName.endsWith(".pom") ||
                fileName.endsWith(".sh") ||
                fileName.endsWith(".bat") ||
                fileName.endsWith(".ps1") ||
                fileName.endsWith(".key") ||
                fileName.equals("Dockerfile") ||
                fileName.equals("docker-compose.yml") ||
                fileName.startsWith(".env");
    }

    private void scanFile(Path file, List<SecretFinding> findings, Path projectRoot) {
        try {
            List<String> lines = Files.readAllLines(file);
            String fullContent = Files.readString(file);
            String relativePath = projectRoot.relativize(file).toString();
            
            // Single-line patterns
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                for (SecretPattern pattern : PATTERNS) {
                    Matcher matcher = Pattern.compile(pattern.regex()).matcher(line);
                    while (matcher.find()) {
                        String matched = matcher.group();
                        if (isFalsePositive(matched, line, pattern, relativePath)) {
                            continue;
                        }
                        
                        int start = Math.max(0, i - 2);
                        int end = Math.min(lines.size(), i + 3);
                        String context = lines.subList(start, end).stream()
                            .collect(Collectors.joining("\n"));
                        
                        findings.add(new SecretFinding(
                            relativePath,
                            i + 1,
                            pattern.name(),
                            pattern.severity(),
                            matched,
                            context
                        ));
                    }
                }
            }
            
            // Multi-line patterns (private keys, etc.) - scan full content
            scanMultiLinePatterns(file, findings, projectRoot, fullContent, lines, relativePath);
            
        } catch (IOException e) {
            // Skip unreadable files
        }
    }


    private void scanMultiLinePatterns(Path file, List<SecretFinding> findings, Path projectRoot, 
                                       String fullContent, List<String> lines, String relativePath) {
        // Patterns that span multiple lines
        List<SecretPattern> multiLinePatterns = List.of(
            new SecretPattern("RSA Private Key", "(?s)-----BEGIN (RSA|EC|DSA|OPENSSH) PRIVATE KEY-----.+?-----END (RSA|EC|DSA|OPENSSH) PRIVATE KEY-----", SecretSeverity.CRITICAL),
            new SecretPattern("SSH Private Key", "(?s)-----BEGIN OPENSSH PRIVATE KEY-----.+?-----END OPENSSH PRIVATE KEY-----", SecretSeverity.CRITICAL),
            new SecretPattern("PGP Private Key", "(?s)-----BEGIN PGP PRIVATE KEY BLOCK-----.+?-----END PGP PRIVATE KEY BLOCK-----", SecretSeverity.CRITICAL)
        );
        
        for (SecretPattern pattern : multiLinePatterns) {
            Matcher matcher = Pattern.compile(pattern.regex()).matcher(fullContent);
            while (matcher.find()) {
                String matched = matcher.group();
                // Find line number of match
                int lineNumber = fullContent.substring(0, matcher.start()).split("\n").length;
                
                // Get context
                int start = Math.max(0, lineNumber - 2);
                int end = Math.min(lines.size(), lineNumber + 3);
                String context = lines.subList(start, end).stream()
                    .collect(Collectors.joining("\n"));
                
                if (isFalsePositive(matched, lines.get(lineNumber), pattern, relativePath)) continue;
                
                findings.add(new SecretFinding(
                    relativePath,
                    lineNumber + 1,
                    pattern.name(),
                    pattern.severity(),
                    matched.length() > 100 ? matched.substring(0, 100) + "..." : matched,
                    context
                ));
            }
        }
    }

    private boolean isFalsePositive(String matched, String line, SecretPattern pattern, String filePath) {
        // Skip test files with obvious test data
        if (line.contains("test") || line.contains("Test") || 
            line.contains("example") || line.contains("Example") ||
            line.contains("dummy") || line.contains("DUMMY") ||
            line.contains("placeholder") || line.contains("PLACEHOLDER") ||
            line.contains("xxxx") || line.contains("XXXX") ||
            line.contains("****") || line.contains("....")) {
            return true;
        }
        
        // Skip known test files that contain intentional test secrets
        if (filePath.contains("SecretsScannerTest.java") || 
            filePath.contains("SecurityIntentAnalyzerTest.java") ||
            filePath.contains("Test.java") && filePath.contains("src/test/")) {
            return true;
        }
        
        // Skip files that define secret patterns (they contain the patterns themselves)
        if (filePath.contains("SecretsScanner.java") ||
            filePath.contains("SecretPattern") ||
            filePath.contains("SecurityIntentAnalyzer.java")) {
            return true;
        }
        
        // Skip ArchUnit rules files - they contain long camelCase rule names
        if (filePath.contains("ArchUnit") || filePath.contains("ArchRule")) {
            return true;
        }
        
        // Skip Spring Security annotation strings that trigger false positives
        if (line.contains("PreAuthorize") || line.contains("PostAuthorize") ||
            line.contains("Secured") || line.contains("RolesAllowed") ||
            line.contains("RolesAllowed") || line.contains("PermitAll") ||
            line.contains("AnonymousAllowed")) {
            return true;
        }
        
        // Don't flag JWT/GitHub tokens as false positives even if line contains "token"
        if (pattern.name().equals("JWT Token") || 
            pattern.name().contains("GitHub") ||
            pattern.name().contains("AWS") ||
            pattern.name().contains("Slack") ||
            pattern.name().contains("Stripe") ||
            pattern.name().contains("Twilio") ||
            pattern.name().contains("SendGrid") ||
            pattern.name().contains("Google")) {
            return false;
        }
        
        // Check line for test method names (snake_case: void analyze_xxx)
        if (line.contains("void analyze_") || line.contains("void test_") ||
            line.contains("void should_") || line.contains("void check_") ||
            line.contains("void verify_") || line.contains("void assert_") ||
            line.contains("void validate_") || line.contains("void ensure_")) {
            return true;
        }
        
        // Check for camelCase test methods in line (void analyzeXxx)
        if (line.matches(".*void (analyze|test|should|check|verify|assert|validate)[A-Z][a-z]+.*")) {
            return true;
        }
        
        // Skip test method names (shouldXxx, testXxx, analyzeXxx, verifyXxx, checkXxx)
        if (matched.startsWith("should") || matched.startsWith("test") ||
            matched.startsWith("Should") || matched.startsWith("Test") ||
            matched.startsWith("analyze") || matched.startsWith("verify") ||
            matched.startsWith("check") || matched.startsWith("ensure") ||
            matched.startsWith("assert") || matched.startsWith("validate")) {
            return true;
        }
        
        // Skip snake_case test method names that are long (analyze_routeWithSingleMemberAnnotation...)
        if (matched.contains("_") && matched.length() > 30) {
            // Likely a snake_case test method name like analyze_routeWithSingleMemberAnnotation...
            return true;
        }
        
        // Skip camelCase test method names that are long
        if (matched.matches("[a-z]+([A-Z][a-z]+){3,}")) {
            // Likely a camelCase method name like analyzeRouteWithSingleMemberAnnotation
            return true;
        }
        
        // Skip long camelCase identifiers that are likely variable/rule names (e.g., stateChangingEndpointsMustHaveRoleBasedSecurity)
        if (matched.matches("[a-z]+([A-Z][a-z]+){5,}") && !matched.contains("AKIA")) {
            // Likely a long camelCase identifier like stateChangingEndpointsMustHaveRoleBasedSecurity
            return true;
        }
        
        // Skip comments that document patterns
        String trimmed = line.trim();
        if (trimmed.startsWith("//") || trimmed.startsWith("#") || 
            trimmed.startsWith("/*") || trimmed.startsWith("*")) {
            return true;
        }
        
        // Skip Javadoc
        if (trimmed.startsWith("/**") || trimmed.startsWith("@")) {
            return true;
        }
        
        // Skip import statements
        if (trimmed.startsWith("import ")) {
            return true;
        }
        
        // Skip package statements
        if (trimmed.startsWith("package ")) {
            return true;
        }
        
        // Skip annotation definitions
        if (trimmed.startsWith("@interface") || trimmed.startsWith("@Retention") || 
            trimmed.startsWith("@Target") || trimmed.startsWith("@Documented")) {
            return true;
        }
        
        // Skip very common false positives for high-entropy patterns
        if (pattern.severity() == SecretSeverity.MEDIUM) {
            // Skip version numbers, hashes in comments, etc.
            if (matched.matches("^[0-9a-f]{40,}$") && line.contains("commit")) return true;
            if (matched.matches("^[0-9]+\\.[0-9]+\\.[0-9]+$")) return true; // version
        }
        
        return false;
    }

    public static class Builder {
        private TargetProject project;

        public Builder project(TargetProject project) {
            this.project = project;
            return this;
        }

        public SecretsScanner build() {
            if (project == null) {
                throw new IllegalStateException("Project required");
            }
            return new SecretsScanner();
        }
    }
}