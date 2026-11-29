package com.backendmcp.analysis.caching;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;

import static org.assertj.core.api.Assertions.*;

class CachingAnalyzerKill12Test {

    @Test
    void lowCountIsExactWhenMixedSeveritiesPresent(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("CacheConfig.java"),
                "import org.springframework.cache.annotation.CacheConfig;\n" +
                "@CacheConfig\nclass CacheConfig {}\n");
        Files.writeString(src.resolve("Svc.java"),
                "import org.springframework.cache.annotation.Cacheable;\n" +
                "class Svc { @Cacheable public String read(){ return \"x\"; } }\n");
        Files.writeString(root.resolve("application.properties"), "spring.cache.type=simple\n");

        var r = new CachingAnalyzer().analyze(root);
        assertThat(r.highCount()).isGreaterThanOrEqualTo(1);
        assertThat(r.mediumCount()).isGreaterThanOrEqualTo(1);
        assertThat(r.lowCount()).isEqualTo(1);
        assertThat(r.criticalCount()).isEqualTo(0);
        assertThat(r.totalFindings()).isEqualTo(r.criticalCount() + r.highCount() + r.mediumCount() + r.lowCount());
    }

    @Test
    void hasCacheTTLConfigIgnoresNonAppConfigNames(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"), "@EnableCaching\nclass Cfg {}\n");
        Files.writeString(src.resolve("Svc.java"),
                "import org.springframework.cache.annotation.Cacheable;\n" +
                "class Svc { @Cacheable(\"a\") public String read(){ return \"x\"; } }\n");
        Files.writeString(root.resolve("cache.properties"), "ttl=60\n");
        Files.writeString(root.resolve("application.properties"), "spring.cache.type=simple\n");
        var r = new CachingAnalyzer().analyze(root);
        assertThat(r.findings()).anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId()));
    }

    @Test
    void analyzeDirectoryFilterOnlyScansRelevantExtensions(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("notes.txt"), "@Cacheable\n@EnableCaching\n");
        Files.writeString(src.resolve("Svc.java"), "class Svc { void x(){} }");
        var r = new CachingAnalyzer().analyze(root);
        assertThat(r.hasEnableCaching()).isFalse();
        assertThat(r.cacheableMethodCount()).isEqualTo(0);
    }
}
