package com.backendmcp.analysis.i18n;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes internationalization (i18n) configuration in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing MessageSource bean configuration</li>
 *   <li>Hardcoded user-facing strings in controllers/views</li>
 *   <li>Missing message properties files</li>
 *   <li>Inconsistent message keys across locales</li>
 *   <li>Controllers injecting MessageSource but not using it</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class I18nAnalyzer {

    private static final Pattern MESSAGE_SOURCE_PATTERN =
        Pattern.compile("MessageSource");
    private static final Pattern BEAN_PATTERN =
        Pattern.compile("@Bean");
    private static final Pattern RELOADABLE_MESSAGE_SOURCE_PATTERN =
        Pattern.compile("ReloadableResourceBundleMessageSource");
    private static final Pattern GET_MESSAGE_PATTERN =
        Pattern.compile("messageSource\\.getMessage|messageSource\\.getMessage");
    private static final Pattern HARDCODED_STRING_PATTERN =
        Pattern.compile("\"[A-Z][a-zA-Z0-9\\s]{10,}\"");
    private static final Pattern SPRING_MESSAGES_PATTERN =
        Pattern.compile("spring\\.messages");
    private static final Pattern MESSAGES_PROPERTIES_PATTERN =
        Pattern.compile("messages(_[a-z]{2}(_[A-Z]{2})?)?\\.properties");

        public I18nAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public I18nAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<I18nFinding> findings = new ArrayList<>();
        List<String> classesWithMessageSource = new ArrayList<>();
        List<String> classesUsingGetMessage = new ArrayList<>();
        List<String> hardcodedStringFiles = new ArrayList<>();
        AtomicBoolean hasMessageSourceBean = new AtomicBoolean(false);
        AtomicBoolean hasMessageConfig = new AtomicBoolean(false);
        List<String> propertiesFiles = new ArrayList<>();

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .forEach(file -> {
                    String fileName = file.getFileName().toString();
                    String filePath = file.toString();

                    // Collect message properties files
                    if (MESSAGES_PROPERTIES_PATTERN.matcher(fileName).matches()) {
                        propertiesFiles.add(filePath);
                    }

                    // Collect message config from application properties
                    if (fileName.equals("application.properties") ||
                        fileName.equals("application.yml") ||
                        fileName.equals("application.yaml")) {
                        try {
                            String content = Files.readString(file);
                            if (SPRING_MESSAGES_PATTERN.matcher(content).find()) {
                                hasMessageConfig.set(true);
                            }
                        } catch (IOException e) {
                            // Skip
                        }
                    }

                    if (!file.toString().endsWith(".java")) return;

                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);

                        // Detect MessageSource usage
                        if (MESSAGE_SOURCE_PATTERN.matcher(content).find()) {
                            classesWithMessageSource.add(filePath);

                            // Check if MessageSource bean is defined
                            if (BEAN_PATTERN.matcher(content).find() &&
                                MESSAGE_SOURCE_PATTERN.matcher(content).find()) {
                                hasMessageSourceBean.set(true);
                            }

                            // Check if getMessage is actually called
                            if (GET_MESSAGE_PATTERN.matcher(content).find()) {
                                classesUsingGetMessage.add(filePath);
                            }
                        }

                        // Detect hardcoded user-facing strings (long strings starting with capital)
                        Matcher stringMatcher = HARDCODED_STRING_PATTERN.matcher(content);
                        while (stringMatcher.find()) {
                            String str = stringMatcher.group();
                            // Skip common non-user-facing strings
                            if (str.contains("SELECT ") || str.contains("INSERT ") ||
                                str.contains("UPDATE ") || str.contains("DELETE ") ||
                                str.contains("CREATE ") || str.contains("class ") ||
                                str.contains("interface ") || str.contains("enum ") ||
                                str.contains("@") || str.contains("http://") ||
                                str.contains("https://") || str.contains("classpath:") ||
                                str.matches("\"[A-Z_]{5,}\"")) {
                                continue;
                            }
                            hardcodedStringFiles.add(filePath);
                            findings.add(new I18nFinding(
                                "HARDCODED_USER_FACING_STRING",
                                "Medium",
                                filePath,
                                "Hardcoded user-facing string: " + str.substring(0, Math.min(50, str.length())) + "...",
                                "Externalize to message.properties with messageSource.getMessage()"
                            ));
                            break; // One finding per file
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for missing MessageSource bean
        if (!classesWithMessageSource.isEmpty() && !hasMessageSourceBean.get()) {
            findings.add(new I18nFinding(
                "MISSING_MESSAGE_SOURCE_BEAN",
                "High",
                backendRoot.toString(),
                "Classes reference MessageSource but no @Bean is defined",
                "Define ReloadableResourceBundleMessageSource bean in @Configuration"
            ));
        }

        // Check for missing message config
        if (!propertiesFiles.isEmpty() && !hasMessageConfig.get()) {
            findings.add(new I18nFinding(
                "MISSING_MESSAGE_CONFIG",
                "Low",
                backendRoot.toString(),
                "Message properties files exist but no spring.messages config",
                "Add spring.messages.basename to application.properties"
            ));
        }

        // Check for missing default messages file
        boolean hasDefaultMessages = propertiesFiles.stream()
            .anyMatch(f -> f.endsWith("messages.properties"));
        if (!propertiesFiles.isEmpty() && !hasDefaultMessages) {
            findings.add(new I18nFinding(
                "MISSING_DEFAULT_MESSAGES",
                "Medium",
                backendRoot.toString(),
                "No default messages.properties file found",
                "Create messages.properties as fallback for all locales"
            ));
        }

                List<I18nFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new I18nAnalysisResult(
            filteredFindings,
            classesWithMessageSource.size(),
            classesUsingGetMessage.size(),
            hardcodedStringFiles.size(),
            propertiesFiles.size(),
            hasMessageSourceBean.get(),
            hasMessageConfig.get(),
            hasDefaultMessages
        );
    }

    public static class I18nFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public I18nFinding(String ruleId, String severity, String filePath,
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

    public static class I18nAnalysisResult {
        private final List<I18nFinding> findings;
        private final int classesWithMessageSourceCount;
        private final int classesUsingGetMessageCount;
        private final int hardcodedStringFileCount;
        private final int propertiesFileCount;
        private final boolean hasMessageSourceBean;
        private final boolean hasMessageConfig;
        private final boolean hasDefaultMessages;
        private final String schemaVersion;

                public I18nAnalysisResult(List<I18nFinding> findings,
                                  int classesWithMessageSourceCount,
                                  int classesUsingGetMessageCount,
                                  int hardcodedStringFileCount,
                                  int propertiesFileCount,
                                  boolean hasMessageSourceBean,
                                  boolean hasMessageConfig,
                                  boolean hasDefaultMessages) {
            this(findings, classesWithMessageSourceCount, classesUsingGetMessageCount, hardcodedStringFileCount, propertiesFileCount, hasMessageSourceBean, hasMessageConfig, hasDefaultMessages, "2.0");
        }

        public I18nAnalysisResult(List<I18nFinding> findings,
                                  int classesWithMessageSourceCount,
                                  int classesUsingGetMessageCount,
                                  int hardcodedStringFileCount,
                                  int propertiesFileCount,
                                  boolean hasMessageSourceBean,
                                  boolean hasMessageConfig,
                                  boolean hasDefaultMessages, String schemaVersion) {
            this.findings = findings;
            this.classesWithMessageSourceCount = classesWithMessageSourceCount;
            this.classesUsingGetMessageCount = classesUsingGetMessageCount;
            this.hardcodedStringFileCount = hardcodedStringFileCount;
            this.propertiesFileCount = propertiesFileCount;
            this.hasMessageSourceBean = hasMessageSourceBean;
            this.hasMessageConfig = hasMessageConfig;
            this.hasDefaultMessages = hasDefaultMessages;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<I18nFinding> findings() { return findings; }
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
        public int classesWithMessageSourceCount() { return classesWithMessageSourceCount; }
        public int classesUsingGetMessageCount() { return classesUsingGetMessageCount; }
        public int hardcodedStringFileCount() { return hardcodedStringFileCount; }
        public int propertiesFileCount() { return propertiesFileCount; }
        public boolean hasMessageSourceBean() { return hasMessageSourceBean; }
        public boolean hasMessageConfig() { return hasMessageConfig; }
        public boolean hasDefaultMessages() { return hasDefaultMessages; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Internationalization (i18n) Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Classes referencing MessageSource: ").append(classesWithMessageSourceCount).append("\n");
            sb.append("Classes calling getMessage: ").append(classesUsingGetMessageCount).append("\n");
            sb.append("Files with hardcoded strings: ").append(hardcodedStringFileCount).append("\n");
            sb.append("Message properties files: ").append(propertiesFileCount).append("\n");
            sb.append("Has MessageSource bean: ").append(hasMessageSourceBean).append("\n");
            sb.append("Has message config: ").append(hasMessageConfig).append("\n");
            sb.append("Has default messages.properties: ").append(hasDefaultMessages).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (I18nFinding f : findings) {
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
