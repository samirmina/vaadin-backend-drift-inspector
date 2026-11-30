package com.backendmcp.analysis.async;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes async and reactive programming patterns in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Blocking calls ({@code Thread.sleep}, {@code .get()}, {@code .join()}) in async methods</li>
 *   <li>{@code @Async} methods without {@code @EnableAsync}</li>
 *   <li>Reactive endpoints with blocking I/O</li>
 *   <li>Missing error handlers on {@code Mono}/{@code Flux} chains</li>
 *   <li>Synchronous calls in {@code CompletableFuture} chains</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class AsyncReactiveAnalyzer {

    private static final Pattern ASYNC_PATTERN = Pattern.compile("@Async");
    private static final Pattern ENABLE_ASYNC_PATTERN = Pattern.compile("@EnableAsync");
    private static final Pattern COMPLETABLE_FUTURE_PATTERN = Pattern.compile("CompletableFuture");
    private static final Pattern MONO_PATTERN = Pattern.compile("Mono");
    private static final Pattern FLUX_PATTERN = Pattern.compile("Flux");
    private static final Pattern BLOCKING_CALL_PATTERN =
        Pattern.compile("(Thread\\.sleep|\\.get\\(\\)|\\.join\\(\\)|\\.await\\(\\)|\\.block\\(\\))");
    private static final Pattern ERROR_HANDLER_PATTERN =
        Pattern.compile("(\\.onError\\w*|\\.doOnError|\\.exceptionally|\\.handle)");
    private static final Pattern SYNC_IO_PATTERN =
        Pattern.compile("(FileInputStream|FileOutputStream|FileReader|FileWriter|" +
            "BufferedReader|BufferedWriter|URLConnection\\.getInputStream)");

        public AsyncReactiveAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public AsyncReactiveAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<AsyncReactiveFinding> findings = new ArrayList<>();
        List<String> asyncMethods = new ArrayList<>();
        List<String> reactiveMethods = new ArrayList<>();
        List<String> completableFutureMethods = new ArrayList<>();
        List<String> classesWithBlockingInAsync = new ArrayList<>();
        List<String> classesWithBlockingInReactive = new ArrayList<>();
        AtomicBoolean hasEnableAsync = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);
                        String filePath = file.toString();

                        // Detect @EnableAsync
                        if (ENABLE_ASYNC_PATTERN.matcher(content).find()) {
                            hasEnableAsync.set(true);
                        }

                        // Detect @Async methods
                        if (ASYNC_PATTERN.matcher(content).find()) {
                            asyncMethods.add(filePath);

                            // Check for blocking calls in async methods
                            for (int i = 0; i < lines.size(); i++) {
                                String line = lines.get(i);
                                if (line.contains("@Async")) {
                                    // Check subsequent lines in the method body
                                    for (int j = i + 1; j < Math.min(i + 50, lines.size()); j++) {
                                        String methodLine = lines.get(j);
                                        if (BLOCKING_CALL_PATTERN.matcher(methodLine).find()) {
                                            classesWithBlockingInAsync.add(filePath);
                                            findings.add(new AsyncReactiveFinding(
                                                "BLOCKING_CALL_IN_ASYNC",
                                                "High",
                                                filePath,
                                                "Blocking call in @Async method",
                                                "Use CompletableFuture.supplyAsync or run in a separate thread pool"
                                            ));
                                            break;
                                        }
                                        if (methodLine.trim().equals("}")) {
                                            break;
                                        }
                                    }
                                }
                            }
                        }

                        // Detect reactive methods (Mono/Flux return types)
                        if (MONO_PATTERN.matcher(content).find() ||
                            FLUX_PATTERN.matcher(content).find()) {
                            reactiveMethods.add(filePath);

                            // Check for blocking calls in reactive chains
                            for (String line : lines) {
                                if (BLOCKING_CALL_PATTERN.matcher(line).find() &&
                                    (line.contains("Mono") || line.contains("Flux"))) {
                                    classesWithBlockingInReactive.add(filePath);
                                    findings.add(new AsyncReactiveFinding(
                                        "BLOCKING_CALL_IN_REACTIVE",
                                        "High",
                                        filePath,
                                        "Blocking call in reactive chain (Mono/Flux)",
                                        "Use non-blocking I/O or subscribeOn boundedElastic()"
                                    ));
                                    break;
                                }
                            }

                            // Check for missing error handlers
                            if (MONO_PATTERN.matcher(content).find() ||
                                FLUX_PATTERN.matcher(content).find()) {
                                if (!ERROR_HANDLER_PATTERN.matcher(content).find()) {
                                    findings.add(new AsyncReactiveFinding(
                                        "REACTIVE_WITHOUT_ERROR_HANDLER",
                                        "Medium",
                                        filePath,
                                        "Reactive chain (Mono/Flux) without error handler",
                                        "Add .onErrorReturn, .onErrorResume, or .doOnError"
                                    ));
                                }
                            }
                        }

                        // Detect CompletableFuture methods
                        if (COMPLETABLE_FUTURE_PATTERN.matcher(content).find()) {
                            completableFutureMethods.add(filePath);

                            // Check for .get() calls (blocking)
                            for (String line : lines) {
                                if (line.contains(".get()") &&
                                    line.contains("CompletableFuture")) {
                                    findings.add(new AsyncReactiveFinding(
                                        "BLOCKING_GET_ON_COMPLETABLE_FUTURE",
                                        "Medium",
                                        filePath,
                                        "CompletableFuture.get() blocks the calling thread",
                                        "Use .thenApply, .thenAccept, or .join with timeout"
                                    ));
                                    break;
                                }
                            }
                        }

                        // Detect sync I/O in async/reactive contexts
                        for (String line : lines) {
                            if (SYNC_IO_PATTERN.matcher(line).find() &&
                                (line.contains("@Async") || line.contains("Mono") ||
                                 line.contains("Flux") || line.contains("CompletableFuture"))) {
                                findings.add(new AsyncReactiveFinding(
                                    "SYNC_IO_IN_ASYNC_CONTEXT",
                                    "High",
                                    filePath,
                                    "Synchronous I/O in async/reactive context",
                                    "Use non-blocking I/O or run in a dedicated thread pool"
                                ));
                                break;
                            }
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for @Async without @EnableAsync
        if (!asyncMethods.isEmpty() && !hasEnableAsync.get()) {
            findings.add(new AsyncReactiveFinding(
                "ASYNC_WITHOUT_ENABLE_ASYNC",
                "High",
                backendRoot.toString(),
                "@Async methods exist but @EnableAsync is missing",
                "Add @EnableAsync to a @Configuration class"
            ));
        }

                List<AsyncReactiveFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new AsyncReactiveAnalysisResult(
            filteredFindings,
            asyncMethods.size(),
            reactiveMethods.size(),
            completableFutureMethods.size(),
            classesWithBlockingInAsync.size(),
            classesWithBlockingInReactive.size(),
            hasEnableAsync.get()
        );
    }

    public static class AsyncReactiveFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public AsyncReactiveFinding(String ruleId, String severity, String filePath,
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

    public static class AsyncReactiveAnalysisResult {
        private final List<AsyncReactiveFinding> findings;
        private final int asyncMethodCount;
        private final int reactiveMethodCount;
        private final int completableFutureCount;
        private final int blockingInAsyncCount;
        private final int blockingInReactiveCount;
        private final boolean hasEnableAsync;
        private final String schemaVersion;

                public AsyncReactiveAnalysisResult(List<AsyncReactiveFinding> findings,
                                           int asyncMethodCount,
                                           int reactiveMethodCount,
                                           int completableFutureCount,
                                           int blockingInAsyncCount,
                                           int blockingInReactiveCount,
                                           boolean hasEnableAsync) {
            this(findings, asyncMethodCount, reactiveMethodCount, completableFutureCount, blockingInAsyncCount, blockingInReactiveCount, hasEnableAsync, "2.0");
        }

        public AsyncReactiveAnalysisResult(List<AsyncReactiveFinding> findings,
                                           int asyncMethodCount,
                                           int reactiveMethodCount,
                                           int completableFutureCount,
                                           int blockingInAsyncCount,
                                           int blockingInReactiveCount,
                                           boolean hasEnableAsync, String schemaVersion) {
            this.findings = findings;
            this.asyncMethodCount = asyncMethodCount;
            this.reactiveMethodCount = reactiveMethodCount;
            this.completableFutureCount = completableFutureCount;
            this.blockingInAsyncCount = blockingInAsyncCount;
            this.blockingInReactiveCount = blockingInReactiveCount;
            this.hasEnableAsync = hasEnableAsync;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<AsyncReactiveFinding> findings() { return findings; }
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
        public int asyncMethodCount() { return asyncMethodCount; }
        public int reactiveMethodCount() { return reactiveMethodCount; }
        public int completableFutureCount() { return completableFutureCount; }
        public int blockingInAsyncCount() { return blockingInAsyncCount; }
        public int blockingInReactiveCount() { return blockingInReactiveCount; }
        public boolean hasEnableAsync() { return hasEnableAsync; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Async/Reactive Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("@Async methods: ").append(asyncMethodCount).append("\n");
            sb.append("Reactive methods (Mono/Flux): ").append(reactiveMethodCount).append("\n");
            sb.append("CompletableFuture methods: ").append(completableFutureCount).append("\n");
            sb.append("Classes with blocking in @Async: ").append(blockingInAsyncCount).append("\n");
            sb.append("Classes with blocking in reactive: ").append(blockingInReactiveCount).append("\n");
            sb.append("Has @EnableAsync: ").append(hasEnableAsync).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (AsyncReactiveFinding f : findings) {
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
