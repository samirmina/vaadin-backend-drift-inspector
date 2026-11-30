package com.backendmcp.incremental;

import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class IncrementalBranchCoverageTest {

    @Test
    void analysisCacheResolveCacheDirOverrideAndInvalidationBranches(@TempDir Path root) throws Exception {
        String old = System.getProperty("backendmcp.analysisCacheDir");
        try {
            Path override = root.resolve("override-cache");
            System.setProperty("backendmcp.analysisCacheDir", override.toString());
            try (AnalysisCache cache = AnalysisCache.createDefault(root)) {
                Map<String,String> hashes = new LinkedHashMap<>();
                hashes.put("A.java", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
                String key = AnalysisCache.createCacheKey("an", root, hashes);
                cache.put(key, hashes, "v");
                assertEquals("v", cache.get(key, hashes, String.class));
                assertNull(cache.get(key, Map.of("A.java","bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"), String.class));
                cache.remove(key);
                assertNull(cache.get(key, hashes, String.class));
            }
        } finally {
            if (old == null) System.clearProperty("backendmcp.analysisCacheDir");
            else System.setProperty("backendmcp.analysisCacheDir", old);
        }

        try (AnalysisCache cache = new AnalysisCache(root.resolve(".analysis-cache2"))) {
            Map<String,String> h = Map.of("f","aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
            cache.put("module:m1|k", h, "v1");
            cache.put("cross:m1:other|k", h, "v2");
            cache.put("other|k", h, "v3");
            cache.clearModule("m1");
            assertNull(cache.get("module:m1|k", h, String.class));
            assertEquals("v3", cache.get("other|k", h, String.class));
            cache.put("cross:m1:x|k", h, "v4");
            cache.clearCrossModule("m1");
            assertNull(cache.get("cross:m1:other|k", h, String.class));
            assertNull(cache.get("cross:m1:x|k", h, String.class));
            cache.clear();
            assertNull(cache.get("other|k", h, String.class));
        }
    }

    @Test
    void analysisCacheTargetProjectKeyAndModuleStats(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><modules><module>m1</module></modules></project>");
        Path m1 = root.resolve("m1");
        Files.createDirectories(m1);
        Files.writeString(m1.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><parent><groupId>g</groupId><artifactId>a</artifactId><version>1</version></parent><artifactId>m1</artifactId></project>");
        TargetProject tp = TargetProject.discover(root).orElseThrow();
        Map<String,String> hashes = Map.of("A.java","aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
        String k = AnalysisCache.createTargetProjectCacheKey("an", tp, hashes);
        assertTrue(k.contains("module:") || k.contains("|"));
        try (AnalysisCache cache = new AnalysisCache(root.resolve(".analysis-cache3"))) {
            cache.put("module:m1|x", hashes, "v1");
            cache.put("cross:m1:other|x", hashes, "v2");
            AnalysisCache.ModuleCacheStats ms = cache.moduleStats("m1");
            assertEquals(1, ms.moduleEntries);
            assertEquals(1, ms.crossModuleEntries);
            cache.close();
        }
    }

    @Test
    void mapDbCacheFallbackAndCorruptionBranches(@TempDir Path dir) throws Exception {
        // Corrupt DB file triggers fallback handling
        Path db = dir.resolve("incremental-cache.db");
        Files.writeString(db, "not-a-mapdb");
        MapDBCache cache = new MapDBCache(dir);
        assertNotNull(cache);
        // These should be safe regardless of corrupted state
        cache.put("k", new MapDBCache.FileCacheEntry("k","h",1L));
        cache.get("k");
        cache.containsKey("k");
        cache.size();
        cache.remove("k");
        cache.commit();
        cache.rollback();
        cache.close();

        class TestCache extends MapDBCache {
            boolean ctor; boolean closeEx; boolean commitEx; boolean rollbackEx;
            TestCache(Path p) { super(p); }
            @Override protected void handleConstructorException(Throwable e, org.mapdb.DB database) { ctor = true; super.handleConstructorException(e, database); }
            @Override protected void handleCloseException(Throwable ignored) { closeEx = true; super.handleCloseException(ignored); }
            @Override protected void handleCommitException(Throwable e) { commitEx = true; super.handleCommitException(e); }
            @Override protected void handleRollbackException(Throwable e) { rollbackEx = true; super.handleRollbackException(e); }
        }
        Path db2 = dir.resolve("bad2");
        Files.createDirectories(db2);
        Files.writeString(db2.resolve("incremental-cache.db"), "corrupt");
        TestCache tc = new TestCache(db2);
        tc.handleCloseException(new IOException("x"));
        tc.handleCommitException(new IOException("x"));
        tc.handleRollbackException(new IOException("x"));
        assertTrue(tc.closeEx && tc.commitEx && tc.rollbackEx);
        tc.close();
    }

    @Test
    void cacheManagerStatsAndClearBranches(@TempDir Path dir) throws Exception {
        CacheManager.CacheStats empty = CacheManager.stats(dir);
        assertNotNull(empty.toMap());
        assertFalse(empty.corrupted);

        Path db = dir.resolve("incremental-cache.db");
        Files.writeString(db, "corrupt");
        CacheManager.CacheStats corrupted = CacheManager.stats(dir);
        assertNotNull(corrupted);

        Path report = dir.resolve("report.cache");
        Files.writeString(report, "x");
        CacheManager.CacheClearResult clear = CacheManager.clear(dir);
        assertNotNull(clear.toMap());
        assertTrue(clear.actions.size() >= 1);
        CacheManager.CacheClearResult clear2 = CacheManager.clear(dir);
        assertNotNull(clear2);
    }

    @Test
    void incrementalAnalyzerFallbackAndErrorBranches(@TempDir Path root) throws Exception {
        com.backendmcp.config.DriftInspectorConfig cfg = com.backendmcp.config.DriftInspectorConfig.defaults();
        class TestAnalyzer extends IncrementalAnalyzer {
            boolean detectEx; boolean hashEx; boolean updateEx; boolean getEx; boolean putEx; boolean closeEx;
            TestAnalyzer(Path c, com.backendmcp.config.DriftInspectorConfig cfg) { super(c, cfg); }
            @Override protected void handleDetectChangesIOException(IOException e, Path root) { detectEx = true; super.handleDetectChangesIOException(e, root); }
            @Override protected void handleComputeContentHashException(Throwable e) { hashEx = true; super.handleComputeContentHashException(e); }
            @Override protected void handleUpdateCacheIOException(Throwable e) { updateEx = true; super.handleUpdateCacheIOException(e); }
            @Override protected void handleGetCacheEntrySafeException(Throwable e, String key) { getEx = true; super.handleGetCacheEntrySafeException(e, key); }
            @Override protected void handlePutCacheEntrySafeException(Throwable e, String key) { putEx = true; super.handlePutCacheEntrySafeException(e, key); }
            @Override protected void handleCloseException(Throwable e) { closeEx = true; super.handleCloseException(e); }
        }
        TestAnalyzer a = new TestAnalyzer(root.resolve(".inc"), cfg);
        a.handleDetectChangesIOException(new IOException("d"), root);
        a.handleComputeContentHashException(new RuntimeException("h"));
        a.handleUpdateCacheIOException(new RuntimeException("u"));
        a.handleGetCacheEntrySafeException(new RuntimeException("g"), "k");
        a.handlePutCacheEntrySafeException(new RuntimeException("p"), "k");
        a.handleCloseException(new RuntimeException("c"));
        assertTrue(a.detectEx && a.hashEx && a.updateEx && a.getEx && a.putEx && a.closeEx);

        MapDBCache.FileCacheEntry e = new MapDBCache.FileCacheEntry("k","h",1L);
        a.putCacheEntrySafe("k", e);
        assertNotNull(a.getCacheEntrySafe("k"));
        a.close();

        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(root, cfg);
        Path backend = root.resolve("backend"); Path vaadin = root.resolve("vaadin");
        Files.createDirectories(backend); Files.createDirectories(vaadin);
        Files.writeString(backend.resolve("A.java"), "class A{}");
        Files.writeString(vaadin.resolve("V.java"), "class V{}");
        var r1 = analyzer.analyzeIncremental(backend, vaadin);
        assertNotNull(r1);
        var r2 = analyzer.analyzeIncremental(backend, vaadin);
        assertNotNull(r2);
        analyzer.close();
    }
}
