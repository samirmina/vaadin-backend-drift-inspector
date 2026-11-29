package com.backendmcp.analysis.async;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AsyncReactiveAnalyzerKill3Test {

    @Test
    void blockingCallAtFortyNinthLineAfterAsyncIsDetected(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"), "import org.springframework.scheduling.annotation.EnableAsync; @EnableAsync class Cfg{}");
        StringBuilder body = new StringBuilder();
        body.append("import org.springframework.scheduling.annotation.Async;\n");
        body.append("class Svc {\n");
        body.append("  @Async\n"); // i points here
        body.append("  public void run() {\n");
        for (int k = 0; k < 47; k++) { // j becomes 2..48 while scanning; need blocking at j == i+49
            body.append("    int v").append(k).append(" = ").append(k).append(";\n");
        }
        body.append("    Thread.sleep(1);\n"); // 49th line after @Async
        body.append("  }\n");
        body.append("}\n");
        Files.writeString(src.resolve("Svc.java"), body.toString());

        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer().analyze(root);
        assertEquals(1, r.blockingInAsyncCount());
        assertTrue(r.findings().stream().anyMatch(f -> "BLOCKING_CALL_IN_ASYNC".equals(f.ruleId())));
    }

    @Test
    void fluxOnlyReactiveFileGetsMissingErrorHandlerFinding(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("R.java"), """
                import reactor.core.publisher.Flux;
                class R {
                  public Flux<String> all() { return Flux.just("a"); }
                }
                """);
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer().analyze(root);
        assertEquals(1, r.reactiveMethodCount());
        assertTrue(r.findings().stream().anyMatch(f -> "REACTIVE_WITHOUT_ERROR_HANDLER".equals(f.ruleId())));
    }

    @Test
    void monoOnlyReactiveFileGetsMissingErrorHandlerFinding(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("R.java"), """
                import reactor.core.publisher.Mono;
                class R {
                  public Mono<String> one() { return Mono.just("a"); }
                }
                """);
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer().analyze(root);
        assertEquals(1, r.reactiveMethodCount());
        assertTrue(r.findings().stream().anyMatch(f -> "REACTIVE_WITHOUT_ERROR_HANDLER".equals(f.ruleId())));
    }

    @Test
    void nonJavaFileIsIgnored(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("notes.txt"), "@Async Thread.sleep(1) Mono Flux CompletableFuture");
        Path dirNamedJava = root.resolve("not-a-file.java");
        Files.createDirectories(dirNamedJava);
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer().analyze(root);
        assertEquals(0, r.asyncMethodCount());
        assertEquals(0, r.reactiveMethodCount());
        assertEquals(0, r.completableFutureCount());
        assertTrue(r.findings().isEmpty());
    }
}
