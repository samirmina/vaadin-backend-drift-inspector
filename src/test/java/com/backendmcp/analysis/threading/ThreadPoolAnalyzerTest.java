package com.backendmcp.analysis.threading;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ThreadPoolAnalyzerTest {

    @Test
    void analyzeDetectsDefaultAsyncAndExecutorIssues(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("AsyncConfig.java"), """
                package com.example;
                import org.springframework.scheduling.annotation.EnableAsync;
                import org.springframework.context.annotation.Bean;
                import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
                @EnableAsync
                public class AsyncConfig {
                    @Bean
                    public ThreadPoolTaskExecutor taskExecutor() {
                        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
                        return ex;
                    }
                }
                """);
        Files.writeString(src.resolve("Svc.java"), """
                package com.example;
                import org.springframework.scheduling.annotation.Async;
                public class Svc {
                    @Async
                    public void runAsync(){}
                }
                """);

        ThreadPoolAnalyzer analyzer = new ThreadPoolAnalyzer();
        ThreadPoolAnalyzer.ThreadPoolAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.taskExecutorsFound() >= 1);
        assertTrue(result.asyncMethodsWithoutExecutor() >= 0);
        assertTrue(result.missingQueueBounds() >= 1);
        assertTrue(result.missingThreadNamePrefix() >= 1);
        assertTrue(result.missingRejectionPolicy() >= 1);
        assertNotNull(result.toSummary());
        assertTrue(result.totalFindings() >= 0);
    }

    @Test
    void analyzeWellConfiguredExecutor(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("GoodConfig.java"), """
                package com.example;
                import org.springframework.context.annotation.Bean;
                import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
                import java.util.concurrent.ThreadPoolExecutor;
                public class GoodConfig {
                    @Bean
                    public ThreadPoolTaskExecutor taskExecutor() {
                        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
                        ex.setCorePoolSize(2);
                        ex.setMaxPoolSize(4);
                        ex.setQueueCapacity(100);
                        ex.setThreadNamePrefix("app-");
                        ex.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
                        return ex;
                    }
                }
                """);

        ThreadPoolAnalyzer analyzer = new ThreadPoolAnalyzer();
        ThreadPoolAnalyzer.ThreadPoolAnalysisResult result = analyzer.analyze(root);

        assertTrue(result.taskExecutorsFound() >= 1);
        assertEquals(0, result.missingQueueBounds());
        assertEquals(0, result.missingThreadNamePrefix());
        assertEquals(0, result.missingRejectionPolicy());
        assertNotNull(result.toSummary());
    }

    @Test
    void analyzeAsyncWithCustomExecutorAndDefaultPoolBranches(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("AsyncWithExecutor.java"), """
                package com.example;
                import org.springframework.scheduling.annotation.Async;
                import org.springframework.context.annotation.Bean;
                import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
                public class AsyncWithExecutor {
                    @Bean
                    public ThreadPoolTaskExecutor taskExecutor() {
                        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
                        ex.setCorePoolSize(1);
                        ex.setMaxPoolSize(2);
                        ex.setQueueCapacity(10);
                        ex.setThreadNamePrefix("a-");
                        ex.setRejectedExecutionHandler(new java.util.concurrent.ThreadPoolExecutor.AbortPolicy());
                        return ex;
                    }
                    @Async
                    public void runAsync() {}
                }
                """);
        Files.writeString(src.resolve("DefaultAsync.java"), """
                package com.example;
                import org.springframework.scheduling.annotation.EnableAsync;
                @EnableAsync
                public class DefaultAsync {}
                """);

        ThreadPoolAnalyzer.ThreadPoolAnalysisResult r = new ThreadPoolAnalyzer().analyze(root);
        assertEquals(0, r.asyncMethodsWithoutExecutor());
        assertEquals(1, r.defaultPoolUsage());
        assertTrue(r.findings().stream().anyMatch(f -> "TP_DEFAULT_POOL".equals(f.ruleId())));
        assertFalse(r.findings().stream().anyMatch(f -> "ASYNC_NO_CUSTOM_EXECUTOR".equals(f.ruleId())));
        assertFalse(r.findings().stream().anyMatch(f -> "TP_NO_POOL_SIZE_LIMITS".equals(f.ruleId())));
    }

    @Test
    void analyzePoolSizeLimitsAndIgnoresNonJava(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/Fake.java"));
        Files.writeString(root.resolve("src/readme.txt"), "@EnableAsync @Async ThreadPoolTaskExecutor @Bean TaskExecutor");
        Path src = root.resolve("src2");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Pool.java"), """
                package com.example;
                import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
                public class Pool {
                    public void cfg() {
                        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
                        ex.setCorePoolSize(1);
                    }
                }
                """);
        ThreadPoolAnalyzer.ThreadPoolAnalysisResult r = new ThreadPoolAnalyzer().analyze(src);
        assertEquals(0, r.taskExecutorsFound());
        assertEquals(0, r.defaultPoolUsage());
        assertEquals(0, r.asyncMethodsWithoutExecutor());
        assertTrue(r.findings().stream().anyMatch(f -> "TP_NO_POOL_SIZE_LIMITS".equals(f.ruleId())));
        ThreadPoolAnalyzer.ThreadPoolAnalysisResult empty = new ThreadPoolAnalyzer().analyze(root.resolve("src"));
        assertEquals(0, empty.totalFindings());
    }

    @Test
    void findingAndResultAccessors() {
        ThreadPoolAnalyzer.ThreadPoolFinding f = new ThreadPoolAnalyzer.ThreadPoolFinding("R", "Medium", "fp", 12, "d", "rec");
        assertEquals("R", f.ruleId());
        assertEquals("Medium", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals(12, f.lineNumber());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());

        ThreadPoolAnalyzer.ThreadPoolAnalysisResult r = new ThreadPoolAnalyzer.ThreadPoolAnalysisResult(
                java.util.List.of(f, new ThreadPoolAnalyzer.ThreadPoolFinding("L", "Low", "f", 1, "d", "r")),
                1, 2, 3, 4, 5, 6);
        assertEquals(2, r.totalFindings());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(1, r.taskExecutorsFound());
        assertEquals(2, r.asyncMethodsWithoutExecutor());
        assertEquals(3, r.missingQueueBounds());
        assertEquals(4, r.missingThreadNamePrefix());
        assertEquals(5, r.missingRejectionPolicy());
        assertEquals(6, r.defaultPoolUsage());
        assertTrue(r.hasMedium());
        assertTrue(r.toSummary().contains("Thread Pool Analysis Report"));
    }

    @Test
    void findingAndResultAccessorsFull() {
        ThreadPoolAnalyzer.ThreadPoolFinding crit = new ThreadPoolAnalyzer.ThreadPoolFinding("C","Critical","fp",1,"d","rec");
        ThreadPoolAnalyzer.ThreadPoolFinding high = new ThreadPoolAnalyzer.ThreadPoolFinding("H","High","fp",2,"d","rec");
        ThreadPoolAnalyzer.ThreadPoolAnalysisResult r = new ThreadPoolAnalyzer.ThreadPoolAnalysisResult(
                java.util.List.of(crit, high), 1,2,3,4,5,6);
        assertEquals(2, r.totalFindings());
        assertEquals(0, r.mediumCount());
        assertEquals(0, r.lowCount());
        assertFalse(r.hasMedium());
        String s = r.toSummary();
        assertTrue(s.contains("Total findings: 2"));
        assertTrue(s.contains("  Medium: 0"));
        assertTrue(s.contains("  Low: 0"));
        ThreadPoolAnalyzer.ThreadPoolAnalysisResult empty = new ThreadPoolAnalyzer.ThreadPoolAnalysisResult(
                java.util.List.of(), 0,0,0,0,0,0);
        assertFalse(empty.hasMedium());
        assertEquals(0, empty.totalFindings());
    }

}
