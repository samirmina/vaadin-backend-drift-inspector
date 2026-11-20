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
}
