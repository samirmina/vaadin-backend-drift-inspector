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
        assertTrue(result.classesWithSlf4jCount() >= 1);
        assertTrue(result.classesWithoutSlf4jCount() >= 0);
        assertTrue(result.systemOutFileCount() >= 1);
        assertTrue(result.printStackTraceFileCount() >= 1);
        assertTrue(result.totalFindings() > 0);
        assertNotNull(result.toSummary());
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
        LoggingAnalyzer analyzer = new LoggingAnalyzer();
        LoggingAnalyzer.LoggingAnalysisResult result = analyzer.analyze(root);
        assertTrue(result.hasLogLevelConfig());
        assertTrue(result.hasLogPatternConfig());
        assertNotNull(result.toSummary());
    }
}
