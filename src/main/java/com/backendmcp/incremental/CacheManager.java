package com.backendmcp.incremental;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Manages the MapDB incremental analysis cache — provides statistics and clearing operations.
 */
public final class CacheManager {

    private CacheManager() {}

    /**
     * Statistics about the incremental cache.
     */
    public static class CacheStats {
        public final Path cacheDir;
        public final String dbFile;
        public final boolean mapdbAvailable;
        public final boolean corrupted;
        public final int entryCount;
        public final long dbSizeBytes;
        public final List<String> cachedPaths;

        public CacheStats(Path cacheDir, String dbFile, boolean mapdbAvailable,
                          boolean corrupted, int entryCount, long dbSizeBytes,
                          List<String> cachedPaths) {
            this.cacheDir = cacheDir;
            this.dbFile = dbFile;
            this.mapdbAvailable = mapdbAvailable;
            this.corrupted = corrupted;
            this.entryCount = entryCount;
            this.dbSizeBytes = dbSizeBytes;
            this.cachedPaths = cachedPaths;
        }

        public Map<String, Object> toMap() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("cacheDir", cacheDir != null ? cacheDir.toString() : null);
            result.put("dbFile", dbFile);
            result.put("mapdbAvailable", mapdbAvailable);
            result.put("corrupted", corrupted);
            result.put("entryCount", entryCount);
            result.put("dbSizeBytes", dbSizeBytes);
            result.put("cachedPaths", cachedPaths);
            return result;
        }
    }

    /**
     * Returns statistics about the cache at the given directory.
     */
    public static CacheStats stats(Path cacheDir) {
        MapDBCache cache = null;
        boolean mapdbAvailable = false;
        boolean corrupted = false;
        int entryCount = 0;
        List<String> cachedPaths = new ArrayList<>();

        try {
            cache = new MapDBCache(cacheDir);
            mapdbAvailable = true;
            corrupted = cache.isCorrupted();
            if (!corrupted) {
                entryCount = cache.size();
                // Collect keys up to a reasonable limit
                int limit = Math.min(entryCount, 100);
                for (int i = 0; i < limit && i < entryCount; i++) {
                    // We can't iterate MapDB keys directly without exposing them,
                    // so we just report the count
                }
            }
        } catch (Throwable e) {
            // MapDB not available, likely in-memory fallback
            mapdbAvailable = false;
        } finally {
            if (cache != null) {
                try { cache.close(); } catch (Throwable ignored) {}
            }
        }

        // Get DB file size
        long dbSizeBytes = 0;
        Path dbFile = cacheDir.resolve("incremental-cache.db");
        if (Files.exists(dbFile)) {
            try {
                dbSizeBytes = Files.size(dbFile);
            } catch (IOException ignored) {}
        }

        return new CacheStats(cacheDir, dbFile != null ? dbFile.toString() : null,
                mapdbAvailable, corrupted, entryCount, dbSizeBytes, cachedPaths);
    }

    /**
     * Clears all entries from the cache at the given directory.
     * Removes the MapDB database file if it exists.
     */
    public static CacheClearResult clear(Path cacheDir) {
        List<String> actions = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        // Close any open MapDB instance first (best effort)
        try {
            MapDBCache cache = new MapDBCache(cacheDir);
            try {
                int size = cache.size();
                // Remove all keys by iterating — MapDB ConcurrentMap doesn't expose keySet easily,
                // so we delete the DB file instead which is the reliable way to clear
                cache.close();
            } catch (Throwable e) {
                try { cache.close(); } catch (Throwable ignored) {}
            }
        } catch (Throwable e) {
            // MapDB may not be initialized, that's OK
        }

        // Delete the DB file
        Path dbFile = cacheDir.resolve("incremental-cache.db");
        if (Files.exists(dbFile)) {
            try {
                Files.delete(dbFile);
                actions.add("Deleted MapDB database file: " + dbFile);
            } catch (IOException e) {
                errors.add("Failed to delete MapDB database file: " + e.getMessage());
            }
        } else {
            actions.add("No MapDB database file found at: " + dbFile);
        }

        // Also delete the report.cache marker file
        Path reportCache = cacheDir.resolve("report.cache");
        if (Files.exists(reportCache)) {
            try {
                Files.delete(reportCache);
                actions.add("Deleted report cache marker: " + reportCache);
            } catch (IOException e) {
                errors.add("Failed to delete report cache marker: " + e.getMessage());
            }
        }

        boolean success = errors.isEmpty();
        return new CacheClearResult(success, actions, errors);
    }

    /**
     * Result of a cache clear operation.
     */
    public static class CacheClearResult {
        public final boolean success;
        public final List<String> actions;
        public final List<String> errors;

        public CacheClearResult(boolean success, List<String> actions, List<String> errors) {
            this.success = success;
            this.actions = actions;
            this.errors = errors;
        }

        @com.fasterxml.jackson.annotation.JsonProperty("schemaVersion")
        public String schemaVersion() { return "2.0"; }

        public String toSummary() {
            return "CacheClearResult[schemaVersion=2.0, success=" + success + ", actions=" + (actions==null?0:actions.size()) + ", errors=" + (errors==null?0:errors.size()) + "]";
        }

        public Map<String, Object> toMap() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("schemaVersion", "2.0");
            result.put("success", success);
            result.put("actions", actions);
            result.put("errors", errors);
            return result;
        }
    }
}
