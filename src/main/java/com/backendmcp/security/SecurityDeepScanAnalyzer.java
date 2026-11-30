package com.backendmcp.security;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SecurityDeepScanAnalyzer {

    private static final Pattern MATH_RANDOM_PATTERN = Pattern.compile("\\bMath\\.random\\(\\)");
    private static final Pattern NEW_RANDOM_PATTERN = Pattern.compile("\\bnew\\s+Random\\s*\\(");
    private static final Pattern SECURE_RANDOM_PATTERN = Pattern.compile("\\bSecureRandom\\b");
    private static final Pattern FILE_CONSTRUCTOR_PATTERN = Pattern.compile("\\bnew\\s+File\\s*\\(");
    private static final Pattern PATHS_GET_PATTERN = Pattern.compile("\\bPaths\\.get\\s*\\(");
    private static final Pattern FILEREADER_PATTERN = Pattern.compile("\\bnew\\s+FileReader\\s*\\(");
    private static final Pattern FILEWRITER_PATTERN = Pattern.compile("\\bnew\\s+FileWriter\\s*\\(");
    private static final Pattern FILEINPUTSTREAM_PATTERN = Pattern.compile("\\bnew\\s+FileInputStream\\s*\\(");
    private static final Pattern FILEOUTPUTSTREAM_PATTERN = Pattern.compile("\\bnew\\s+FileOutputStream\\s*\\(");
    private static final Pattern DOCUMENTBUILDERFACTORY_PATTERN = Pattern.compile("\\bDocumentBuilderFactory\\b");
    private static final Pattern SAXPARSERFACTORY_PATTERN = Pattern.compile("\\bSAXParserFactory\\b");
    private static final Pattern XMLINPUTFACTORY_PATTERN = Pattern.compile("\\bXMLInputFactory\\b");
    private static final Pattern RESTTEMPLATE_PATTERN = Pattern.compile("\\bRestTemplate\\b");
    private static final Pattern WEBCLIENT_PATTERN = Pattern.compile("\\bWebClient\\b");
    private static final Pattern HTTPURLCONNECTION_PATTERN = Pattern.compile("\\bHttpURLConnection\\b");
    private static final Pattern URLOPENCONNECTION_PATTERN = Pattern.compile("\\.openConnection\\s*\\(");

    private final SecretsScanner secretsScanner;

    public SecurityDeepScanAnalyzer() {
        this.secretsScanner = new SecretsScanner();
    }

    public SecurityDeepScanReport analyze(Path root) {
        return analyze(root, null);
    }

    public SecurityDeepScanReport analyze(Path root, com.backendmcp.config.DriftInspectorConfig config) {
        List<SecurityFinding> findings = new ArrayList<>();

        for (SecretsScanner.SecretFinding sf : secretsScanner.scan(root).findings()) {
            findings.add(new SecurityFinding(
                SecurityCategory.DATA_EXPOSURE,
                switch (sf.severity()) {
                    case CRITICAL -> SecuritySeverity.CRITICAL;
                    case HIGH -> SecuritySeverity.HIGH;
                    case MEDIUM -> SecuritySeverity.MEDIUM;
                    case LOW -> SecuritySeverity.LOW;
                },
                sf.patternName(),
                sf.filePath(),
                "line " + sf.lineNumber(),
                sf.matchedText(),
                "Remove hardcoded secret and use secure configuration",
                switch (sf.severity()) {
                    case CRITICAL, HIGH -> "HIGH";
                    case MEDIUM -> "MEDIUM";
                    case LOW -> "LOW";
                },
                java.util.List.of("pattern=" + sf.patternName(), "line=" + sf.lineNumber()),
                java.util.Map.of("filePath", sf.filePath() == null ? "" : sf.filePath(), "matchedText", sf.matchedText() == null ? "" : sf.matchedText())
            ));
        }
        findings.addAll(scanInsecureRandom(root));
        findings.addAll(scanPathTraversal(root));
        findings.addAll(scanXxe(root));
        findings.addAll(scanSsrf(root));

        List<SecurityFinding> filtered = com.backendmcp.model.FindingFilter.filter(
                findings,
                f -> f.getSeverity() == null ? null : f.getSeverity().name(),
                SecurityFinding::getConfidence,
                SecurityFinding::getRuleId,
                config);
        return new SecurityDeepScanReport(filtered);
    }

    private List<SecurityFinding> scanInsecureRandom(Path root) {
        List<SecurityFinding> findings = new ArrayList<>();
        try {
            Files.walk(root)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        int lineNum = 0;
                        for (String line : lines) {
                            lineNum++;
                            String trimmed = line.trim();
                            if (MATH_RANDOM_PATTERN.matcher(trimmed).find() ||
                                NEW_RANDOM_PATTERN.matcher(trimmed).find()) {
                                boolean hasSecureRandom = SECURE_RANDOM_PATTERN.matcher(trimmed).find();
                                if (!hasSecureRandom) {
                                    findings.add(new SecurityFinding(
                                        SecurityCategory.ENCRYPTION,
                                        SecuritySeverity.MEDIUM,
                                        "INSECURE_RANDOM",
                                        file.getFileName().toString(),
                                        "line " + lineNum,
                                        "Insecure random number generator used: use java.security.SecureRandom instead",
                                        "Replace Math.random() or new Random() with java.security.SecureRandom"
                                    ));
                                }
                            }
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to scan insecure random in: " + root, e);
        }
        return findings;
    }

    private List<SecurityFinding> scanPathTraversal(Path root) {
        List<SecurityFinding> findings = new ArrayList<>();
        try {
            Files.walk(root)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        int lineNum = 0;
                        for (String line : lines) {
                            lineNum++;
                            String trimmed = line.trim();
                            if (FILE_CONSTRUCTOR_PATTERN.matcher(trimmed).find() ||
                                PATHS_GET_PATTERN.matcher(trimmed).find() ||
                                FILEREADER_PATTERN.matcher(trimmed).find() ||
                                FILEWRITER_PATTERN.matcher(trimmed).find() ||
                                FILEINPUTSTREAM_PATTERN.matcher(trimmed).find() ||
                                FILEOUTPUTSTREAM_PATTERN.matcher(trimmed).find()) {
                                if (containsUserInput(trimmed)) {
                                    findings.add(new SecurityFinding(
                                        SecurityCategory.SQL_INJECTION,
                                        SecuritySeverity.HIGH,
                                        "POTENTIAL_PATH_TRAVERSAL",
                                        file.getFileName().toString(),
                                        "line " + lineNum,
                                        "File operation with potential user-controlled input may allow path traversal",
                                        "Validate and sanitize file paths; use canonical path checks"
                                    ));
                                }
                            }
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to scan path traversal in: " + root, e);
        }
        return findings;
    }

    private List<SecurityFinding> scanXxe(Path root) {
        List<SecurityFinding> findings = new ArrayList<>();
        try {
            Files.walk(root)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        int lineNum = 0;
                        for (String line : lines) {
                            lineNum++;
                            String trimmed = line.trim();
                            if (DOCUMENTBUILDERFACTORY_PATTERN.matcher(trimmed).find() ||
                                SAXPARSERFACTORY_PATTERN.matcher(trimmed).find() ||
                                XMLINPUTFACTORY_PATTERN.matcher(trimmed).find()) {
                                if (!containsXxeProtection(trimmed)) {
                                    findings.add(new SecurityFinding(
                                        SecurityCategory.DESERIALIZATION,
                                        SecuritySeverity.HIGH,
                                        "POTENTIAL_XXE",
                                        file.getFileName().toString(),
                                        "line " + lineNum,
                                        "XML parser may be vulnerable to XML External Entity (XXE) attacks",
                                        "Disable external entities: set feature http://apache.org/xml/features/disallow-doctype-decl to true"
                                    ));
                                }
                            }
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to scan XXE in: " + root, e);
        }
        return findings;
    }

    private List<SecurityFinding> scanSsrf(Path root) {
        List<SecurityFinding> findings = new ArrayList<>();
        try {
            Files.walk(root)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        int lineNum = 0;
                        for (String line : lines) {
                            lineNum++;
                            String trimmed = line.trim();
                            if (RESTTEMPLATE_PATTERN.matcher(trimmed).find() ||
                                WEBCLIENT_PATTERN.matcher(trimmed).find() ||
                                HTTPURLCONNECTION_PATTERN.matcher(trimmed).find() ||
                                URLOPENCONNECTION_PATTERN.matcher(trimmed).find()) {
                                if (containsUserInput(trimmed)) {
                                    findings.add(new SecurityFinding(
                                        SecurityCategory.SQL_INJECTION,
                                        SecuritySeverity.HIGH,
                                        "POTENTIAL_SSRF",
                                        file.getFileName().toString(),
                                        "line " + lineNum,
                                        "HTTP client with potential user-controlled URL may allow SSRF attacks",
                                        "Validate and whitelist target URLs; avoid user-controlled URLs in HTTP requests"
                                    ));
                                }
                            }
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to scan SSRF in: " + root, e);
        }
        return findings;
    }

    private boolean containsUserInput(String line) {
        return line.contains("request") ||
               line.contains("param") ||
               line.contains("input") ||
               line.contains("user") ||
               line.contains("@RequestParam") ||
               line.contains("@PathVariable") ||
               line.contains("@RequestBody") ||
               line.contains("getParameter");
    }

    private boolean containsXxeProtection(String line) {
        return line.contains("disallow-doctype") ||
               line.contains("EXTERNAL_GENERAL_ENTITIES") ||
               line.contains("EXTERNAL_PARAMETER_ENTITIES") ||
               line.contains("LOAD_EXTERNAL_DTD") ||
               line.contains("isExternalEntity");
    }
}
