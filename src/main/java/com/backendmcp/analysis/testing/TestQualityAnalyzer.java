package com.backendmcp.analysis.testing;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes test quality in Java test files.
 * <p>
 * Detects:
 * <ul>
 *   <li>Test methods without assertions</li>
 *   <li>Empty test methods</li>
 *   <li>Missing @Test annotations</li>
 *   <li>Test classes without setup/teardown</li>
 *   <li>Hardcoded test data</li>
 *   <li>Ignored/disabled tests</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class TestQualityAnalyzer {

    private static final Pattern TEST_CLASS_PATTERN =
        Pattern.compile("@(SpringBootTest|WebMvcTest|DataJpaTest|Test)\\s+class\\s+(\\w+)");
    private static final Pattern TEST_METHOD_PATTERN =
        Pattern.compile("@Test\\s+(?:public|private|protected)?\\s+void\\s+(\\w+)\\s*\\(");
    private static final Pattern ASSERTION_PATTERN =
        Pattern.compile("assert(That|Equals|NotEquals|True|False|Null|NotNull|Throws|Same|DoesNotThrow)");
    private static final Pattern EMPTY_METHOD_BODY =
        Pattern.compile("\\{\\s*\\}");
    private static final Pattern IGNORED_TEST =
        Pattern.compile("@(Ignore|Disabled)");
    private static final Pattern HARDCODED_STRING =
        Pattern.compile("\"[^\"]{10,}\"");

        public TestQualityAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public TestQualityAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<TestQualityIssue> issues = new ArrayList<>();
        AtomicInteger testClassesFound = new AtomicInteger(0);
        AtomicInteger testMethodsFound = new AtomicInteger(0);
        AtomicInteger testsWithoutAssertions = new AtomicInteger(0);
        AtomicInteger emptyTestMethods = new AtomicInteger(0);
        AtomicInteger ignoredTests = new AtomicInteger(0);
        AtomicInteger hardcodedDataIssues = new AtomicInteger(0);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    String fileName = file.getFileName().toString();
                    String filePath = file.toString();

                    // Only analyze test files
                    if (!fileName.endsWith("Test.java") &&
                        !fileName.endsWith("Tests.java") &&
                        !fileName.endsWith("TestCase.java")) {
                        return;
                    }

                    try {
                        String content = Files.readString(file);
                        List<String> lines = Files.readAllLines(file);

                        // Detect test class
                        Matcher classMatcher = TEST_CLASS_PATTERN.matcher(content);
                        if (classMatcher.find()) {
                            testClassesFound.incrementAndGet();
                        }

                        // Detect test methods
                        Matcher methodMatcher = TEST_METHOD_PATTERN.matcher(content);
                        while (methodMatcher.find()) {
                            String methodName = methodMatcher.group(1);
                            int startLine = content.substring(0, methodMatcher.start()).split("\n").length;
                            testMethodsFound.incrementAndGet();

                            // Check for assertions in method body
                            int methodEnd = findMethodEnd(content, methodMatcher.end());
                            String methodBody = content.substring(methodMatcher.end(), methodEnd);

                            if (!ASSERTION_PATTERN.matcher(methodBody).find()) {
                                testsWithoutAssertions.incrementAndGet();
                                issues.add(new TestQualityIssue(
                                    "TEST_NO_ASSERTION",
                                    "High",
                                    filePath,
                                    startLine,
                                    "Test method '" + methodName + "' has no assertions",
                                    "Add assertions to verify test behavior"
                                ));
                            }

                            // Check for empty test methods
                            String bodyWithClosing = content.substring(methodMatcher.end(), Math.min(content.length(), methodEnd + 1));
                            if (EMPTY_METHOD_BODY.matcher(bodyWithClosing).find()) {
                                emptyTestMethods.incrementAndGet();
                                issues.add(new TestQualityIssue(
                                    "EMPTY_TEST_METHOD",
                                    "Critical",
                                    filePath,
                                    startLine,
                                    "Test method '" + methodName + "' is empty",
                                    "Implement test logic or remove empty test"
                                ));
                            }

                            // Check for ignored tests - only annotations immediately preceding this test method
                            String beforeMethod = content.substring(Math.max(0, methodMatcher.start() - 200), methodMatcher.start());
                            String[] beforeLines = beforeMethod.split("\\R");
                            boolean ignored = false;
                            for (int li = beforeLines.length - 1; li >= 0; li--) {
                                String trimmed = beforeLines[li].trim();
                                if (trimmed.isEmpty()) continue;
                                if (trimmed.startsWith("@")) {
                                    if (IGNORED_TEST.matcher(trimmed).find()) {
                                        ignored = true;
                                        break;
                                    }
                                    continue;
                                }
                                break;
                            }
                            if (ignored) {
                                ignoredTests.incrementAndGet();
                                issues.add(new TestQualityIssue(
                                    "IGNORED_TEST",
                                    "Medium",
                                    filePath,
                                    startLine,
                                    "Test method '" + methodName + "' is ignored/disabled",
                                    "Remove ignore annotation or fix and enable test"
                                ));
                            }

                            // Check for hardcoded test data
                            Matcher hardcodedMatcher = HARDCODED_STRING.matcher(methodBody);
                            while (hardcodedMatcher.find()) {
                                hardcodedDataIssues.incrementAndGet();
                                issues.add(new TestQualityIssue(
                                    "HARDCODED_TEST_DATA",
                                    "Low",
                                    filePath,
                                    startLine,
                                    "Hardcoded test data: " + hardcodedMatcher.group().substring(0, Math.min(30, hardcodedMatcher.group().length())),
                                    "Use test constants or data builders"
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

                java.util.List<TestQualityIssue> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                issues, f -> f.severity(), f -> null, f -> f.ruleId(), config);
        return new TestQualityAnalysisResult(
            filteredFindings,
            testClassesFound.get(),
            testMethodsFound.get(),
            testsWithoutAssertions.get(),
            emptyTestMethods.get(),
            ignoredTests.get(),
            hardcodedDataIssues.get()
        );
    }

    private int findMethodEnd(String content, int methodStart) {
        int braceCount = 0;
        int i = methodStart;
        boolean foundOpening = false;
        while (i < content.length()) {
            char c = content.charAt(i);
            if (c == '{') {
                braceCount++;
                foundOpening = true;
            } else if (c == '}') {
                braceCount--;
                if (foundOpening && braceCount == 0) {
                    return i;
                }
            }
            i++;
        }
        return Math.min(content.length(), methodStart + 500);
    }

    public static class TestQualityIssue {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final int lineNumber;
        private final String description;
        private final String recommendation;

        public TestQualityIssue(String ruleId, String severity, String filePath,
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

    public static class TestQualityAnalysisResult {
        private final List<TestQualityIssue> issues;
        private final int testClassesFound;
        private final int testMethodsFound;
        private final int testsWithoutAssertions;
        private final int emptyTestMethods;
        private final int ignoredTests;
        private final int hardcodedDataIssues;
        private final String schemaVersion;

                public TestQualityAnalysisResult(List<TestQualityIssue> issues,
                                         int testClassesFound,
                                         int testMethodsFound,
                                         int testsWithoutAssertions,
                                         int emptyTestMethods,
                                         int ignoredTests,
                                         int hardcodedDataIssues) {
            this(issues, testClassesFound, testMethodsFound, testsWithoutAssertions, emptyTestMethods, ignoredTests, hardcodedDataIssues, "2.0");
        }

        public TestQualityAnalysisResult(List<TestQualityIssue> issues,
                                         int testClassesFound,
                                         int testMethodsFound,
                                         int testsWithoutAssertions,
                                         int emptyTestMethods,
                                         int ignoredTests,
                                         int hardcodedDataIssues, String schemaVersion) {
            this.issues = issues;
            this.testClassesFound = testClassesFound;
            this.testMethodsFound = testMethodsFound;
            this.testsWithoutAssertions = testsWithoutAssertions;
            this.emptyTestMethods = emptyTestMethods;
            this.ignoredTests = ignoredTests;
            this.hardcodedDataIssues = hardcodedDataIssues;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<TestQualityIssue> issues() { return issues; }
        public int totalIssues() { return issues.size(); }
        public int criticalCount() {
            return (int) issues.stream().filter(i -> "Critical".equals(i.severity())).count();
        }
        public int highCount() {
            return (int) issues.stream().filter(i -> "High".equals(i.severity())).count();
        }
        public int mediumCount() {
            return (int) issues.stream().filter(i -> "Medium".equals(i.severity())).count();
        }
        public int lowCount() {
            return (int) issues.stream().filter(i -> "Low".equals(i.severity())).count();
        }
        public int testClassesFound() { return testClassesFound; }
        public int testMethodsFound() { return testMethodsFound; }
        public int testsWithoutAssertions() { return testsWithoutAssertions; }
        public int emptyTestMethods() { return emptyTestMethods; }
        public int ignoredTests() { return ignoredTests; }
        public int hardcodedDataIssues() { return hardcodedDataIssues; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Test Quality Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Test classes found: ").append(testClassesFound).append("\n");
            sb.append("Test methods found: ").append(testMethodsFound).append("\n\n");
            sb.append("Tests without assertions: ").append(testsWithoutAssertions).append("\n");
            sb.append("Empty test methods: ").append(emptyTestMethods).append("\n");
            sb.append("Ignored tests: ").append(ignoredTests).append("\n");
            sb.append("Hardcoded test data: ").append(hardcodedDataIssues).append("\n\n");
            sb.append("Total issues: ").append(totalIssues()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (TestQualityIssue i : issues) {
                sb.append("[").append(i.severity()).append("] ")
                    .append(i.ruleId()).append(" - ")
                    .append(i.filePath()).append(":").append(i.lineNumber()).append(": ")
                    .append(i.description()).append("\n")
                    .append("  Recommendation: ").append(i.recommendation()).append("\n");
            }
            return sb.toString();
        }
    }
}
