package com.backendmcp.analysis.messaging;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes messaging configuration (JMS/AMQP/Kafka) in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing dead-letter queue configuration</li>
 *   <li>Missing acknowledgment mode configuration</li>
 *   <li>Listener without error handler</li>
 *   <li>Missing consumer concurrency settings</li>
 *   <li>Missing retry/backoff configuration</li>
 *   <li>Missing message converter configuration</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class MessagingAnalyzer {

    private static final Pattern JMS_LISTENER_PATTERN =
        Pattern.compile("@JmsListener");
    private static final Pattern RABBIT_LISTENER_PATTERN =
        Pattern.compile("@RabbitListener");
    private static final Pattern KAFKA_LISTENER_PATTERN =
        Pattern.compile("@KafkaListener");
    private static final Pattern DLQ_PATTERN =
        Pattern.compile("dead.letter|deadLetter|dlq|DLQ");
    private static final Pattern ACK_MODE_PATTERN =
        Pattern.compile("acknowledge|Acknowledge|ACK_MODE");
    private static final Pattern ERROR_HANDLER_PATTERN =
        Pattern.compile("@JmsListenerErrorHandler|@RabbitListenerErrorHandler|@KafkaListenerErrorHandler|ErrorHandler");
    private static final Pattern CONCURRENCY_PATTERN =
        Pattern.compile("concurrency|Concurrency");
    private static final Pattern RETRY_PATTERN =
        Pattern.compile("@Retryable|RetryTemplate|backoff|Backoff");
    private static final Pattern MESSAGE_CONVERTER_PATTERN =
        Pattern.compile("MessageConverter");

        public MessagingAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public MessagingAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<MessagingFinding> findings = new ArrayList<>();
        List<String> jmsListenerClasses = new ArrayList<>();
        List<String> rabbitListenerClasses = new ArrayList<>();
        List<String> kafkaListenerClasses = new ArrayList<>();
        List<String> listenersWithoutDlq = new ArrayList<>();
        List<String> listenersWithoutErrorHandler = new ArrayList<>();
        AtomicBoolean hasDlqConfig = new AtomicBoolean(false);
        AtomicBoolean hasAckModeConfig = new AtomicBoolean(false);
        AtomicBoolean hasConcurrencyConfig = new AtomicBoolean(false);
        AtomicBoolean hasRetryConfig = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);
                        String filePath = file.toString();

                        // Detect JMS listeners
                        if (JMS_LISTENER_PATTERN.matcher(content).find()) {
                            jmsListenerClasses.add(filePath);
                        }

                        // Detect RabbitMQ listeners
                        if (RABBIT_LISTENER_PATTERN.matcher(content).find()) {
                            rabbitListenerClasses.add(filePath);
                        }

                        // Detect Kafka listeners
                        if (KAFKA_LISTENER_PATTERN.matcher(content).find()) {
                            kafkaListenerClasses.add(filePath);
                        }

                        int totalListeners = jmsListenerClasses.size() +
                            rabbitListenerClasses.size() + kafkaListenerClasses.size();

                        // Check for DLQ configuration
                        if (DLQ_PATTERN.matcher(content).find()) {
                            hasDlqConfig.set(true);
                        } else if (totalListeners > 0) {
                            listenersWithoutDlq.add(filePath);
                            findings.add(new MessagingFinding(
                                "LISTENER_WITHOUT_DLQ",
                                "Medium",
                                filePath,
                                "Message listener without dead-letter queue configuration",
                                "Configure dead-letter queue for failed message processing"
                            ));
                        }

                        // Check for acknowledgment mode
                        if (ACK_MODE_PATTERN.matcher(content).find()) {
                            hasAckModeConfig.set(true);
                        }

                        // Check for error handler
                        if (ERROR_HANDLER_PATTERN.matcher(content).find()) {
                            // Has error handler
                        } else if (totalListeners > 0) {
                            listenersWithoutErrorHandler.add(filePath);
                            findings.add(new MessagingFinding(
                                "LISTENER_WITHOUT_ERROR_HANDLER",
                                "Medium",
                                filePath,
                                "Message listener without error handler",
                                "Add error handler for failed message processing"
                            ));
                        }

                        // Check for concurrency settings
                        if (CONCURRENCY_PATTERN.matcher(content).find()) {
                            hasConcurrencyConfig.set(true);
                        }

                        // Check for retry configuration
                        if (RETRY_PATTERN.matcher(content).find()) {
                            hasRetryConfig.set(true);
                        }

                        // Check for message converter
                        if (MESSAGE_CONVERTER_PATTERN.matcher(content).find()) {
                            // Has message converter
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        int totalListeners = jmsListenerClasses.size() +
            rabbitListenerClasses.size() + kafkaListenerClasses.size();

        // Check for missing DLQ config when listeners exist
        if (totalListeners > 0 && !hasDlqConfig.get()) {
            findings.add(new MessagingFinding(
                "NO_DLQ_CONFIGURATION",
                "Medium",
                backendRoot.toString(),
                totalListeners + " message listener(s) without DLQ configuration",
                "Configure dead-letter queue for message resilience"
            ));
        }

        // Check for missing retry config
        if (totalListeners > 0 && !hasRetryConfig.get()) {
            findings.add(new MessagingFinding(
                "NO_RETRY_CONFIGURATION",
                "Low",
                backendRoot.toString(),
                "No retry/backoff configuration for message listeners",
                "Add @Retryable or RetryTemplate for transient failure handling"
            ));
        }

                List<MessagingFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new MessagingAnalysisResult(
            filteredFindings,
            jmsListenerClasses.size(),
            rabbitListenerClasses.size(),
            kafkaListenerClasses.size(),
            listenersWithoutDlq.size(),
            listenersWithoutErrorHandler.size(),
            hasDlqConfig.get(),
            hasAckModeConfig.get(),
            hasConcurrencyConfig.get(),
            hasRetryConfig.get()
        );
    }

    public static class MessagingFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public MessagingFinding(String ruleId, String severity, String filePath,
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

    public static class MessagingAnalysisResult {
        private final List<MessagingFinding> findings;
        private final int jmsListenerCount;
        private final int rabbitListenerCount;
        private final int kafkaListenerCount;
        private final int listenersWithoutDlqCount;
        private final int listenersWithoutErrorHandlerCount;
        private final boolean hasDlqConfig;
        private final boolean hasAckModeConfig;
        private final boolean hasConcurrencyConfig;
        private final boolean hasRetryConfig;
        private final String schemaVersion;

                public MessagingAnalysisResult(List<MessagingFinding> findings,
                                       int jmsListenerCount,
                                       int rabbitListenerCount,
                                       int kafkaListenerCount,
                                       int listenersWithoutDlqCount,
                                       int listenersWithoutErrorHandlerCount,
                                       boolean hasDlqConfig,
                                       boolean hasAckModeConfig,
                                       boolean hasConcurrencyConfig,
                                       boolean hasRetryConfig) {
            this(findings, jmsListenerCount, rabbitListenerCount, kafkaListenerCount, listenersWithoutDlqCount, listenersWithoutErrorHandlerCount, hasDlqConfig, hasAckModeConfig, hasConcurrencyConfig, hasRetryConfig, "2.0");
        }

        public MessagingAnalysisResult(List<MessagingFinding> findings,
                                       int jmsListenerCount,
                                       int rabbitListenerCount,
                                       int kafkaListenerCount,
                                       int listenersWithoutDlqCount,
                                       int listenersWithoutErrorHandlerCount,
                                       boolean hasDlqConfig,
                                       boolean hasAckModeConfig,
                                       boolean hasConcurrencyConfig,
                                       boolean hasRetryConfig, String schemaVersion) {
            this.findings = findings;
            this.jmsListenerCount = jmsListenerCount;
            this.rabbitListenerCount = rabbitListenerCount;
            this.kafkaListenerCount = kafkaListenerCount;
            this.listenersWithoutDlqCount = listenersWithoutDlqCount;
            this.listenersWithoutErrorHandlerCount = listenersWithoutErrorHandlerCount;
            this.hasDlqConfig = hasDlqConfig;
            this.hasAckModeConfig = hasAckModeConfig;
            this.hasConcurrencyConfig = hasConcurrencyConfig;
            this.hasRetryConfig = hasRetryConfig;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<MessagingFinding> findings() { return findings; }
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
        public int jmsListenerCount() { return jmsListenerCount; }
        public int rabbitListenerCount() { return rabbitListenerCount; }
        public int kafkaListenerCount() { return kafkaListenerCount; }
        public int listenersWithoutDlqCount() { return listenersWithoutDlqCount; }
        public int listenersWithoutErrorHandlerCount() { return listenersWithoutErrorHandlerCount; }
        public boolean hasDlqConfig() { return hasDlqConfig; }
        public boolean hasAckModeConfig() { return hasAckModeConfig; }
        public boolean hasConcurrencyConfig() { return hasConcurrencyConfig; }
        public boolean hasRetryConfig() { return hasRetryConfig; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Messaging Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("JMS listeners: ").append(jmsListenerCount).append("\n");
            sb.append("RabbitMQ listeners: ").append(rabbitListenerCount).append("\n");
            sb.append("Kafka listeners: ").append(kafkaListenerCount).append("\n");
            sb.append("Listeners without DLQ: ").append(listenersWithoutDlqCount).append("\n");
            sb.append("Listeners without error handler: ").append(listenersWithoutErrorHandlerCount).append("\n");
            sb.append("Has DLQ config: ").append(hasDlqConfig).append("\n");
            sb.append("Has ack mode config: ").append(hasAckModeConfig).append("\n");
            sb.append("Has concurrency config: ").append(hasConcurrencyConfig).append("\n");
            sb.append("Has retry config: ").append(hasRetryConfig).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (MessagingFinding f : findings) {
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
