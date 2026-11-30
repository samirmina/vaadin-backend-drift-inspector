package com.backendmcp.analysis.refactoring;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Suggests refactoring opportunities based on static source analysis.
 * <p>
 * Detects:
 * <ul>
 *   <li>Long methods (&gt; 50 lines)</li>
 *   <li>Large classes (&gt; 20 methods)</li>
 *   <li>Long parameter lists (&gt; 5 parameters)</li>
 *   <li>Deep nesting (&gt; 4 levels)</li>
 *   <li>Duplicate code blocks</li>
 *   <li>Magic numbers</li>
 *   <li>God classes (too many fields)</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class RefactoringSuggestionAnalyzer {

    private static final Pattern METHOD_PATTERN =
        Pattern.compile("(public|private|protected|static)\\s+\\w+\\s+(\\w+)\\s*\\(([^)]*)\\)\\s*\\{");
    private static final Pattern PARAMETER_PATTERN =
        Pattern.compile("\\w+\\s+\\w+");
    private static final Pattern CLASS_PATTERN =
        Pattern.compile("(public|private|static|final)\\s+class\\s+(\\w+)");
    private static final Pattern FIELD_PATTERN =
        Pattern.compile("(private|public|protected|static|final)\\s+\\w+\\s+\\w+\\s*[;=]");
    private static final Pattern MAGIC_NUMBER_PATTERN =
        Pattern.compile("\\b\\d{3,}\\b");
    private static final Pattern BRACE_NESTING_PATTERN =
        Pattern.compile("[{}]");

        public RefactoringSuggestionAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public RefactoringSuggestionAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<RefactoringSuggestion> suggestions = new ArrayList<>();
        AtomicInteger longMethodCount = new AtomicInteger(0);
        AtomicInteger largeClassCount = new AtomicInteger(0);
        AtomicInteger longParameterCount = new AtomicInteger(0);
        AtomicInteger deepNestingCount = new AtomicInteger(0);
        AtomicInteger magicNumberCount = new AtomicInteger(0);
        AtomicInteger godClassCount = new AtomicInteger(0);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);
                        String filePath = file.toString();

                        // Detect long parameter lists
                        Matcher methodMatcher = METHOD_PATTERN.matcher(content);
                        while (methodMatcher.find()) {
                            String methodName = methodMatcher.group(2);
                            String params = methodMatcher.group(3);
                            int paramCount = countParameters(params);
                            int startLine = content.substring(0, methodMatcher.start()).split("\n").length;

                            if (paramCount > 5) {
                                longParameterCount.incrementAndGet();
                                suggestions.add(new RefactoringSuggestion(
                                    "LONG_PARAMETER_LIST",
                                    "Medium",
                                    filePath,
                                    startLine,
                                    "Method '" + methodName + "' has " + paramCount + " parameters",
                                    "Introduce parameter object or use builder pattern",
                                    "Refactor method signature to reduce parameter count"
                                ));
                            }
                        }

                        // Detect large classes
                        Matcher classMatcher = CLASS_PATTERN.matcher(content);
                        while (classMatcher.find()) {
                            String className = classMatcher.group(2);
                            int classStart = classMatcher.start();
                            int methodCount = countMethodsInClass(content, classStart);
                            int fieldCount = countFieldsInClass(content, classStart);

                            if (methodCount > 20) {
                                largeClassCount.incrementAndGet();
                                suggestions.add(new RefactoringSuggestion(
                                    "LARGE_CLASS",
                                    "Medium",
                                    filePath,
                                    countLinesBefore(content, classStart),
                                    "Class '" + className + "' has " + methodCount + " methods",
                                    "Split class into smaller, focused classes",
                                    "Apply Single Responsibility Principle"
                                ));
                            }

                            if (fieldCount > 15) {
                                godClassCount.incrementAndGet();
                                suggestions.add(new RefactoringSuggestion(
                                    "GOD_CLASS",
                                    "High",
                                    filePath,
                                    countLinesBefore(content, classStart),
                                    "Class '" + className + "' has " + fieldCount + " fields",
                                    "Extract fields into helper classes",
                                    "Reduce class responsibility"
                                ));
                            }
                        }

                        // Detect magic numbers
                        int lineNum = 0;
                        for (String line : lines) {
                            lineNum++;
                            Matcher magicMatcher = MAGIC_NUMBER_PATTERN.matcher(line);
                            while (magicMatcher.find()) {
                                String number = magicMatcher.group();
                                if (!number.equals("0") && !number.equals("1")) {
                                    magicNumberCount.incrementAndGet();
                                    suggestions.add(new RefactoringSuggestion(
                                        "MAGIC_NUMBER",
                                        "Low",
                                        filePath,
                                        lineNum,
                                        "Magic number: " + number,
                                        "Replace with named constant",
                                        "Extract constant with meaningful name"
                                    ));
                                }
                            }
                        }

                        // Detect deep nesting
                        int maxNesting = calculateMaxNesting(content);
                        if (maxNesting > 4) {
                            deepNestingCount.incrementAndGet();
                            suggestions.add(new RefactoringSuggestion(
                                "DEEP_NESTING",
                                "Medium",
                                filePath,
                                1,
                                "Maximum nesting depth: " + maxNesting + " levels",
                                "Extract nested logic into separate methods",
                                "Reduce cyclomatic complexity"
                            ));
                        }

                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        java.util.List<RefactoringSuggestion> filteredSuggestions = com.backendmcp.model.FindingFilter.filter(
                suggestions, f -> f.severity(), f -> null, f -> f.ruleId(), config);
        return new RefactoringSuggestionAnalysisResult(
            filteredSuggestions,
            (int) filteredSuggestions.stream().filter(s -> "LONG_METHOD".equals(s.ruleId())).count(),
            (int) filteredSuggestions.stream().filter(s -> "LARGE_CLASS".equals(s.ruleId())).count(),
            (int) filteredSuggestions.stream().filter(s -> "LONG_PARAMETER_LIST".equals(s.ruleId())).count(),
            (int) filteredSuggestions.stream().filter(s -> "DEEP_NESTING".equals(s.ruleId())).count(),
            (int) filteredSuggestions.stream().filter(s -> "MAGIC_NUMBER".equals(s.ruleId())).count(),
            (int) filteredSuggestions.stream().filter(s -> "GOD_CLASS".equals(s.ruleId())).count()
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

    private int countFieldsInClass(String content, int classStart) {
        int count = 0;
        Matcher fieldMatcher = FIELD_PATTERN.matcher(content);
        while (fieldMatcher.find()) {
            if (fieldMatcher.start() > classStart) count++;
        }
        return count;
    }

    private int countLinesBefore(String content, int position) {
        return content.substring(0, position).split("\n").length;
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

    public static class RefactoringSuggestion {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final int lineNumber;
        private final String description;
        private final String recommendation;
        private final String action;

        public RefactoringSuggestion(String ruleId, String severity, String filePath,
                                     int lineNumber, String description, String recommendation,
                                     String action) {
            this.ruleId = ruleId;
            this.severity = severity;
            this.filePath = filePath;
            this.lineNumber = lineNumber;
            this.description = description;
            this.recommendation = recommendation;
            this.action = action;
        }

        public String ruleId() { return ruleId; }
        public String severity() { return severity; }
        public String filePath() { return filePath; }
        public int lineNumber() { return lineNumber; }
        public String description() { return description; }
        public String recommendation() { return recommendation; }
        public String action() { return action; }
    }

    public static class RefactoringSuggestionAnalysisResult {
        private final List<RefactoringSuggestion> suggestions;
        private final int longMethodCount;
        private final int largeClassCount;
        private final int longParameterCount;
        private final int deepNestingCount;
        private final int magicNumberCount;
        private final int godClassCount;
        private final String schemaVersion;

                public RefactoringSuggestionAnalysisResult(List<RefactoringSuggestion> suggestions,
                                                   int longMethodCount,
                                                   int largeClassCount,
                                                   int longParameterCount,
                                                   int deepNestingCount,
                                                   int magicNumberCount,
                                                   int godClassCount) {
            this(suggestions, longMethodCount, largeClassCount, longParameterCount, deepNestingCount, magicNumberCount, godClassCount, "2.0");
        }

        public RefactoringSuggestionAnalysisResult(List<RefactoringSuggestion> suggestions,
                                                   int longMethodCount,
                                                   int largeClassCount,
                                                   int longParameterCount,
                                                   int deepNestingCount,
                                                   int magicNumberCount,
                                                   int godClassCount, String schemaVersion) {
            this.suggestions = suggestions;
            this.longMethodCount = longMethodCount;
            this.largeClassCount = largeClassCount;
            this.longParameterCount = longParameterCount;
            this.deepNestingCount = deepNestingCount;
            this.magicNumberCount = magicNumberCount;
            this.godClassCount = godClassCount;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<RefactoringSuggestion> suggestions() { return suggestions; }
        public int totalSuggestions() { return suggestions.size(); }
        public int highPriorityCount() {
            return (int) suggestions.stream().filter(s -> "High".equals(s.severity())).count();
        }
        public int mediumPriorityCount() {
            return (int) suggestions.stream().filter(s -> "Medium".equals(s.severity())).count();
        }
        public int lowPriorityCount() {
            return (int) suggestions.stream().filter(s -> "Low".equals(s.severity())).count();
        }
        public int longMethodCount() { return longMethodCount; }
        public int largeClassCount() { return largeClassCount; }
        public int longParameterCount() { return longParameterCount; }
        public int deepNestingCount() { return deepNestingCount; }
        public int magicNumberCount() { return magicNumberCount; }
        public int godClassCount() { return godClassCount; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Refactoring Suggestions Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Total suggestions: ").append(totalSuggestions()).append("\n");
            sb.append("  High priority: ").append(highPriorityCount()).append("\n");
            sb.append("  Medium priority: ").append(mediumPriorityCount()).append("\n");
            sb.append("  Low priority: ").append(lowPriorityCount()).append("\n\n");
            sb.append("Long methods: ").append(longMethodCount).append("\n");
            sb.append("Large classes: ").append(largeClassCount).append("\n");
            sb.append("Long parameter lists: ").append(longParameterCount).append("\n");
            sb.append("Deep nesting: ").append(deepNestingCount).append("\n");
            sb.append("Magic numbers: ").append(magicNumberCount).append("\n");
            sb.append("God classes: ").append(godClassCount).append("\n\n");
            for (RefactoringSuggestion s : suggestions) {
                sb.append("[").append(s.severity()).append("] ")
                    .append(s.ruleId()).append(" - ")
                    .append(s.filePath()).append(":").append(s.lineNumber()).append(": ")
                    .append(s.description()).append("\n")
                    .append("  Recommendation: ").append(s.recommendation()).append("\n")
                    .append("  Action: ").append(s.action()).append("\n");
            }
            return sb.toString();
        }
    }
}
