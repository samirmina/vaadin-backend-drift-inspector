package com.backendmcp.analysis.async;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AsyncReactiveAnalyzerKill1Test {

    @Test
    void blockingInAsyncDetectedAtScanBoundary(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"), "import org.springframework.scheduling.annotation.EnableAsync; @EnableAsync class Cfg{}");
        StringBuilder body = new StringBuilder();
        body.append("import org.springframework.scheduling.annotation.Async;\n");
        body.append("class Svc {\n");
        body.append("  @Async\n");
        body.append("  public void run() {\n");
        for (int i = 0; i < 47; i++) body.append("    System.out.println(\"x\");\n");
        body.append("    Thread.sleep(1);\n");
        body.append("  }\n");
        body.append("}\n");
        Files.writeString(src.resolve("Svc.java"), body.toString());
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer().analyze(root);
        assertEquals(1, r.blockingInAsyncCount());
        assertTrue(r.findings().stream().anyMatch(f -> "BLOCKING_CALL_IN_ASYNC".equals(f.ruleId())));
    }

    @Test
    void blockingInReactiveWithMonoOrFluxOnLine(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("R.java"), """
                import reactor.core.publisher.Mono;
                class R {
                  public Mono<String> m() {
                    Mono<String> x = Mono.just("a");
                    x.block(); // Mono on same line
                    return x.onErrorReturn("e");
                  }
                }
                """);
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer().analyze(root);
        assertTrue(r.reactiveMethodCount() >= 1);
        assertTrue(r.blockingInReactiveCount() >= 1);
        assertTrue(r.findings().stream().anyMatch(f -> "BLOCKING_CALL_IN_REACTIVE".equals(f.ruleId())));
    }

    @Test
    void reactiveWithoutErrorHandlerIsFlagged(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("R.java"), """
                import reactor.core.publisher.Mono;
                class R {
                  public Mono<String> m() { return Mono.just("a"); }
                }
                """);
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer().analyze(root);
        assertTrue(r.findings().stream().anyMatch(f -> "REACTIVE_WITHOUT_ERROR_HANDLER".equals(f.ruleId())));
    }

    @Test
    void completableFutureGetFlaggedOnlyWithCfOnLine(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cf.java"), """
                import java.util.concurrent.CompletableFuture;
                class Cf {
                  public void x() throws Exception {
                    CompletableFuture<String> f = CompletableFuture.completedFuture("a");
                    String v = CompletableFuture.completedFuture("b").get();
                  }
                }
                """);
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer().analyze(root);
        assertTrue(r.findings().stream().anyMatch(f -> "BLOCKING_GET_ON_COMPLETABLE_FUTURE".equals(f.ruleId())));
    }

    @Test
    void asyncWithoutEnableAsyncFlagged(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Svc.java"), """
                import org.springframework.scheduling.annotation.Async;
                class Svc { @Async public void run(){} }
                """);
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer().analyze(root);
        assertFalse(r.hasEnableAsync());
        assertTrue(r.findings().stream().anyMatch(f -> "ASYNC_WITHOUT_ENABLE_ASYNC".equals(f.ruleId())));
    }
}
