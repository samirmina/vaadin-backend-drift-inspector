package com.backendmcp.analysis.async;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AsyncReactiveAnalyzerKill2Test {

    @Test
    void blockingGetRequiresCompletableFutureOnSameLine(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cf.java"), """
                import java.util.concurrent.CompletableFuture;
                import java.util.Map;
                import java.util.HashMap;
                class Cf {
                  public void x() {
                    CompletableFuture<String> f = CompletableFuture.completedFuture("a");
                    Map<String,String> m = new HashMap<>();
                    m.get("a");
                  }
                }
                """);
        var r = new AsyncReactiveAnalyzer().analyze(root);
        assertEquals(1, r.completableFutureCount());
        assertFalse(r.findings().stream().anyMatch(f -> "BLOCKING_GET_ON_COMPLETABLE_FUTURE".equals(f.ruleId())));
    }

    @Test
    void syncIoOnlyWhenAsyncReactiveContextOnSameLine(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("A.java"), """
                import java.io.FileInputStream;
                import reactor.core.publisher.Mono;
                class A {
                  void x() throws Exception {
                    FileInputStream in = new FileInputStream("a");
                    in.close();
                  }
                }
                """);
        var r = new AsyncReactiveAnalyzer().analyze(root);
        assertTrue(r.reactiveMethodCount() >= 1);
        assertFalse(r.findings().stream().anyMatch(f -> "SYNC_IO_IN_ASYNC_CONTEXT".equals(f.ruleId())));
    }

    @Test
    void asyncWithoutEnableAsyncOnlyWhenAsyncPresent(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Plain.java"), "class Plain { void x(){} }");
        var r = new AsyncReactiveAnalyzer().analyze(root);
        assertEquals(0, r.asyncMethodCount());
        assertFalse(r.hasEnableAsync());
        assertFalse(r.findings().stream().anyMatch(f -> "ASYNC_WITHOUT_ENABLE_ASYNC".equals(f.ruleId())));
    }
}
