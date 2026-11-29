package com.backendmcp.analysis.caching;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.assertj.core.api.Assertions.*;

class CachingAnalyzerKill7Test {
    @TempDir Path root;

    @Test
    void ttlConfigDetectedInApplicationProperties() throws Exception {
        Path src = root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("A.java"),
            "import org.springframework.cache.annotation.*;\n@EnableCaching\nclass A { @Cacheable(\"x\") String g(){return \"\";} }\n");
        Files.writeString(root.resolve("application.properties"), "spring.cache.type=caffeine\nspring.cache.caffeine.spec=expireAfterWrite=60s\n");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        assertThat(r.findings()).noneMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId()));
        assertThat(r.hasCacheConfig()).isTrue();
    }

    @Test
    void ttlConfigDetectedViaTtlKey() throws Exception {
        Path src = root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("A.java"),
            "import org.springframework.cache.annotation.*;\n@EnableCaching\nclass A { @Cacheable(\"x\") String g(){return \"\";} }\n");
        Files.writeString(root.resolve("application.yml"), "spring:\n  cache:\n    ttl: 100\n");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        assertThat(r.findings()).noneMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId()));
    }

    @Test
    void nonMatchingFilesNotScanned() throws Exception {
        Files.writeString(root.resolve("notes.txt"), "@EnableCaching @Cacheable save delete");
        Files.writeString(root.resolve("data.json"), "{\"spring.cache\":\"x\"}");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        assertThat(r.hasEnableCaching()).isFalse();
        assertThat(r.cacheableMethodCount()).isZero();
        assertThat(r.hasCacheConfig()).isFalse();
        assertThat(r.findings()).isEmpty();
    }

    @Test
    void hasCacheTtlConfigIgnoresNonApplicationFiles() throws Exception {
        Path src = root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("A.java"),
            "import org.springframework.cache.annotation.*;\n@EnableCaching\nclass A { @Cacheable(\"x\") String g(){return \"\";} }\n");
        Files.writeString(root.resolve("application.properties"), "spring.cache.type=simple\n");
        Files.writeString(root.resolve("random.properties"), "ttl=999\n");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        // random.properties has ttl but is not application.* so should be ignored
        assertThat(r.findings()).anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId()));
    }

    @Test
    void hasCacheTtlConfigReadsApplicationYaml() throws Exception {
        Path src = root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("A.java"),
            "import org.springframework.cache.annotation.*;\n@EnableCaching\nclass A { @Cacheable(\"x\") String g(){return \"\";} }\n");
        Files.writeString(root.resolve("application.yaml"), "spring.cache.expiration: 5m\n");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        assertThat(r.findings()).noneMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId()));
    }
}
