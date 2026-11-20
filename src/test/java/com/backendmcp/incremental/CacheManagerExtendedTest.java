package com.backendmcp.incremental;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CacheManagerExtendedTest {

    @Test
    void statsOnEmptyDir_returnsStructure(@TempDir Path dir) {
        CacheManager.CacheStats stats = CacheManager.stats(dir);
        assertNotNull(stats);
        assertEquals(dir, stats.cacheDir);
        assertNotNull(stats.dbFile);
        assertNotNull(stats.cachedPaths);
        assertTrue(stats.entryCount >= 0);
        assertTrue(stats.dbSizeBytes >= 0);
        Map<String, Object> m = stats.toMap();
        assertNotNull(m.get("cacheDir"));
        assertNotNull(m.get("dbFile"));
        assertEquals(stats.entryCount, m.get("entryCount"));
    }

    @Test
    void clearOnDirWithCacheArtifacts_removesFiles(@TempDir Path dir) throws Exception {
        Path db = dir.resolve("incremental-cache.db");
        Path report = dir.resolve("report.cache");
        Files.writeString(db, "x");
        Files.writeString(report, "y");
        assertTrue(Files.exists(db));
        assertTrue(Files.exists(report));

        CacheManager.CacheClearResult result = CacheManager.clear(dir);
        assertNotNull(result);
        assertTrue(result.success, "errors=" + result.errors);
        assertNotNull(result.actions);
        assertNotNull(result.errors);
        assertTrue(result.errors.isEmpty());
        assertTrue(result.actions.stream().anyMatch(a -> a.contains("Deleted MapDB database file") || a.contains("No MapDB database file")));
        assertFalse(Files.exists(db));
        assertFalse(Files.exists(report));

        Map<String, Object> m = result.toMap();
        assertEquals(Boolean.TRUE, m.get("success"));
        assertNotNull(m.get("actions"));
        assertNotNull(m.get("errors"));
    }

    @Test
    void clearWhenNothingExists_succeeds(@TempDir Path dir) {
        CacheManager.CacheClearResult result = CacheManager.clear(dir);
        assertNotNull(result);
        assertNotNull(result.actions);
        assertNotNull(result.errors);
        assertTrue(result.actions.stream().anyMatch(a -> a.contains("No MapDB database file found")
                || a.contains("Deleted MapDB database file")
                || a.contains("Deleted report cache marker")));
        // success is true when no delete errors occurred
        assertEquals(result.errors.isEmpty(), result.success);
    }

    @Test
    void cacheStatsAndClearResultConstructorsAndMaps() {
        CacheManager.CacheStats s = new CacheManager.CacheStats(null, "f", false, false, 0, 0L, java.util.List.of());
        assertNull(s.cacheDir);
        assertNull(s.toMap().get("cacheDir"));
        CacheManager.CacheClearResult r = new CacheManager.CacheClearResult(false, java.util.List.of("a"), java.util.List.of("e"));
        assertFalse(r.success);
        assertEquals(java.util.List.of("a"), r.actions);
        assertEquals(java.util.List.of("e"), r.errors);
    }
}
