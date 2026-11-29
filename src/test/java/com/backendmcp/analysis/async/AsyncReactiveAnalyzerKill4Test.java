package com.backendmcp.analysis.async;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AsyncReactiveAnalyzerKill4Test {

    @Test
    void blockingCallImmediatelyAfterAsyncIsDetected(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"), "import org.springframework.scheduling.annotation.EnableAsync; @EnableAsync class Cfg{}");
        Files.writeString(src.resolve("Svc.java"), """
                import org.springframework.scheduling.annotation.Async;
                class Svc {
                  @Async
                  public void run() { Thread.sleep(1); }
                }
                """);
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer().analyze(root);
        assertEquals(1, r.blockingInAsyncCount());
        assertTrue(r.findings().stream().anyMatch(f -> "BLOCKING_CALL_IN_ASYNC".equals(f.ruleId())));
    }

    @Test
    void directoryNamedJavaIsNotReadAsFile(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src.resolve("Fake.java"));
        Files.writeString(src.resolve("Real.java"), """
                import org.springframework.scheduling.annotation.Async;
                import org.springframework.scheduling.annotation.EnableAsync;
                @EnableAsync
                class Real { @Async public void run(){} }
                """);
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer().analyze(root);
        assertEquals(1, r.asyncMethodCount());
        assertTrue(r.hasEnableAsync());
        assertEquals(0, r.totalFindings());
    }

    @Test
    void blockingPatternOnAsyncAnnotationLineIsNotCountedAsMethodBody(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"), "import org.springframework.scheduling.annotation.EnableAsync; @EnableAsync class Cfg{}");
        Files.writeString(src.resolve("Svc.java"), """
                import org.springframework.scheduling.annotation.Async;
                class Svc {
                  @Async // Thread.sleep(1) mention in comment
                  public void run() {
                    System.out.println("ok");
                  }
                }
                """);
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer().analyze(root);
        assertEquals(1, r.asyncMethodCount());
        assertEquals(0, r.blockingInAsyncCount());
        assertTrue(r.findings().stream().noneMatch(f -> "BLOCKING_CALL_IN_ASYNC".equals(f.ruleId())));
    }
}
