package com.backendmcp.analysis.caching;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class CachingAnalyzerTest {

    @Test
    void emptyProjectHasNoFindings(@TempDir Path root) {
        CachingAnalyzer analyzer = new CachingAnalyzer();
        CachingAnalyzer.CachingAnalysisResult r = analyzer.analyze(root);
        assertNotNull(r);
        assertEquals(0, r.totalFindings());
        assertEquals(0, r.cacheableMethodCount());
        assertEquals(0, r.cacheEvictMethodCount());
        assertEquals(0, r.cachePutMethodCount());
        assertFalse(r.hasEnableCaching());
        assertFalse(r.hasCacheConfig());
        assertTrue(r.toSummary().contains("Caching"));
    }

    @Test
    void detectsCacheAnnotationsWithoutEnableCachingAndIssues(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Svc.java"),
                "import org.springframework.cache.annotation.Cacheable;\n" +
                "import org.springframework.cache.annotation.CacheEvict;\n" +
                "import org.springframework.cache.annotation.CachePut;\n" +
                "import org.springframework.context.annotation.Configuration;\n" +
                "@Configuration\n" +
                "class Svc {\n" +
                "  @Cacheable\n" +
                "  public String getName() { return \"x\"; }\n" +
                "  @Cacheable\n" +
                "  public void saveUser() {}\n" +
                "  @CacheEvict\n" +
                "  public void clear() {}\n" +
                "  @CachePut\n" +
                "  public String put() { return \"y\"; }\n" +
                "}\n");
        Files.writeString(root.resolve("application.properties"), "spring.cache.type=caffeine\n");
        CachingAnalyzer analyzer = new CachingAnalyzer();
        CachingAnalyzer.CachingAnalysisResult r = analyzer.analyze(root);
        assertEquals(1, r.cacheableMethodCount());
        assertEquals(1, r.cacheEvictMethodCount());
        assertEquals(1, r.cachePutMethodCount());
        assertEquals(1, r.configClassCount());
        assertEquals(0, r.cachingEnabledClassCount());
        assertFalse(r.hasEnableCaching());
        assertTrue(r.hasCacheConfig());
        assertTrue(r.hasHigh());
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_ENABLE_CACHING".equals(f.ruleId()) && "High".equals(f.severity())));
        assertTrue(r.findings().stream().anyMatch(f -> "CACHEABLE_WITHOUT_NAMES".equals(f.ruleId()) && "Medium".equals(f.severity())));
        assertFalse(r.findings().stream().anyMatch(f -> "CACHEABLE_WITH_SIDE_EFFECTS".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId()) && "Low".equals(f.severity())));
    }

    @Test
    void cacheableSideEffectAndNameBoundaries(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"), "@Configuration\n@EnableCaching\nclass Cfg {}\n");
        Files.writeString(src.resolve("Svc.java"),
                "import org.springframework.cache.annotation.Cacheable;\n" +
                "class Svc {\n" +
                "  @Cacheable public void saveUser() {}\n" +
                "  @Cacheable public String read() { return \"x\"; }\n" +
                "}\n");
        Files.writeString(root.resolve("application.yml"), "spring:\n  cache:\n    type: simple\n");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        assertTrue(r.findings().stream().anyMatch(f -> "CACHEABLE_WITH_SIDE_EFFECTS".equals(f.ruleId())),
                "findings=" + r.findings().stream().map(f->f.ruleId()+":"+f.description()).toList());
        assertTrue(r.findings().stream().anyMatch(f -> "CACHEABLE_WITHOUT_NAMES".equals(f.ruleId())));
    }

    @Test
    void extractMethodNameAndTtlConfigBranches(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Svc.java"), """
                import org.springframework.cache.annotation.Cacheable;
                class Svc {
                  @Cacheable public void deleteAll() {}
                }
                """);
        Files.writeString(root.resolve("application.properties"), "spring.cache.type=caffeine\nspring.cache.caffeine.spec=expireAfterWrite=10m\n");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        assertTrue(r.findings().stream().anyMatch(f -> "CACHEABLE_WITH_SIDE_EFFECTS".equals(f.ruleId()) && f.description().contains("deleteAll")));
        assertFalse(r.findings().stream().anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId())));

        Path root2 = root.resolve("r2");
        Files.createDirectories(root2.resolve("src"));
        Files.writeString(root2.resolve("src/Svc.java"), """
                import org.springframework.cache.annotation.Cacheable;
                class Svc { @Cacheable public void updateItem() {} }
                """);
        Files.writeString(root2.resolve("application.yaml"), "spring:\n  cache:\n    cache-names: a\n    ttl: 10\n");
        CachingAnalyzer.CachingAnalysisResult r2 = new CachingAnalyzer().analyze(root2);
        assertFalse(r2.findings().stream().anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId())));
    }

    @Test
    void cacheEvictWithoutCacheableAndCacheableWithNames(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"),
                "import org.springframework.cache.annotation.EnableCaching;\n" +
                "import org.springframework.context.annotation.Configuration;\n" +
                "@Configuration\n@EnableCaching\nclass Cfg {}\n");
        Files.writeString(src.resolve("Svc.java"),
                "import org.springframework.cache.annotation.CacheEvict;\n" +
                "class Svc { @CacheEvict(value=\"users\") public void clear(){} }\n");
        Files.writeString(root.resolve("application.yml"), "spring:\n  cache:\n    type: caffeine\n    caffeine:\n      spec: expireAfterWrite=5m\n");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        assertTrue(r.hasEnableCaching());
        assertEquals(0, r.cacheableMethodCount());
        assertEquals(1, r.cacheEvictMethodCount());
        assertTrue(r.findings().stream().anyMatch(f -> "CACHE_EVICT_WITHOUT_CACHEABLE".equals(f.ruleId())),
                "findings=" + r.findings().stream().map(CachingAnalyzer.CachingFinding::ruleId).toList());
        assertFalse(r.findings().stream().anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId())),
                "TTL configured via expireAfterWrite; findings=" + r.findings().stream().map(CachingAnalyzer.CachingFinding::ruleId).toList());
    }

    @Test
    void ttlConfigVariantsAndCacheableNamePositive(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"), "@Configuration\n@EnableCaching\nclass Cfg {}\n");
        Files.writeString(src.resolve("Svc.java"),
                "import org.springframework.cache.annotation.Cacheable;\n" +
                "class Svc {\n" +
                "  @Cacheable(value=\"users\") public String read(int id){ return \"x\"; }\n" +
                "}\n");
        Files.writeString(root.resolve("application.properties"), "spring.cache.type=caffeine\nspring.cache.cache-ttl=10m\n");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        assertFalse(r.findings().stream().anyMatch(f -> "CACHEABLE_WITHOUT_NAMES".equals(f.ruleId())),
                "findings=" + r.findings().stream().map(CachingAnalyzer.CachingFinding::ruleId).toList());
        assertFalse(r.findings().stream().anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId())),
                "findings=" + r.findings().stream().map(CachingAnalyzer.CachingFinding::ruleId).toList());
    }

    @Test
    void detectsEnableCachingAndConfig(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("CacheCfg.java"),
                "import org.springframework.cache.annotation.EnableCaching;\n" +
                "import org.springframework.context.annotation.Configuration;\n" +
                "@Configuration\n" +
                "@EnableCaching\n" +
                "class CacheCfg {}\n");
        Files.writeString(src.resolve("Svc.java"),
                "import org.springframework.cache.annotation.Cacheable;\n" +
                "import org.springframework.cache.annotation.CacheEvict;\n" +
                "class Svc {\n" +
                "  @Cacheable(value=\"users\")\n" +
                "  public String get(int id) { return \"x\"; }\n" +
                "  @CacheEvict(value=\"users\")\n" +
                "  public void evict() {}\n" +
                "}\n");
        Files.writeString(root.resolve("application.properties"), "spring.cache.type=simple\n");
        CachingAnalyzer analyzer = new CachingAnalyzer();
        CachingAnalyzer.CachingAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.hasEnableCaching(), "expected @EnableCaching detected");
        assertTrue(r.hasCacheConfig(), "expected spring.cache config detected");
        assertTrue(r.cachingEnabledClassCount() >= 1);
        assertTrue(r.cacheableMethodCount() >= 1);
        assertTrue(r.cacheEvictMethodCount() >= 1);
        assertNotNull(r.toSummary());
    }

    @Test
    void extractMethodNameUnknownAndTtlVariants(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Svc.java"),
                "import org.springframework.cache.annotation.Cacheable;\n" +
                "class Svc {\n" +
                "  @Cacheable // save operation\n" +
                "  public String read() { return \"x\"; }\n" +
                "}\n");
        Files.writeString(root.resolve("application.yml"), "spring:\n  cache:\n    redis:\n      time-to-live: 60000\n");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        assertTrue(r.findings().stream().anyMatch(f -> "CACHEABLE_WITH_SIDE_EFFECTS".equals(f.ruleId()) && f.description().contains("unknown")),
                "findings=" + r.findings().stream().map(f -> f.ruleId()+":"+f.description()).toList());
        assertFalse(r.findings().stream().anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId())),
                "ttl/expiration/expire variants should be detected; findings=" + r.findings().stream().map(CachingAnalyzer.CachingFinding::ruleId).toList());

        Path root2 = root.resolve("cache-root2");
        Files.createDirectories(root2.resolve("src"));
        Files.writeString(root2.resolve("src/Svc.java"),
                "import org.springframework.cache.annotation.Cacheable;\n" +
                "@EnableCaching\nclass Svc { @Cacheable(value=\"x\") public String read(){return \"x\";} }\n");
        Files.writeString(root2.resolve("application.properties"), "spring.cache.expiration=10m\n");
        CachingAnalyzer.CachingAnalysisResult r2 = new CachingAnalyzer().analyze(root2);
        assertFalse(r2.findings().stream().anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId())),
                "expiration should count as TTL; findings=" + r2.findings());

        Path root3 = root.resolve("cache-root3");
        Files.createDirectories(root3.resolve("src"));
        Files.writeString(root3.resolve("src/Svc.java"),
                "import org.springframework.cache.annotation.Cacheable;\n" +
                "@EnableCaching\nclass Svc { @Cacheable(value=\"x\") public String read(){return \"x\";} }\n");
        Files.writeString(root3.resolve("application.yaml"), "spring:\n  cache:\n    expire: 10s\n");
        CachingAnalyzer.CachingAnalysisResult r3 = new CachingAnalyzer().analyze(root3);
        assertFalse(r3.findings().stream().anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId())),
                "expire should count as TTL; findings=" + r3.findings());
    }

    @Test
    void ttlConfigVariantsAndCacheableSideEffectsShape(@TempDir Path root) throws Exception {
        // .yml TTL variant + cacheable without names + side-effect method name extracted
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Svc.java"),
                "import org.springframework.cache.annotation.Cacheable;\n" +
                "import org.springframework.cache.annotation.EnableCaching;\n" +
                "@EnableCaching\n" +
                "class Svc {\n" +
                "  @Cacheable // save operation\n" +
                "  public String saveUser() { return \"x\"; }\n" +
                "}\n");
        Files.writeString(root.resolve("application.yml"), "spring:\n  cache:\n    cache-ttl: 10\n");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        assertTrue(r.hasEnableCaching());
        assertFalse(r.findings().stream().anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId())),
                "cache-ttl in yml should be detected; " + r.findings());
        assertTrue(r.findings().stream().anyMatch(f -> "CACHEABLE_WITHOUT_NAMES".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "CACHEABLE_WITH_SIDE_EFFECTS".equals(f.ruleId()) && f.description().contains("unknown")),
                "side-effect keyword is detected on the @Cacheable line; " + r.findings());

        // application.properties with no TTL key should still be treated as config file scanned, but not as TTL present
        Path root2 = root.resolve("no-ttl");
        Files.createDirectories(root2.resolve("src"));
        Files.writeString(root2.resolve("src/Svc2.java"),
                "import org.springframework.cache.annotation.Cacheable;\n" +
                "import org.springframework.cache.annotation.EnableCaching;\n" +
                "@EnableCaching\nclass Svc2 { @Cacheable(value=\"x\") public String read(){return \"x\";} }\n");
        Files.writeString(root2.resolve("application.properties"), "spring.cache.type=simple\n");
        CachingAnalyzer.CachingAnalysisResult r2 = new CachingAnalyzer().analyze(root2);
        assertTrue(r2.findings().stream().anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId())),
                "no ttl key should report MISSING_CACHE_TTL; " + r2.findings());
    }

    @Test
    void cacheConfigDetectionAndTtlFilePredicates(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Svc.java"),
                "import org.springframework.cache.annotation.Cacheable;\n" +
                "import org.springframework.cache.annotation.EnableCaching;\n" +
                "@EnableCaching\nclass Svc { @Cacheable(value=\"u\") public String read(){return \"x\";} }\n");
        // application.yml with spring.cache config should set hasCacheConfig via line 125-128 branch
        Files.writeString(root.resolve("application.yml"), "spring.cache.type=simple\n");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        assertTrue(r.hasCacheConfig(), "yml file containing spring.cache should be detected as cache config");

        // application.yaml variant
        Path root2 = root.resolve("yaml");
        Files.createDirectories(root2.resolve("src"));
        Files.writeString(root2.resolve("src/Svc.java"), Files.readString(src.resolve("Svc.java")));
        Files.writeString(root2.resolve("application.yaml"), "spring.cache.type=caffeine\n");
        CachingAnalyzer.CachingAnalysisResult r2 = new CachingAnalyzer().analyze(root2);
        assertTrue(r2.hasCacheConfig());

        // hasCacheTTLConfig should inspect only application.properties/yml/yaml names
        Path root3 = root.resolve("ttl-names");
        Files.createDirectories(root3.resolve("src"));
        Files.writeString(root3.resolve("src/Svc.java"), Files.readString(src.resolve("Svc.java")));
        Files.writeString(root3.resolve("application.yaml"), "spring.cache.type=simple\n");
        Files.writeString(root3.resolve("application.yml"), "spring.cache.type=simple\n");
        Files.writeString(root3.resolve("application.properties"), "spring.cache.type=simple\n");
        Files.writeString(root3.resolve("cache.properties"), "my.ttl.value=10\n"); // ignored by name filter
        CachingAnalyzer.CachingAnalysisResult r3 = new CachingAnalyzer().analyze(root3);
        assertTrue(r3.findings().stream().anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId())),
                "non-application config file should be ignored by hasCacheTTLConfig name filter; " + r3.findings());
    }

    @Test
    void booleanGuardBranchesAndTtlNoMatch(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        // @EnableCaching present -> the config-without-enable-caching predicate should be false on this file
        Files.writeString(src.resolve("Cfg.java"),
                "import org.springframework.context.annotation.Configuration;\n" +
                "import org.springframework.cache.annotation.EnableCaching;\n" +
                "@Configuration @EnableCaching class Cfg {}\n");
        // @Cacheable with side effect but on non-cacheable line? no; use a cacheable line without side-effect keyword
        Files.writeString(src.resolve("Svc.java"),
                "import org.springframework.cache.annotation.Cacheable;\n" +
                "class Svc {\n" +
                "  @Cacheable(value=\"users\")\n" +
                "  public String readUser(int id){ return \"x\"; }\n" +
                "}\n");
        // config files that look like app config names but have no TTL keys; include properties/yml/yaml
        Files.writeString(root.resolve("application.properties"), "spring.cache.type=simple\n");
        Files.writeString(root.resolve("application.yml"), "spring:\n  cache:\n    type: simple\n");
        Files.writeString(root.resolve("application.yaml"), "spring:\n  cache:\n    type: simple\n");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer().analyze(root);
        assertTrue(r.hasEnableCaching());
        assertTrue(r.cacheableMethodCount() >= 1);
        assertFalse(r.findings().stream().anyMatch(f -> "CACHEABLE_WITH_SIDE_EFFECTS".equals(f.ruleId())),
                "readUser should not be side effect; " + r.findings());
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_CACHE_TTL".equals(f.ruleId())),
                "no ttl/expiration/expire/cache-ttl keys should trigger MISSING_CACHE_TTL; " + r.findings());

        // no cache annotations at all -> missing @EnableCaching finding must not be added
        Path root2 = root.resolve("no-cache");
        Files.createDirectories(root2.resolve("src"));
        Files.writeString(root2.resolve("src/Plain.java"), "class Plain { void x(){} }\n");
        CachingAnalyzer.CachingAnalysisResult r2 = new CachingAnalyzer().analyze(root2);
        assertFalse(r2.hasEnableCaching());
        assertTrue(r2.findings().isEmpty(), "plain project should have no caching findings; " + r2.findings());
    }

    @Test
    void findingAndResultAccessors() {
        CachingAnalyzer.CachingFinding f = new CachingAnalyzer.CachingFinding("R", "Low", "fp", "d", "rec");
        assertEquals("R", f.ruleId());
        assertEquals("Low", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer.CachingAnalysisResult(
                java.util.List.of(f), 1, 1, 2, 1, 1, true, true);
        assertEquals(1, r.totalFindings());
        assertEquals(0, r.criticalCount());
        assertEquals(0, r.highCount());
        assertEquals(0, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(1, r.configClassCount());
        assertEquals(1, r.cachingEnabledClassCount());
        assertEquals(2, r.cacheableMethodCount());
        assertEquals(1, r.cacheEvictMethodCount());
        assertEquals(1, r.cachePutMethodCount());
        assertTrue(r.hasEnableCaching());
        assertTrue(r.hasCacheConfig());
        assertFalse(r.hasCritical());
        assertFalse(r.hasHigh());
        assertTrue(r.toSummary().contains("R"));
    }

    @Test
    void findingAndResultAccessorsFull() {
        CachingAnalyzer.CachingFinding crit = new CachingAnalyzer.CachingFinding("C","Critical","fp","d","rec");
        CachingAnalyzer.CachingFinding high = new CachingAnalyzer.CachingFinding("H","High","fp","d","rec");
        CachingAnalyzer.CachingFinding med = new CachingAnalyzer.CachingFinding("M","Medium","fp","d","rec");
        CachingAnalyzer.CachingAnalysisResult r = new CachingAnalyzer.CachingAnalysisResult(
                java.util.List.of(crit, high, med), 1,1,2,1,1,true,true);
        assertEquals(3, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(0, r.lowCount());
        assertTrue(r.hasCritical());
        assertTrue(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  Critical: 1"));
        assertTrue(s.contains("  High: 1"));
        assertTrue(s.contains("  Medium: 1"));
        CachingAnalyzer.CachingAnalysisResult empty = new CachingAnalyzer.CachingAnalysisResult(
                java.util.List.of(), 0,0,0,0,0,false,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
    }

}
