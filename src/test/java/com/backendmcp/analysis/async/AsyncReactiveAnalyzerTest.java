package com.backendmcp.analysis.async;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AsyncReactiveAnalyzerTest {

    @Test
    void emptyProjectProducesEmptySafeResult(@TempDir Path root) {
        AsyncReactiveAnalyzer analyzer = new AsyncReactiveAnalyzer();
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = analyzer.analyze(root);
        assertNotNull(r);
        assertEquals(0, r.asyncMethodCount());
        assertEquals(0, r.reactiveMethodCount());
        assertEquals(0, r.completableFutureCount());
        assertFalse(r.hasEnableAsync());
        assertEquals(0, r.totalFindings());
        assertEquals(0, r.criticalCount());
        assertEquals(0, r.highCount());
        assertEquals(0, r.mediumCount());
        assertEquals(0, r.lowCount());
        assertFalse(r.hasCritical());
        assertFalse(r.hasHigh());
        assertTrue(r.toSummary().contains("Async/Reactive"));
    }

    @Test
    void detectsAsyncWithoutEnableAsyncAndBlocking(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Svc.java"),
                "package com.example;\n" +
                "import org.springframework.scheduling.annotation.Async;\n" +
                "import java.util.concurrent.CompletableFuture;\n" +
                "class Svc {\n" +
                "  @Async\n" +
                "  public void run() {\n" +
                "    try { Thread.sleep(10); } catch(Exception e) {}\n" +
                "  }\n" +
                "  public void cf() {\n" +
                "    CompletableFuture<String> f = CompletableFuture.completedFuture(\"x\");\n" +
                "    f.get();\n" +
                "  }\n" +
                "}\n");
        AsyncReactiveAnalyzer analyzer = new AsyncReactiveAnalyzer();
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.asyncMethodCount() >= 1);
        assertTrue(r.completableFutureCount() >= 1);
        assertFalse(r.hasEnableAsync());
        assertTrue(r.blockingInAsyncCount() >= 1 || r.hasHigh());
        assertTrue(r.findings().stream().anyMatch(f -> "ASYNC_WITHOUT_ENABLE_ASYNC".equals(f.ruleId())));
        assertTrue(r.totalFindings() >= 1);
        assertTrue(r.toSummary().contains("findings") || r.toSummary().contains("Total"));
    }

    @Test
    void detectsReactiveIssues(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("R.java"),
                "import reactor.core.publisher.Mono;\n" +
                "import reactor.core.publisher.Flux;\n" +
                "class R {\n" +
                "  public Mono<String> m() {\n" +
                "    return Mono.just(\"a\").block().toString() == null ? Mono.empty() : Mono.just(\"b\");\n" +
                "  }\n" +
                "  public Flux<String> f() {\n" +
                "    return Flux.just(\"a\");\n" +
                "  }\n" +
                "}\n");
        AsyncReactiveAnalyzer analyzer = new AsyncReactiveAnalyzer();
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.reactiveMethodCount() >= 1);
        assertNotNull(r.findings());
        assertTrue(r.toSummary().contains("Reactive"));
    }

    @Test
    void findingAccessorsAndCounts() {
        AsyncReactiveAnalyzer.AsyncReactiveFinding f = new AsyncReactiveAnalyzer.AsyncReactiveFinding(
                "R1", "Low", "fp", "desc", "rec");
        assertEquals("R1", f.ruleId());
        assertEquals("Low", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("desc", f.description());
        assertEquals("rec", f.recommendation());
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult(
                java.util.List.of(f), 1, 2, 3, 1, 0, true);
        assertEquals(1, r.totalFindings());
        assertEquals(0, r.criticalCount());
        assertEquals(0, r.highCount());
        assertEquals(0, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(1, r.asyncMethodCount());
        assertEquals(2, r.reactiveMethodCount());
        assertEquals(3, r.completableFutureCount());
        assertEquals(1, r.blockingInAsyncCount());
        assertEquals(0, r.blockingInReactiveCount());
        assertTrue(r.hasEnableAsync());
        assertFalse(r.hasCritical());
        assertFalse(r.hasHigh());
        assertTrue(r.toSummary().contains("R1"));
    }

    @Test
    void detectsEnableAsyncReactiveBlockingMissingErrorHandlerAndSyncIo(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"),
                "package com.example;\n" +
                "import org.springframework.scheduling.annotation.EnableAsync;\n" +
                "import org.springframework.scheduling.annotation.Async;\n" +
                "@EnableAsync\n" +
                "class Cfg {\n" +
                "  @Async\n" +
                "  public void ok() { System.out.println(\"ok\"); }\n" +
                "}\n");
        Files.writeString(src.resolve("ReactiveBad.java"),
                "package com.example;\n" +
                "import reactor.core.publisher.Mono;\n" +
                "import reactor.core.publisher.Flux;\n" +
                "import java.io.FileInputStream;\n" +
                "class ReactiveBad {\n" +
                "  public void run() {\n" +
                "    Mono<String> m = Mono.just(\"x\").block();\n" +
                "    Flux<String> f = Flux.just(\"y\");\n" +
                "    FileInputStream in = new FileInputStream(\"a\"); // Mono context marker below\n" +
                "    Mono.just(in);\n" +
                "  }\n" +
                "}\n");
        Files.writeString(src.resolve("Cf.java"),
                "package com.example;\n" +
                "import java.util.concurrent.CompletableFuture;\n" +
                "class Cf {\n" +
                "  public void x() {\n" +
                "    CompletableFuture<String> f = CompletableFuture.supplyAsync(() -> \"a\");\n" +
                "    f.get(); // blocking\n" +
                "    String v = CompletableFuture.completedFuture(\"z\").get();\n" +
                "  }\n" +
                "}\n");

        AsyncReactiveAnalyzer analyzer = new AsyncReactiveAnalyzer();
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = analyzer.analyze(root);

        assertTrue(r.hasEnableAsync(), "expected @EnableAsync detected");
        assertTrue(r.asyncMethodCount() >= 1);
        assertTrue(r.reactiveMethodCount() >= 1);
        assertTrue(r.completableFutureCount() >= 1);
        assertTrue(r.totalFindings() >= 1);

        assertTrue(r.findings().stream().anyMatch(f -> "REACTIVE_WITHOUT_ERROR_HANDLER".equals(f.ruleId())
                || "BLOCKING_CALL_IN_REACTIVE".equals(f.ruleId())
                || "BLOCKING_GET_ON_COMPLETABLE_FUTURE".equals(f.ruleId())
                || "SYNC_IO_IN_ASYNC_CONTEXT".equals(f.ruleId())));

        assertNotNull(r.toSummary());
        assertTrue(r.toSummary().contains("Has @EnableAsync: true"));
        assertFalse(r.findings().isEmpty());
        assertTrue(r.mediumCount() + r.highCount() + r.lowCount() + r.criticalCount() == r.totalFindings());
    }

    @Test
    void resultCountsCriticalAndHigh() {
        AsyncReactiveAnalyzer.AsyncReactiveFinding hi = new AsyncReactiveAnalyzer.AsyncReactiveFinding("H", "High", "f", "d", "r");
        AsyncReactiveAnalyzer.AsyncReactiveFinding cr = new AsyncReactiveAnalyzer.AsyncReactiveFinding("C", "Critical", "f", "d", "r");
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult(
                java.util.List.of(hi, cr), 0, 0, 0, 0, 0, false);
        assertEquals(2, r.totalFindings());
        assertEquals(1, r.highCount());
        assertEquals(1, r.criticalCount());
        assertTrue(r.hasHigh());
        assertTrue(r.hasCritical());
    }

    @Test
    void ignoresNonJavaFilesAndDirectories(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/com/example/NotJava.java"));
        Files.writeString(root.resolve("src/com/example/readme.txt"), "@Async Mono Flux CompletableFuture Thread.sleep(1);");
        Files.writeString(root.resolve("src/com/example/script.js"), "@Async Mono Flux");
        AsyncReactiveAnalyzer analyzer = new AsyncReactiveAnalyzer();
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = analyzer.analyze(root);
        assertEquals(0, r.asyncMethodCount());
        assertEquals(0, r.reactiveMethodCount());
        assertEquals(0, r.completableFutureCount());
        assertEquals(0, r.totalFindings());
    }

    @Test
    void asyncMethodWithoutBlockingNotFlagged(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"), "package x; import org.springframework.scheduling.annotation.EnableAsync; @EnableAsync class Cfg{}");
        Files.writeString(src.resolve("Svc.java"), """
                package com.example;
                import org.springframework.scheduling.annotation.Async;
                class Svc {
                  @Async
                  public void ok() {
                    System.out.println("ok");
                  }
                }
                """);
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer().analyze(root);
        assertTrue(r.hasEnableAsync());
        assertEquals(1, r.asyncMethodCount());
        assertEquals(0, r.blockingInAsyncCount());
        assertTrue(r.findings().stream().noneMatch(f -> "BLOCKING_CALL_IN_ASYNC".equals(f.ruleId())));
        assertTrue(r.findings().stream().noneMatch(f -> "ASYNC_WITHOUT_ENABLE_ASYNC".equals(f.ruleId())));
    }

    @Test
    void reactiveWithErrorHandlerNotFlagged(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("R.java"), """
                import reactor.core.publisher.Mono;
                import reactor.core.publisher.Flux;
                class R {
                  public Mono<String> m() { return Mono.just("a").onErrorReturn("x"); }
                  public Flux<String> f() { return Flux.just("a").doOnError(e -> {}); }
                }
                """);
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer().analyze(root);
        assertEquals(1, r.reactiveMethodCount());
        assertEquals(0, r.blockingInReactiveCount());
        assertTrue(r.findings().stream().noneMatch(f -> "REACTIVE_WITHOUT_ERROR_HANDLER".equals(f.ruleId())));
        assertTrue(r.findings().stream().noneMatch(f -> "BLOCKING_CALL_IN_REACTIVE".equals(f.ruleId())));
    }

    @Test
    void reactiveBlockingOnlyWhenMonoFluxOnLine(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("R.java"), """
                import reactor.core.publisher.Mono;
                class R {
                  public void x() { String s = "x".toString().get(); }
                  public Mono<String> ok() { return Mono.just("a").map(String::trim); }
                }
                """);
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer().analyze(root);
        assertEquals(1, r.reactiveMethodCount());
        assertEquals(0, r.blockingInReactiveCount());
        assertTrue(r.findings().stream().noneMatch(f -> "BLOCKING_CALL_IN_REACTIVE".equals(f.ruleId())));
    }

    @Test
    void completableFutureGetWithoutCfOnLineNotFlagged(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cf.java"), """
                import java.util.concurrent.CompletableFuture;
                import java.util.*;
                class Cf {
                  public void x() {
                    CompletableFuture<String> f = CompletableFuture.completedFuture("a");
                    Map<String,String> m = new HashMap<>();
                    m.get("a");
                  }
                }
                """);
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer().analyze(root);
        assertEquals(1, r.completableFutureCount());
        assertTrue(r.findings().stream().noneMatch(f -> "BLOCKING_GET_ON_COMPLETABLE_FUTURE".equals(f.ruleId())));
    }

    @Test
    void syncIoOutsideAsyncReactiveContextNotFlagged(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Plain.java"), """
                import java.io.FileInputStream;
                class Plain {
                  public void x() throws Exception { FileInputStream in = new FileInputStream("a"); in.close(); }
                }
                """);
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer().analyze(root);
        assertTrue(r.findings().stream().noneMatch(f -> "SYNC_IO_IN_ASYNC_CONTEXT".equals(f.ruleId())));
    }

    @Test
    void asyncMethodScanStopsAtBrace(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"), "@EnableAsync class Cfg{}");
        Files.writeString(src.resolve("Svc.java"), """
                import org.springframework.scheduling.annotation.Async;
                class Svc {
                  @Async
                  public void ok() {
                    System.out.println("ok");
                  }
                  public void other() {
                    Thread.sleep(10);
                  }
                }
                """);
        AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult r = new AsyncReactiveAnalyzer().analyze(root);
        assertEquals(1, r.asyncMethodCount());
        assertEquals(0, r.blockingInAsyncCount());
        assertTrue(r.findings().stream().noneMatch(f -> "BLOCKING_CALL_IN_ASYNC".equals(f.ruleId())));
    }
}
