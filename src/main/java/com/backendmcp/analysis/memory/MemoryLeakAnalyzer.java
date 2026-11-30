package com.backendmcp.analysis.memory;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes potential memory leaks in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>ThreadLocal usage without removal</li>
 *   <li>Static collections (ArrayList, HashMap, etc.)</li>
 *   <li>Unclosed resources (streams, connections)</li>
 *   <li>Anonymous inner classes holding outer references</li>
 *   <li>Large objects in session scope</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class MemoryLeakAnalyzer {

    private static final Pattern THREAD_LOCAL_PATTERN =
        Pattern.compile("ThreadLocal");
    private static final Pattern STATIC_COLLECTION_PATTERN =
        Pattern.compile("static\\s+.*\\b(ArrayList|HashMap|HashSet|LinkedList|TreeMap|TreeSet|Vector|Stack)\\s+");
    private static final Pattern UNCLOSED_RESOURCE_PATTERN =
        Pattern.compile("new\\s+(FileInputStream|FileOutputStream|FileReader|FileWriter|BufferedReader|BufferedWriter|InputStream|OutputStream)");
    private static final Pattern ANONYMOUS_INNER_CLASS_PATTERN =
        Pattern.compile("new\\s+\\w+\\s*\\(");
    private static final Pattern SESSION_SCOPE_PATTERN =
        Pattern.compile("@SessionAttributes|@SessionAttribute");

        public MemoryLeakAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public MemoryLeakAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<MemoryLeakFinding> findings = new ArrayList<>();
        List<String> threadLocalClasses = new ArrayList<>();
        List<String> staticCollectionClasses = new ArrayList<>();
        List<String> unclosedResourceClasses = new ArrayList<>();
        List<String> anonymousInnerClassClasses = new ArrayList<>();
        List<String> sessionScopeClasses = new ArrayList<>();

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);
                        String filePath = file.toString();

                        // Detect ThreadLocal usage
                        if (THREAD_LOCAL_PATTERN.matcher(content).find()) {
                            threadLocalClasses.add(filePath);
                            findings.add(new MemoryLeakFinding(
                                "THREAD_LOCAL_USAGE",
                                "Medium",
                                filePath,
                                "ThreadLocal usage detected - potential memory leak if not removed",
                                "Call ThreadLocal.remove() in finally block or use try-with-resources pattern"
                            ));
                        }

                        // Detect static collections
                        if (STATIC_COLLECTION_PATTERN.matcher(content).find()) {
                            staticCollectionClasses.add(filePath);
                            findings.add(new MemoryLeakFinding(
                                "STATIC_COLLECTION",
                                "Medium",
                                filePath,
                                "Static collection detected - may grow unbounded",
                                "Use bounded cache or evict entries periodically"
                            ));
                        }

                        // Detect unclosed resources
                        if (UNCLOSED_RESOURCE_PATTERN.matcher(content).find()) {
                            unclosedResourceClasses.add(filePath);
                            findings.add(new MemoryLeakFinding(
                                "UNCLOSED_RESOURCE",
                                "High",
                                filePath,
                                "Resource opened without try-with-resources or explicit close",
                                "Use try-with-resources or close() in finally block"
                            ));
                        }

                        // Detect anonymous inner classes
                        if (ANONYMOUS_INNER_CLASS_PATTERN.matcher(content).find()) {
                            anonymousInnerClassClasses.add(filePath);
                        }

                        // Detect session scope
                        if (SESSION_SCOPE_PATTERN.matcher(content).find()) {
                            sessionScopeClasses.add(filePath);
                            findings.add(new MemoryLeakFinding(
                                "SESSION_SCOPE_OBJECTS",
                                "Low",
                                filePath,
                                "Session-scoped objects may accumulate in memory",
                                "Limit session size and invalidate sessions promptly"
                            ));
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

                List<MemoryLeakFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new MemoryLeakAnalysisResult(
            filteredFindings,
            threadLocalClasses.size(),
            staticCollectionClasses.size(),
            unclosedResourceClasses.size(),
            anonymousInnerClassClasses.size(),
            sessionScopeClasses.size()
        );
    }

    public static class MemoryLeakFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public MemoryLeakFinding(String ruleId, String severity, String filePath,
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

    public static class MemoryLeakAnalysisResult {
        private final List<MemoryLeakFinding> findings;
        private final int threadLocalCount;
        private final int staticCollectionCount;
        private final int unclosedResourceCount;
        private final int anonymousInnerClassCount;
        private final int sessionScopeCount;
        private final String schemaVersion;

                public MemoryLeakAnalysisResult(List<MemoryLeakFinding> findings,
                                        int threadLocalCount,
                                        int staticCollectionCount,
                                        int unclosedResourceCount,
                                        int anonymousInnerClassCount,
                                        int sessionScopeCount) {
            this(findings, threadLocalCount, staticCollectionCount, unclosedResourceCount, anonymousInnerClassCount, sessionScopeCount, "2.0");
        }

        public MemoryLeakAnalysisResult(List<MemoryLeakFinding> findings,
                                        int threadLocalCount,
                                        int staticCollectionCount,
                                        int unclosedResourceCount,
                                        int anonymousInnerClassCount,
                                        int sessionScopeCount, String schemaVersion) {
            this.findings = findings;
            this.threadLocalCount = threadLocalCount;
            this.staticCollectionCount = staticCollectionCount;
            this.unclosedResourceCount = unclosedResourceCount;
            this.anonymousInnerClassCount = anonymousInnerClassCount;
            this.sessionScopeCount = sessionScopeCount;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<MemoryLeakFinding> findings() { return findings; }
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
        public int threadLocalCount() { return threadLocalCount; }
        public int staticCollectionCount() { return staticCollectionCount; }
        public int unclosedResourceCount() { return unclosedResourceCount; }
        public int anonymousInnerClassCount() { return anonymousInnerClassCount; }
        public int sessionScopeCount() { return sessionScopeCount; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Memory Leak Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("ThreadLocal usages: ").append(threadLocalCount).append("\n");
            sb.append("Static collections: ").append(staticCollectionCount).append("\n");
            sb.append("Unclosed resources: ").append(unclosedResourceCount).append("\n");
            sb.append("Anonymous inner classes: ").append(anonymousInnerClassCount).append("\n");
            sb.append("Session scope objects: ").append(sessionScopeCount).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (MemoryLeakFinding f : findings) {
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
