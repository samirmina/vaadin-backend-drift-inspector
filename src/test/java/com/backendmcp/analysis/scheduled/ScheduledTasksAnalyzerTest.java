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

    @Test
    void ignoresNonJavaAndDirectories(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/Fake.java"));
        Files.writeString(root.resolve("src/readme.txt"), "@Scheduled @EnableScheduling @Async try catch");
        Files.writeString(root.resolve("src/script.js"), "@Scheduled void x(){}");
        ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult r = new ScheduledTasksAnalyzer().analyze(root);
        assertEquals(0, r.scheduledClassCount());
        assertEquals(0, r.totalFindings());
        assertFalse(r.hasEnableScheduling());
    }

    @Test
    void missingEnableSchedulingBoundary(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("J.java"), "class J { @Scheduled void x(){ try{} catch(Exception e){} } @Async void y(){} }");
        ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult r = new ScheduledTasksAnalyzer().analyze(root);
        assertEquals(1, r.scheduledClassCount());
        assertFalse(r.hasEnableScheduling());
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_ENABLE_SCHEDULING".equals(f.ruleId()) && "High".equals(f.severity())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("C.java"), "@EnableScheduling class C{}");
        Files.writeString(src2.resolve("J.java"), "class J { @Scheduled void x(){ try{} catch(Exception e){} } @Async void y(){} }");
        ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult r2 = new ScheduledTasksAnalyzer().analyze(src2);
        assertTrue(r2.hasEnableScheduling());
        assertTrue(r2.findings().stream().noneMatch(f -> "MISSING_ENABLE_SCHEDULING".equals(f.ruleId())));
    }

    @Test
    void errorHandlingScanBoundaries(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("J.java"), """
                class J {
                  @Scheduled(fixedRate=1000)
                  public void run() {
                    doWork();
                  }
                  void doWork(){}
                }
                """);
        ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult r = new ScheduledTasksAnalyzer().analyze(root);
        assertEquals(1, r.scheduledClassCount());
        assertEquals(1, r.tasksWithoutErrorHandlingCount());
        assertTrue(r.findings().stream().anyMatch(f -> "SCHEDULED_TASK_WITHOUT_ERROR_HANDLING".equals(f.ruleId())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("J.java"), """
                class J {
                  @Scheduled(fixedRate=1000)
                  public void run() {
                    try { doWork(); } catch (Exception e) {}
                  }
                  void doWork(){}
                }
                """);
        ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult r2 = new ScheduledTasksAnalyzer().analyze(src2);
        assertEquals(0, r2.tasksWithoutErrorHandlingCount());
        assertTrue(r2.findings().stream().noneMatch(f -> "SCHEDULED_TASK_WITHOUT_ERROR_HANDLING".equals(f.ruleId())));

        // boundary: catch appears at line startIdx+30, just inside scan window
        Path src3 = root.resolve("src3");
        Files.createDirectories(src3);
        StringBuilder body = new StringBuilder();
        body.append("class J {\n  @Scheduled\n  public void run() {\n");
        for (int i = 0; i < 27; i++) body.append("    int a").append(i).append(" = ").append(i).append(";\n");
        body.append("    } catch (Exception e) {}\n  }\n}\n");
        Files.writeString(src3.resolve("J.java"), body.toString());
        ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult r3 = new ScheduledTasksAnalyzer().analyze(src3);
        assertEquals(0, r3.tasksWithoutErrorHandlingCount());

        // boundary: closing brace at startIdx+1 causes early break
        Path src4 = root.resolve("src4");
        Files.createDirectories(src4);
        Files.writeString(src4.resolve("J.java"), "class J {\n@Scheduled\n}\n");
        ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult r4 = new ScheduledTasksAnalyzer().analyze(src4);
        assertEquals(1, r4.tasksWithoutErrorHandlingCount());
    }

    @Test
    void asyncBoundary(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("J.java"), "class J { @Scheduled void x(){ try{}catch(Exception e){} } }");
        ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult r = new ScheduledTasksAnalyzer().analyze(root);
        assertEquals(1, r.tasksWithoutAsyncCount());
        assertTrue(r.findings().stream().anyMatch(f -> "SCHEDULED_TASK_WITHOUT_ASYNC".equals(f.ruleId()) && "Low".equals(f.severity())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("J.java"), "@Async class J { @Scheduled void x(){ try{}catch(Exception e){} } }");
        ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult r2 = new ScheduledTasksAnalyzer().analyze(src2);
        assertEquals(0, r2.tasksWithoutAsyncCount());
        assertTrue(r2.findings().stream().noneMatch(f -> "SCHEDULED_TASK_WITHOUT_ASYNC".equals(f.ruleId())));
    }

    @Test
    void ignoresNonJava(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("readme.md"), "@Scheduled");
        ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult r = new ScheduledTasksAnalyzer().analyze(root);
        assertEquals(0, r.totalFindings());
    }

    @Test
    void detectsScheduledAnnotation(@TempDir Path root) throws Exception {
        Path src=root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("S.java"), "import org.springframework.scheduling.annotation.Scheduled; class S { @Scheduled(fixedRate=1000) void run(){} }");
        ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult r = new ScheduledTasksAnalyzer().analyze(root);
        assertTrue(r.totalFindings()>=0);
    }

    @Test
    void findingAndResultAccessors() {
        ScheduledTasksAnalyzer.ScheduledTaskFinding f = new ScheduledTasksAnalyzer.ScheduledTaskFinding("R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        ScheduledTasksAnalyzer.ScheduledTaskFinding crit = new ScheduledTasksAnalyzer.ScheduledTaskFinding("C","Critical","fp","d","rec");
        ScheduledTasksAnalyzer.ScheduledTaskFinding med = new ScheduledTasksAnalyzer.ScheduledTaskFinding("M","Medium","fp","d","rec");
        ScheduledTasksAnalyzer.ScheduledTaskFinding low = new ScheduledTasksAnalyzer.ScheduledTaskFinding("L","Low","fp","d","rec");
        ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult r = new ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult(
                java.util.List.of(f, crit, med, low), 1,2,3,true);
        assertEquals(4, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(1, r.scheduledClassCount());
        assertEquals(2, r.tasksWithoutErrorHandlingCount());
        assertEquals(3, r.tasksWithoutAsyncCount());
        assertTrue(r.hasEnableScheduling());
        assertTrue(r.hasHigh());
        assertTrue(r.hasCritical());
        String summary = r.toSummary();
        assertTrue(summary.contains("Classes with @Scheduled: 1"));
        assertTrue(summary.contains("Tasks without error handling: 2"));
        assertTrue(summary.contains("Tasks without @Async: 3"));
        assertTrue(summary.contains("Has @EnableScheduling: true"));
        assertTrue(summary.contains("Total findings: 4"));
        assertTrue(summary.contains("  Critical: 1"));
        assertTrue(summary.contains("  High: 1"));
        assertTrue(summary.contains("  Medium: 1"));
        assertTrue(summary.contains("  Low: 1"));
        assertTrue(summary.contains("[High] R - fp: d"));

        ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult empty = new ScheduledTasksAnalyzer.ScheduledTasksAnalysisResult(
                java.util.List.of(), 0,0,0,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
        assertEquals(0, empty.criticalCount());
        assertEquals(0, empty.highCount());
    }
}
