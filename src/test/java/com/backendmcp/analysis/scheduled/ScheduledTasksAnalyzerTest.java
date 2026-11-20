package com.backendmcp.analysis.scheduled;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ScheduledTasksAnalyzerTest {

    @Test
    void analyzeScheduledTasksWithoutEnableAndSafety(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Jobs.java"), """
                package com.example;
                import org.springframework.scheduling.annotation.Scheduled;
                public class Jobs {
                    @Scheduled(fixedRate = 1000)
                    public void run() {
                        doWork();
                    }
                    void doWork() {}
                }
                """);

        ScheduledTasksAnalyzer analyzer = new ScheduledTasksAnalyzer();
        ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.scheduledClassCount() >= 1);
        assertFalse(result.hasEnableScheduling());
        assertTrue(result.tasksWithoutErrorHandlingCount() >= 1);
        assertTrue(result.tasksWithoutAsyncCount() >= 1);
        assertNotNull(result.toSummary());
        assertTrue(result.totalFindings() >= 0);
    }

    @Test
    void analyzeWithEnableSchedulingAsyncAndErrorHandling(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Config.java"), """
                package com.example;
                import org.springframework.scheduling.annotation.EnableScheduling;
                @EnableScheduling
                public class Config {}
                """);
        Files.writeString(src.resolve("SafeJobs.java"), """
                package com.example;
                import org.springframework.scheduling.annotation.Scheduled;
                import org.springframework.scheduling.annotation.Async;
                public class SafeJobs {
                    @Scheduled(cron = "0 0 * * * *")
                    @Async
                    public void run() {
                        try { work(); } catch (Exception e) { }
                    }
                    void work(){}
                }
                """);

        ScheduledTasksAnalyzer analyzer = new ScheduledTasksAnalyzer();
        ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult result = analyzer.analyze(root);

        assertTrue(result.hasEnableScheduling());
        assertTrue(result.scheduledClassCount() >= 1);
        assertNotNull(result.toSummary());
    }
}
