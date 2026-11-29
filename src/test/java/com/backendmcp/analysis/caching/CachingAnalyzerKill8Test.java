package com.backendmcp.analysis.caching;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.assertj.core.api.Assertions.*;

class CachingAnalyzerKill8Test {
    @TempDir Path root;

    @Test
    void nonJavaNonPropsFilesAreIgnoredEvenIfTheyContainCachingAnnotations() throws Exception {
        // These files contain caching markers but should be ignored by extension filter
        Files.writeString(root.resolve("README.md"), "@EnableCaching @Cacheable(\"x\") @Configuration");
        Files.writeString(root.resolve("notes.txt"), "@EnableCaching @Cacheable(\"x\") @Configuration");
        Files.writeString(root.resolve("data.json"), "{\"@EnableCaching\":true}");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        assertThat(r.hasEnableCaching()).isFalse();
        assertThat(r.cacheableMethodCount()).isZero();
        assertThat(r.cacheEvictMethodCount()).isZero();
        assertThat(r.cachePutMethodCount()).isZero();
        assertThat(r.configClassCount()).isZero();
        assertThat(r.findings()).isEmpty();
    }

    @Test
    void configurationWithEnableCachingIsNotCountedAsConfigWithoutEnableCaching() throws Exception {
        Path src = root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("CacheConfig.java"),
            "import org.springframework.context.annotation.Configuration;\n" +
            "import org.springframework.cache.annotation.EnableCaching;\n" +
            "@Configuration\n@EnableCaching\npublic class CacheConfig {}\n");
        Files.writeString(src.resolve("PlainConfig.java"),
            "import org.springframework.context.annotation.Configuration;\n" +
            "@Configuration\npublic class PlainConfig {}\n");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        assertThat(r.hasEnableCaching()).isTrue();
        assertThat(r.configClassCount()).isEqualTo(1);
        // PlainConfig is @Configuration without @EnableCaching; CacheConfig has @EnableCaching so excluded
        assertThat(r.configClassCount()).isEqualTo(1);
    }

    @Test
    void ttlDetectionIgnoresNonApplicationConfigFiles() throws Exception {
        Path src = root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("Svc.java"),
            "import org.springframework.cache.annotation.*;\n@EnableCaching\nclass Svc { @Cacheable(\"x\") String g(){return \"\";} }\n");
        // non-application properties/yaml with TTL keywords must not satisfy TTL check
        Files.writeString(root.resolve("other.properties"), "cache.ttl=60");
        Files.writeString(root.resolve("cache.yml"), "expiration: 60s");
        Files.writeString(root.resolve("random.yaml"), "expire: 60");
        Files.writeString(root.resolve("application.properties"), "spring.cache.type=simple\n");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        assertThat(r.findings()).anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId()));
    }

    @Test
    void applicationPropertiesWithoutTtlKeywordsTriggersMissingTtlFinding() throws Exception {
        Path src = root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("Svc.java"),
            "import org.springframework.cache.annotation.*;\n@EnableCaching\nclass Svc { @Cacheable(\"x\") String g(){return \"\";} }\n");
        Files.writeString(root.resolve("application.properties"), "spring.cache.type=simple\n");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        assertThat(r.hasEnableCaching()).isTrue();
        assertThat(r.hasCacheConfig()).isTrue();
        assertThat(r.findings()).anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId()));
    }

    @Test
    void extensionFilterRejectsNonJavaNonConfigFiles() throws Exception {
        Files.writeString(root.resolve("notes.java.bak"), "@EnableCaching @Cacheable(\"x\") @Configuration");
        Files.writeString(root.resolve("application.properties.old"), "spring.cache.ttl=60");
        Files.writeString(root.resolve("config.yml.bak"), "expiration: 60s");
        Path src = root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("Svc.java"),
            "import org.springframework.cache.annotation.*;\nimport org.springframework.context.annotation.Configuration;\n@Configuration\n@EnableCaching\nclass Svc { @Cacheable(\"x\") String g(){return \"\";} }\n");
        Files.writeString(root.resolve("application.properties"), "spring.cache.type=simple\n");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        assertThat(r.hasEnableCaching()).isTrue();
        assertThat(r.hasCacheConfig()).isTrue();
        assertThat(r.findings()).anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId()));
    }

    @Test
    void ttlConfigDetectedOnlyInApplicationNamedFiles() throws Exception {
        Path src = root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("Svc.java"),
            "import org.springframework.cache.annotation.*;\nimport org.springframework.context.annotation.Configuration;\n@Configuration\n@EnableCaching\nclass Svc { @Cacheable(\"x\") String g(){return \"\";} }\n");
        Files.writeString(root.resolve("application-dev.properties"), "spring.cache.cache-names=x\nspring.cache.ttl=60");
        Files.writeString(root.resolve("my-application.yml"), "spring:\n  cache:\n    expiration: 60s");
        Files.writeString(root.resolve("app.yaml"), "spring:\n  cache:\n    cache-ttl: 60");
        Files.writeString(root.resolve("application.properties"), "spring.cache.type=simple\n");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        assertThat(r.hasCacheConfig()).isTrue();
        assertThat(r.findings()).anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId()));
        Files.writeString(root.resolve("application.yml"), "spring:\n  cache:\n    cache-ttl: 60s\n");
        CachingAnalyzer.CachingAnalysisResult r2 = new CachingAnalyzer().analyze(root);
        assertThat(r2.findings()).noneMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId()));
    }
}
