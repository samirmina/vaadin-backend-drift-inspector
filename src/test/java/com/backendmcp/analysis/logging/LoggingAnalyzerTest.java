package com.backendmcp.analysis.logging;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LoggingAnalyzerTest {

    @Test
    void analyzeDetectsLoggingIssues(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("UserService.java"), """
                package com.example;
                import org.springframework.stereotype.Service;
                @Service
                public class UserService {
                    public void bad(String password){
                        System.out.println(password);
                        try { x(); } catch(Exception e){ e.printStackTrace(); }
                        logger.info("token=" + password);
                    }
                    void x() throws Exception { throw new Exception(); }
                }
                """);
        Files.writeString(src.resolve("HasLogger.java"), """
                package com.example;
                import org.slf4j.*;
                import org.springframework.stereotype.Component;
                @Component
                public class HasLogger {
                    private static final Logger logger = LoggerFactory.getLogger(HasLogger.class);
                    public void ok(){ logger.info("hi"); }
                }
                """);

        LoggingAnalyzer analyzer = new LoggingAnalyzer();
        LoggingAnalyzer.LoggingAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertEquals(1, result.classesWithSlf4jCount());
        assertEquals(1, result.classesWithoutSlf4jCount());
        assertEquals(1, result.systemOutFileCount());
        assertEquals(1, result.printStackTraceFileCount());
        assertEquals(1, result.sensitiveLogFileCount());
        assertFalse(result.hasLogLevelConfig());
        assertFalse(result.hasLogPatternConfig());
        assertTrue(result.hasHigh());
        assertFalse(result.hasCritical());
        assertTrue(result.highCount() >= 1);
        assertTrue(result.mediumCount() >= 2);
        assertTrue(result.lowCount() >= 2);
        assertTrue(result.findings().stream().anyMatch(f -> "SYSTEM_OUT_USAGE".equals(f.ruleId()) && "Medium".equals(f.severity())));
        assertTrue(result.findings().stream().anyMatch(f -> "PRINT_STACK_TRACE_USAGE".equals(f.ruleId()) && "Medium".equals(f.severity())));
        assertTrue(result.findings().stream().anyMatch(f -> "SENSITIVE_DATA_IN_LOGS".equals(f.ruleId()) && "High".equals(f.severity())));
        assertTrue(result.findings().stream().anyMatch(f -> "CLASS_WITHOUT_LOGGER".equals(f.ruleId()) && "Low".equals(f.severity())));
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_LOG_LEVEL_CONFIG".equals(f.ruleId())));
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_LOG_PATTERN_CONFIG".equals(f.ruleId())));
        String summary = result.toSummary();
        assertTrue(summary.contains("=== Logging Analysis Report ==="));
        assertTrue(summary.contains("Classes with SLF4J Logger: 1"));
        assertTrue(summary.contains("Files with sensitive data in logs: 1"));
        assertTrue(summary.contains("Recommendation:"));
    }

    @Test
    void analyzeWithConfigReducesMissingConfigFindings(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("application.properties"), """
                logging.level.root=INFO
                logging.pattern.console=%d{HH:mm:ss} %msg%n
                """);
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Repo.java"), """
                package com.example;
                import org.slf4j.*;
                import org.springframework.stereotype.Repository;
                @Repository
                public class Repo {
                    private static final Logger logger = LoggerFactory.getLogger(Repo.class);
                }
                """);
        Files.writeString(src.resolve("Ctrl.java"), """
                package com.example;
                import org.springframework.stereotype.Controller;
                @Controller
                public class Ctrl {}
                """);
        LoggingAnalyzer analyzer = new LoggingAnalyzer();
        LoggingAnalyzer.LoggingAnalysisResult result = analyzer.analyze(root);
        assertTrue(result.hasLogLevelConfig());
        assertTrue(result.hasLogPatternConfig());
        assertEquals(1, result.classesWithSlf4jCount(), "findings=" + result.findings() + " with=" + result.classesWithSlf4jCount());
        assertEquals(1, result.classesWithoutSlf4jCount());
        assertEquals(0, result.systemOutFileCount());
        assertEquals(0, result.printStackTraceFileCount());
        assertEquals(0, result.sensitiveLogFileCount());
        assertFalse(result.hasHigh());
        assertFalse(result.hasCritical());
        assertTrue(result.findings().stream().anyMatch(f -> "CLASS_WITHOUT_LOGGER".equals(f.ruleId())));
        assertFalse(result.findings().stream().anyMatch(f -> "MISSING_LOG_LEVEL_CONFIG".equals(f.ruleId())));
        assertFalse(result.findings().stream().anyMatch(f -> "MISSING_LOG_PATTERN_CONFIG".equals(f.ruleId())));
        assertTrue(result.toSummary().contains("Has log level config: true"));
    }

    @Test
    void propertiesConfigAndNoSensitiveLogWithoutLogger(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("application.properties"), "logging.level.root=INFO\nlogging.pattern.console=%d\n");
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Plain.java"), "public class Plain { void x(String password){ String s = \"secret\"; } }");
        LoggingAnalyzer.LoggingAnalysisResult result = new LoggingAnalyzer().analyze(root);
        assertTrue(result.hasLogLevelConfig());
        assertTrue(result.hasLogPatternConfig());
        assertEquals(0, result.sensitiveLogFileCount());
        assertEquals(0, result.systemOutFileCount());
    }

    @Test
    void propertiesWithoutLogConfigNotFlaggedAsHas(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("application.properties"), "server.port=8080\n");
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("A.java"), "public class A {}");
        LoggingAnalyzer.LoggingAnalysisResult r = new LoggingAnalyzer().analyze(root);
        assertFalse(r.hasLogLevelConfig());
        assertFalse(r.hasLogPatternConfig());
    }

    @Test
    void yamlLogConfigDetected(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("application.yml"), "logging.level.root: INFO\nlogging.pattern.console: x\n");
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("A.java"), "public class A {}");
        LoggingAnalyzer.LoggingAnalysisResult r = new LoggingAnalyzer().analyze(root);
        assertTrue(r.hasLogLevelConfig());
        assertTrue(r.hasLogPatternConfig());
    }

    @Test
    void componentWithLoggerDeclarationNotFlagged(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Svc.java"),
            "import org.slf4j.Logger; import org.slf4j.LoggerFactory;\n" +
            "@Service public class Svc { private static final Logger logger = LoggerFactory.getLogger(Svc.class); }\n");
        LoggingAnalyzer.LoggingAnalysisResult r = new LoggingAnalyzer().analyze(root);
        assertFalse(r.findings().stream().anyMatch(f -> "CLASS_WITHOUT_LOGGER".equals(f.ruleId())));
    }

    @Test
    void sensitiveLineWithoutLoggerCallIgnored(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("P.java"), "public class P { void x(){ String password = \"x\"; } }\n");
        LoggingAnalyzer.LoggingAnalysisResult r = new LoggingAnalyzer().analyze(root);
        assertEquals(0, r.sensitiveLogFileCount());
        assertFalse(r.findings().stream().anyMatch(f -> "SENSITIVE_DATA_IN_LOGS".equals(f.ruleId())));
    }

    @Test
    void onlyPropertiesFilesNoJavaNoConfigFindings(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("application.properties"), "server.port=1\n");
        LoggingAnalyzer.LoggingAnalysisResult r = new LoggingAnalyzer().analyze(root);
        assertFalse(r.hasLogLevelConfig());
        assertFalse(r.hasLogPatternConfig());
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_LOG_LEVEL_CONFIG".equals(f.ruleId())));
    }

    @Test
    void loggerDeclarationPresentButNoSlf4jImportStillCounts(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Svc.java"),
            "@Service public class Svc { private static final Logger logger = LoggerFactory.getLogger(Svc.class); }\n");
        LoggingAnalyzer.LoggingAnalysisResult r = new LoggingAnalyzer().analyze(root);
        assertEquals(1, r.classesWithSlf4jCount());
        assertEquals(0, r.classesWithoutSlf4jCount());
    }

    @Test
    void nonComponentWithoutLoggerNotFlagged(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Plain.java"), "public class Plain { void x(){} }\n");
        LoggingAnalyzer.LoggingAnalysisResult r = new LoggingAnalyzer().analyze(root);
        assertEquals(0, r.classesWithoutSlf4jCount());
    }

    @Test
    void configFileIoExceptionPathIsTolerated(@TempDir Path root) throws Exception {
        Path dir = root.resolve("application.properties");
        Files.createDirectories(dir); // unreadable as file
        LoggingAnalyzer.LoggingAnalysisResult r = new LoggingAnalyzer().analyze(root);
        assertNotNull(r);
    }

    @Test
    void findingAndResultAccessors() {
        LoggingAnalyzer.LoggingFinding f = new LoggingAnalyzer.LoggingFinding("R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        LoggingAnalyzer.LoggingFinding crit = new LoggingAnalyzer.LoggingFinding("C","Critical","fp","d","rec");
        LoggingAnalyzer.LoggingFinding med = new LoggingAnalyzer.LoggingFinding("M","Medium","fp","d","rec");
        LoggingAnalyzer.LoggingFinding low = new LoggingAnalyzer.LoggingFinding("L","Low","fp","d","rec");
        LoggingAnalyzer.LoggingAnalysisResult r = new LoggingAnalyzer.LoggingAnalysisResult(
                java.util.List.of(f,crit,med,low),1,2,3,4,5,true,true);
        assertEquals(4, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(2, r.classesWithoutSlf4jCount());
        assertEquals(3, r.systemOutFileCount());
        assertEquals(4, r.printStackTraceFileCount());
        assertEquals(5, r.sensitiveLogFileCount());
        assertTrue(r.hasLogLevelConfig());
        assertTrue(r.hasLogPatternConfig());
        assertTrue(r.hasCritical());
        assertTrue(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  Critical: 1"));
        assertTrue(s.contains("  High: 1"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Low: 1"));
        LoggingAnalyzer.LoggingAnalysisResult empty = new LoggingAnalyzer.LoggingAnalysisResult(
                java.util.List.of(),0,0,0,0,0,false,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
    }

}
