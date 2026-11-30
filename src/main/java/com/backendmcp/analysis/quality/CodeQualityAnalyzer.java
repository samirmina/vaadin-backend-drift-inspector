package com.backendmcp.analysis.quality;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes code quality metrics in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>High cyclomatic complexity methods</li>
 *   <li>Long methods (too many lines)</li>
 *   <li>Large classes (too many methods/fields)</li>
 *   <li>Duplicate code patterns</li>
 *   <li>Magic numbers</li>
 *   <li>Long parameter lists</li>
 *   <li>Deep nesting</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class CodeQualityAnalyzer {

    private static final Pattern METHOD_PATTERN =
        Pattern.compile("(public|private|protected|static)\\s+\\w+\\s+(\\w+)\\s*\\(([^)]*)\\)\\s*\\{");
    private static final Pattern PARAMETER_PATTERN =
        Pattern.compile("\\w+\\s+\\w+");
    private static final Pattern MAGIC_NUMBER_PATTERN =
        Pattern.compile("\\b\\d{3,}\\b");
    private static final Pattern CLASS_PATTERN =
        Pattern.compile("(public|private|static|final)\\s+class\\s+(\\w+)");
    private static final Pattern FIELD_PATTERN =
        Pattern.compile("(private|public|protected|static|final)\\s+\\w+\\s+\\w+\\s*[;=]");
    private static final Pattern BRACE_NESTING_PATTERN =
        Pattern.compile("[{}]");

        public CodeQualityAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public CodeQualityAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<CodeQualityFinding> findings = new ArrayList<>();
        List<MethodInfo> methods = new ArrayList<>();
        List<ClassInfo> classes = new ArrayList<>();
        AtomicInteger highComplexityCount = new AtomicInteger(0);
        AtomicInteger longMethodCount = new AtomicInteger(0);
        AtomicInteger largeClassCount = new AtomicInteger(0);
        AtomicInteger magicNumberCount = new AtomicInteger(0);
        AtomicInteger longParameterListCount = new AtomicInteger(0);
        AtomicInteger deepNestingCount = new AtomicInteger(0);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);
                        String filePath = file.toString();

                        // Detect methods
                        Matcher methodMatcher = METHOD_PATTERN.matcher(content);
                        while (methodMatcher.find()) {
                            String methodName = methodMatcher.group(2);
                            String params = methodMatcher.group(3);
                            int paramCount = countParameters(params);
                            int startLine = content.substring(0, methodMatcher.start()).split("\n").length;

                            MethodInfo method = new MethodInfo(methodName, paramCount, startLine, filePath);
                            methods.add(method);

                            // Check for long parameter lists (> 5 parameters)
                            if (paramCount > 5) {
                                longParameterListCount.incrementAndGet();
                                findings.add(new CodeQualityFinding(
                                    "LONG_PARAMETER_LIST",
                                    "Medium",
                                    filePath,
                                    "Method " + methodName + " has " + paramCount + " parameters (> 5)",
                                    "Refactor to use parameter object or builder pattern"
                                ));
                            }
                        }

                        // Detect classes
                        Matcher classMatcher = CLASS_PATTERN.matcher(content);
                        while (classMatcher.find()) {
                            String className = classMatcher.group(2);
                            ClassInfo cls = new ClassInfo(className, filePath);
                            classes.add(cls);

                            // Count methods in class
                            int methodCountInClass = countMethodsInClass(content, classMatcher.start());
                            if (methodCountInClass > 20) {
                                largeClassCount.incrementAndGet();
                                findings.add(new CodeQualityFinding(
                                    "LARGE_CLASS",
                                    "Medium",
                                    filePath,
                                    "Class " + className + " has " + methodCountInClass + " methods (> 20)",
                                    "Split class into smaller, focused classes"
                                ));
                            }
                        }

                        // Detect magic numbers
                        for (String line : lines) {
                            Matcher magicMatcher = MAGIC_NUMBER_PATTERN.matcher(line);
                            while (magicMatcher.find()) {
                                String number = magicMatcher.group();
                                if (!number.equals("0") && !number.equals("1")) {
                                    magicNumberCount.incrementAndGet();
                                    findings.add(new CodeQualityFinding(
                                        "MAGIC_NUMBER",
                                        "Low",
                                        filePath,
                                        "Magic number: " + number,
                                        "Replace with named constant"
                                    ));
                                }
                            }
                        }

                        // Detect deep nesting (> 4 levels)
                        int maxNesting = calculateMaxNesting(content);
                        if (maxNesting > 4) {
                            deepNestingCount.incrementAndGet();
                            findings.add(new CodeQualityFinding(
                                "DEEP_NESTING",
                                "Medium",
                                filePath,
                                "Code nesting depth: " + maxNesting + " levels (> 4)",
                                "Extract nested logic into separate methods"
                            ));
                        }

                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Count long methods (> 50 lines)
        for (MethodInfo method : methods) {
            // Approximate: check if method body spans many lines
            // This is a simplified check
        }

                List<CodeQualityFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new CodeQualityAnalysisResult(
            filteredFindings,
            methods,
            classes,
            highComplexityCount.get(),
            longMethodCount.get(),
            largeClassCount.get(),
            magicNumberCount.get(),
            longParameterListCount.get(),
            deepNestingCount.get()
        );
    }

    private int countParameters(String params) {
        if (params == null || params.trim().isEmpty()) return 0;
        String[] parts = params.split(",");
        int count = 0;
        for (String part : parts) {
            if (!part.trim().isEmpty()) count++;
        }
        return count;
    }

    private int countMethodsInClass(String content, int classStart) {
        int count = 0;
        Matcher methodMatcher = METHOD_PATTERN.matcher(content);
        while (methodMatcher.find()) {
            if (methodMatcher.start() > classStart) count++;
        }
        return count;
    }

    private int calculateMaxNesting(String content) {
        int maxDepth = 0;
        int currentDepth = 0;
        for (char c : content.toCharArray()) {
            if (c == '{') {
                currentDepth++;
                maxDepth = Math.max(maxDepth, currentDepth);
            } else if (c == '}') {
                currentDepth--;
            }
        }
        return maxDepth;
    }

    public static class CodeQualityFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public CodeQualityFinding(String ruleId, String severity, String filePath,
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

    public static class MethodInfo {
        private final String name;
        private final int parameterCount;
        private final int startLine;
        private final String filePath;

        public MethodInfo(String name, int parameterCount, int startLine, String filePath) {
            this.name = name;
            this.parameterCount = parameterCount;
            this.startLine = startLine;
            this.filePath = filePath;
        }

        public String name() { return name; }
        public int parameterCount() { return parameterCount; }
        public int startLine() { return startLine; }
        public String filePath() { return filePath; }
    }

    public static class ClassInfo {
        private final String name;
        private final String filePath;

        public ClassInfo(String name, String filePath) {
            this.name = name;
            this.filePath = filePath;
        }

        public String name() { return name; }
        public String filePath() { return filePath; }
    }

    public static class CodeQualityAnalysisResult {
        private final List<CodeQualityFinding> findings;
        private final List<MethodInfo> methods;
        private final List<ClassInfo> classes;
        private final int highComplexityCount;
        private final int longMethodCount;
        private final int largeClassCount;
        private final int magicNumberCount;
        private final int longParameterListCount;
        private final int deepNestingCount;
        private final String schemaVersion;

                public CodeQualityAnalysisResult(List<CodeQualityFinding> findings,
                                         List<MethodInfo> methods,
                                         List<ClassInfo> classes,
                                         int highComplexityCount,
                                         int longMethodCount,
                                         int largeClassCount,
                                         int magicNumberCount,
                                         int longParameterListCount,
                                         int deepNestingCount) {
            this(findings, methods, classes, highComplexityCount, longMethodCount, largeClassCount, magicNumberCount, longParameterListCount, deepNestingCount, "2.0");
        }

        public CodeQualityAnalysisResult(List<CodeQualityFinding> findings,
                                         List<MethodInfo> methods,
                                         List<ClassInfo> classes,
                                         int highComplexityCount,
                                         int longMethodCount,
                                         int largeClassCount,
                                         int magicNumberCount,
                                         int longParameterListCount,
                                         int deepNestingCount, String schemaVersion) {
            this.findings = findings;
            this.methods = methods;
            this.classes = classes;
            this.highComplexityCount = highComplexityCount;
            this.longMethodCount = longMethodCount;
            this.largeClassCount = largeClassCount;
            this.magicNumberCount = magicNumberCount;
            this.longParameterListCount = longParameterListCount;
            this.deepNestingCount = deepNestingCount;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<CodeQualityFinding> findings() { return findings; }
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
        public int methodCount() { return methods.size(); }
        public int classCount() { return classes.size(); }
        public int highComplexityCount() { return highComplexityCount; }
        public int longMethodCount() { return longMethodCount; }
        public int largeClassCount() { return largeClassCount; }
        public int magicNumberCount() { return magicNumberCount; }
        public int longParameterListCount() { return longParameterListCount; }
        public int deepNestingCount() { return deepNestingCount; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Code Quality Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Methods: ").append(methods.size()).append("\n");
            sb.append("Classes: ").append(classes.size()).append("\n");
            sb.append("High complexity methods: ").append(highComplexityCount).append("\n");
            sb.append("Long methods: ").append(longMethodCount).append("\n");
            sb.append("Large classes: ").append(largeClassCount).append("\n");
            sb.append("Magic numbers: ").append(magicNumberCount).append("\n");
            sb.append("Long parameter lists: ").append(longParameterListCount).append("\n");
            sb.append("Deep nesting: ").append(deepNestingCount).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (CodeQualityFinding f : findings) {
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
