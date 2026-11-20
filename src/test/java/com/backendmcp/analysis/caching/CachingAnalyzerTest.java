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
        CachingAnalyzer analyzer = new CachingAnalyzer();
        CachingAnalyzer.CachingAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.cacheableMethodCount() >= 1);
        assertTrue(r.cacheEvictMethodCount() >= 1);
        assertTrue(r.cachePutMethodCount() >= 1);
        assertFalse(r.hasEnableCaching());
        assertTrue(r.totalFindings() >= 1);
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_ENABLE_CACHING".equals(f.ruleId())
                || "CACHEABLE_WITHOUT_NAMES".equals(f.ruleId())
                || "CACHEABLE_WITH_SIDE_EFFECTS".equals(f.ruleId())));
        assertTrue(r.toSummary().contains("Total findings"));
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
}
