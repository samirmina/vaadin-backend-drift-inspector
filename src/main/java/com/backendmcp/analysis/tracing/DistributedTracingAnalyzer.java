package com.backendmcp.analysis.tracing;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes distributed tracing instrumentation in Spring Boot applications.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing OpenTelemetry / Spring Cloud Sleuth dependencies</li>
 *   <li>Services without @Span or @NewSpan annotations</li>
 *   <li>Missing trace ID propagation in REST templates</li>
 *   <li>Missing baggage propagation</li>
 *   <li>Services without sampling configuration</li>
 *   <li>Missing exporter configuration (Zipkin, Jaeger, OTLP)</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class DistributedTracingAnalyzer {

    private static final Pattern OPENTELEMETRY_DEP =
        Pattern.compile("opentelemetry-spring[^\"']*");
    private static final Pattern SPRING_CLOUD_SLEUTH_DEP =
        Pattern.compile("spring-cloud-starter-sleuth");
    private static final Pattern SPAN_ANNOTATION =
        Pattern.compile("@(Span|NewSpan|ContinueSpan|WithSpan)");
    private static final Pattern TRACE_ID_INJECTION =
        Pattern.compile("(?i)(traceId|trace-id|X-B3-TraceId|x-b3-traceid)");
    private static final Pattern BAGGAGE_PROPAGATION =
        Pattern.compile("(?i)baggage");
    private static final Pattern SAMPLING_CONFIG =
        Pattern.compile("(?i)(sampling|sampler|trace.sampling)");
    private static final Pattern EXPORTER_CONFIG =
        Pattern.compile("(?i)(zipkin|jaeger|otlp|exporter)");
    private static final Pattern REST_CALL_WITHOUT_SPAN =
        Pattern.compile("(restTemplate|webClient)\\.(get|post|put|delete|patch|exchange)\\s*\\(");

        public DistributedTracingAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public DistributedTracingAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<TracingFinding> findings = new ArrayList<>();
        AtomicInteger spansFound = new AtomicInteger(0);
        AtomicInteger servicesWithoutTracing = new AtomicInteger(0);
        AtomicInteger missingTraceId = new AtomicInteger(0);
        AtomicInteger missingBaggage = new AtomicInteger(0);
        AtomicInteger missingSampling = new AtomicInteger(0);
        AtomicInteger missingExporter = new AtomicInteger(0);
        AtomicInteger otelPresent = new AtomicInteger(0);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        String content = Files.readString(file);
                        String filePath = file.toString();

                        // Check for OpenTelemetry / Sleuth dependencies
                        if (OPENTELEMETRY_DEP.matcher(content).find() ||
                            SPRING_CLOUD_SLEUTH_DEP.matcher(content).find()) {
                            otelPresent.incrementAndGet();
                        }

                        // Detect span annotations
                        Matcher spanMatcher = SPAN_ANNOTATION.matcher(content);
                        while (spanMatcher.find()) {
                            spansFound.incrementAndGet();
                        }

                        // Check for trace ID propagation
                        if (!TRACE_ID_INJECTION.matcher(content).find()) {
                            missingTraceId.incrementAndGet();
                            findings.add(new TracingFinding(
                                "TRACE_ID_MISSING",
                                "Medium",
                                filePath,
                                1,
                                "No trace ID propagation found",
                                "Add trace ID headers to outgoing requests"
                            ));
                        }

                        // Check for baggage propagation
                        if (!BAGGAGE_PROPAGATION.matcher(content).find()) {
                            missingBaggage.incrementAndGet();
                            findings.add(new TracingFinding(
                                "BAGGAGE_MISSING",
                                "Low",
                                filePath,
                                1,
                                "No baggage propagation found",
                                "Add baggage header propagation for cross-service context"
                            ));
                        }

                        // Check for sampling configuration
                        if (!SAMPLING_CONFIG.matcher(content).find()) {
                            missingSampling.incrementAndGet();
                            findings.add(new TracingFinding(
                                "SAMPLING_NOT_CONFIGURED",
                                "Low",
                                filePath,
                                1,
                                "No tracing sampling configuration found",
                                "Configure trace sampling rates (e.g., management.tracing.sampling.probability)"
                            ));
                        }

                        // Check for exporter configuration
                        if (!EXPORTER_CONFIG.matcher(content).find()) {
                            missingExporter.incrementAndGet();
                            findings.add(new TracingFinding(
                                "EXPORTER_NOT_CONFIGURED",
                                "Medium",
                                filePath,
                                1,
                                "No tracing exporter configured (Zipkin, Jaeger, OTLP)",
                                "Configure a tracing exporter backend"
                            ));
                        }

                        // Check for REST calls without span annotations
                        Matcher restMatcher = REST_CALL_WITHOUT_SPAN.matcher(content);
                        while (restMatcher.find()) {
                            if (!SPAN_ANNOTATION.matcher(content).find()) {
                                servicesWithoutTracing.incrementAndGet();
                                int lineNum = content.substring(0, restMatcher.start()).split("\n").length;
                                findings.add(new TracingFinding(
                                    "REST_CALL_NO_SPAN",
                                    "Medium",
                                    filePath,
                                    lineNum,
                                    "REST call without distributed tracing span",
                                    "Add @NewSpan or @Span annotation to traced methods"
                                ));
                            }
                        }

                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

                List<TracingFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new DistributedTracingAnalysisResult(
            filteredFindings,
            spansFound.get(),
            servicesWithoutTracing.get(),
            missingTraceId.get(),
            missingBaggage.get(),
            missingSampling.get(),
            missingExporter.get(),
            otelPresent.get() > 0
        );
    }

    public static class TracingFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final int lineNumber;
        private final String description;
        private final String recommendation;

        public TracingFinding(String ruleId, String severity, String filePath,
                              int lineNumber, String description, String recommendation) {
            this.ruleId = ruleId;
            this.severity = severity;
            this.filePath = filePath;
            this.lineNumber = lineNumber;
            this.description = description;
            this.recommendation = recommendation;
        }

        public String ruleId() { return ruleId; }
        public String severity() { return severity; }
        public String filePath() { return filePath; }
        public int lineNumber() { return lineNumber; }
        public String description() { return description; }
        public String recommendation() { return recommendation; }
    }

    public static class DistributedTracingAnalysisResult {
        private final List<TracingFinding> findings;
        private final int spansFound;
        private final int servicesWithoutTracing;
        private final int missingTraceId;
        private final int missingBaggage;
        private final int missingSampling;
        private final int missingExporter;
        private final boolean otelPresent;
        private final String schemaVersion;

                public DistributedTracingAnalysisResult(List<TracingFinding> findings,
                                                int spansFound,
                                                int servicesWithoutTracing,
                                                int missingTraceId,
                                                int missingBaggage,
                                                int missingSampling,
                                                int missingExporter,
                                                boolean otelPresent) {
            this(findings, spansFound, servicesWithoutTracing, missingTraceId, missingBaggage, missingSampling, missingExporter, otelPresent, "2.0");
        }

        public DistributedTracingAnalysisResult(List<TracingFinding> findings,
                                                int spansFound,
                                                int servicesWithoutTracing,
                                                int missingTraceId,
                                                int missingBaggage,
                                                int missingSampling,
                                                int missingExporter,
                                                boolean otelPresent, String schemaVersion) {
            this.findings = findings;
            this.spansFound = spansFound;
            this.servicesWithoutTracing = servicesWithoutTracing;
            this.missingTraceId = missingTraceId;
            this.missingBaggage = missingBaggage;
            this.missingSampling = missingSampling;
            this.missingExporter = missingExporter;
            this.otelPresent = otelPresent;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<TracingFinding> findings() { return findings; }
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
        public int spansFound() { return spansFound; }
        public int servicesWithoutTracing() { return servicesWithoutTracing; }
        public int missingTraceId() { return missingTraceId; }
        public int missingBaggage() { return missingBaggage; }
        public int missingSampling() { return missingSampling; }
        public int missingExporter() { return missingExporter; }
        public boolean otelPresent() { return otelPresent; }
        public boolean hasMedium() { return mediumCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Distributed Tracing Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("OpenTelemetry/Sleuth present: ").append(otelPresent).append("\n");
            sb.append("Spans found: ").append(spansFound).append("\n");
            sb.append("Services without tracing: ").append(servicesWithoutTracing).append("\n");
            sb.append("Missing trace ID: ").append(missingTraceId).append("\n");
            sb.append("Missing baggage: ").append(missingBaggage).append("\n");
            sb.append("Missing sampling config: ").append(missingSampling).append("\n");
            sb.append("Missing exporter: ").append(missingExporter).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (TracingFinding f : findings) {
                sb.append("[").append(f.severity()).append("] ")
                    .append(f.ruleId()).append(" - ")
                    .append(f.filePath()).append(":").append(f.lineNumber()).append(": ")
                    .append(f.description()).append("\n")
                    .append("  Recommendation: ").append(f.recommendation()).append("\n");
            }
            return sb.toString();
        }
    }
}
