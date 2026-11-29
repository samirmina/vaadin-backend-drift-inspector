package com.backendmcp.analysis.caching;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

class CachingAnalyzerKill10Test {

    @Test
    void resultGettersAndCounts(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"), "@Configuration\nclass Cfg {}\n");
        Files.writeString(src.resolve("Svc.java"), """
                import org.springframework.cache.annotation.Cacheable;
                import org.springframework.cache.annotation.CacheEvict;
                import org.springframework.cache.annotation.CachePut;
                class Svc {
                  @Cacheable public String read() { return "x"; }
                  @CacheEvict public void evict() {}
                  @CachePut public String put() { return "y"; }
                }
                """);
        Files.writeString(root.resolve("application.properties"), "spring.cache.type=simple\n");
        var r = new CachingAnalyzer().analyze(root);
        assertThat(r.findings()).isNotEmpty();
        assertThat(r.totalFindings()).isEqualTo(r.findings().size());
        assertThat(r.configClassCount()).isEqualTo(1);
        assertThat(r.cachingEnabledClassCount()).isEqualTo(0);
        assertThat(r.cacheableMethodCount()).isEqualTo(1);
        assertThat(r.cacheEvictMethodCount()).isEqualTo(1);
        assertThat(r.cachePutMethodCount()).isEqualTo(1);
        assertThat(r.hasEnableCaching()).isFalse();
        assertThat(r.hasCacheConfig()).isTrue();
        assertThat(r.hasHigh()).isTrue();
        assertThat(r.hasCritical()).isFalse();
        assertThat(r.highCount()).isGreaterThanOrEqualTo(1);
        assertThat(r.mediumCount()).isGreaterThanOrEqualTo(1);
        assertThat(r.lowCount()).isGreaterThanOrEqualTo(1);
        assertThat(r.criticalCount()).isEqualTo(0);
        var summary = r.toSummary();
        assertThat(summary).contains("Caching Analysis Report");
        assertThat(summary).contains("MISSING_ENABLE_CACHING");
        assertThat(summary).contains("Recommendation:");
    }

    @Test
    void findingGetters(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Svc.java"), """
                import org.springframework.cache.annotation.Cacheable;
                class Svc { @Cacheable public String read() { return "x"; } }
                """);
        var r = new CachingAnalyzer().analyze(root);
        var f = r.findings().stream().filter(x -> "CACHEABLE_WITHOUT_NAMES".equals(x.ruleId())).findFirst().orElseThrow();
        assertThat(f.ruleId()).isEqualTo("CACHEABLE_WITHOUT_NAMES");
        assertThat(f.severity()).isEqualTo("Medium");
        assertThat(f.filePath()).contains("Svc.java");
        assertThat(f.description()).isNotBlank();
        assertThat(f.recommendation()).isNotBlank();
    }

    @Test
    void extractMethodNameUnknownBranch(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        // @Cacheable line also has side effect keyword but not a method signature matching \w+ \w+(
        Files.writeString(src.resolve("Svc.java"), """
                import org.springframework.cache.annotation.Cacheable;
                class Svc {
                  @Cacheable public void save() {}
                }
                """);
        var r = new CachingAnalyzer().analyze(root);
        assertThat(r.findings()).anyMatch(f -> "CACHEABLE_WITH_SIDE_EFFECTS".equals(f.ruleId()) && f.description().contains("save"));
    }

    @Test
    void hasCacheTTLConfigFalseWhenCacheConfigButNoTtl(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"), "@Configuration\n@EnableCaching\nclass Cfg {}\n");
        Files.writeString(src.resolve("Svc.java"), """
                import org.springframework.cache.annotation.Cacheable;
                class Svc { @Cacheable(value="a") public String read(){ return "x"; } }
                """);
        Files.writeString(root.resolve("application.properties"), "spring.cache.type=simple\n");
        var r = new CachingAnalyzer().analyze(root);
        assertThat(r.hasCacheConfig()).isTrue();
        assertThat(r.findings()).anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId()));
    }
}
