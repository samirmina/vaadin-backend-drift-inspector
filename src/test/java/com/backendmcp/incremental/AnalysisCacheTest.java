package com.backendmcp.incremental;

import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AnalysisCacheTest {

    @Test
    void staticHashAndKeyHelpers(@TempDir Path root) throws Exception {
        Path f1 = root.resolve("A.java");
        Path f2 = root.resolve("B.kt");
        Files.writeString(f1, "class A {}");
        Files.writeString(f2, "class B");

        String h1 = AnalysisCache.computeFileHash(f1);
        String h2 = AnalysisCache.computeFileHash(f1);
        assertNotNull(h1);
        assertEquals(h1, h2);
        assertEquals(64, h1.length());
        String bad = AnalysisCache.computeFileHash(root.resolve("missing.java"));
        assertTrue(bad.startsWith("error:"));

        Map<String, String> hashes = AnalysisCache.computeProjectHashes(root, ".java", ".kt");
        assertEquals(2, hashes.size());
        assertTrue(hashes.keySet().stream().anyMatch(k -> k.endsWith("A.java")));
        assertTrue(hashes.keySet().stream().anyMatch(k -> k.endsWith("B.kt")));

        Map<String, String> modHashes = AnalysisCache.computeModuleHashes(root, ".java");
        assertEquals(1, modHashes.size());

        Map<String, String> fileHashes = new LinkedHashMap<>();
        fileHashes.put("b", "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb");
        fileHashes.put("a", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
        String k = AnalysisCache.createCacheKey("an", root, fileHashes);
        assertTrue(k.contains("an|"));
        assertTrue(k.contains(root.toAbsolutePath().normalize().toString()));

        String mk = AnalysisCache.createModuleCacheKey("an", "m1", root, fileHashes);
        assertTrue(mk.contains("module:m1|"));

        String ck = AnalysisCache.createCrossModuleCacheKey("an", "a", "b", root, root.resolve("x"), fileHashes, Map.of("c","cccccccccccccccccccccccccccccccc"));
        assertTrue(ck.contains("cross:a:b|"));

        Files.writeString(root.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>p</artifactId></project>");
        TargetProject tp = TargetProject.discover(root).orElseThrow();
        String tk = AnalysisCache.createTargetProjectCacheKey("an", tp, fileHashes);
        assertNotNull(tk);
        assertFalse(tk.isBlank());
    }

    @Test
    void cacheCrudStatsAndClears(@TempDir Path root) throws Exception {
        Path cacheDir = root.resolve(".analysis-cache");
        try (AnalysisCache cache = new AnalysisCache(cacheDir)) {
            Map<String, String> hashes = Map.of("f", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
            String key = "k1";
            assertNull(cache.get(key, hashes, String.class));
            cache.put(key, hashes, "value");
            assertEquals("value", cache.get(key, hashes, String.class));
            assertNull(cache.get(key, Map.of("f", "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"), String.class));
            AnalysisCache.CacheStats stats = cache.stats();
            assertNotNull(stats.cacheDir);
            assertTrue(stats.entryCount >= 1);

            cache.remove(key);
            assertNull(cache.get(key, hashes, String.class));

            cache.put("module:m1|x", hashes, "v1");
            cache.put("cross:m1:other|x", hashes, "v2");
            cache.put("other|x", hashes, "v3");
            AnalysisCache.ModuleCacheStats ms = cache.moduleStats("m1");
            assertEquals("m1", ms.moduleName);
            assertNotNull(ms.cacheDir);
            assertTrue(ms.moduleEntries >= 1);
            assertTrue(ms.crossModuleEntries >= 1);

            cache.clearModule("m1");
            cache.clearCrossModule("m1");
            cache.clear();

            cache.close();
        }

        try (AnalysisCache def = AnalysisCache.createDefault(root)) {
            assertNotNull(def.stats());
        }
        try (AnalysisCache mod = AnalysisCache.createModuleCache(root, "modx")) {
            mod.put("k", Map.of(), "v");
            assertEquals("v", mod.get("k", Map.of(), String.class));
        }
    }

    @Test
    void cacheEntryAndStatsRecords() {
        AnalysisCache.CacheEntry e = new AnalysisCache.CacheEntry(Map.of("a", "b"), "res", 123L);
        assertNotNull(e);
        AnalysisCache.CacheStats s = new AnalysisCache.CacheStats(2, false, "/tmp");
        assertEquals(2, s.entryCount);
        assertFalse(s.corrupted);
        assertEquals("/tmp", s.cacheDir);
        AnalysisCache.ModuleCacheStats m = new AnalysisCache.ModuleCacheStats("m", 1, 2, "/c");
        assertEquals("m", m.moduleName);
        assertEquals(1, m.moduleEntries);
        assertEquals(2, m.crossModuleEntries);
        assertEquals("/c", m.cacheDir);
    }
}
