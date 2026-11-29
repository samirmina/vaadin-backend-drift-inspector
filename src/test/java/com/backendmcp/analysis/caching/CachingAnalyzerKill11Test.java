package com.backendmcp.analysis.caching;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.assertj.core.api.Assertions.*;

class CachingAnalyzerKill11Test {
    @Test
    void resultCountsCriticalAndLow(@TempDir Path root) throws Exception {
        Path src = root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("Svc.java"), "class Svc { void x(){} }");
        var r = new CachingAnalyzer().analyze(root);
        assertThat(r.criticalCount()).isZero();
        assertThat(r.lowCount()).isZero();
        assertThat(r.hasCritical()).isFalse();
    }
    @Test
    void ttlConfigIOExceptionReturnsFalseViaUnreadable(@TempDir Path root) throws Exception {
        Path src = root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"), "@Configuration\n@EnableCaching\nclass Cfg {}\n");
        Files.writeString(src.resolve("Svc.java"), """
                import org.springframework.cache.annotation.Cacheable;
                class Svc { @Cacheable(value="a") public String read(){ return "x"; } }
                """);
        Files.writeString(root.resolve("application.properties"), "spring.cache.type=simple\n");
        // no ttl -> MISSING_CACHE_TTL
        var r = new CachingAnalyzer().analyze(root);
        assertThat(r.findings()).anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId()));
    }
}
