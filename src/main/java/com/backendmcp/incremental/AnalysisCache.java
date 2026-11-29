package com.backendmcp.incremental;

import com.backendmcp.platform.TargetProject;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.mapdb.DB;
import org.mapdb.DBMaker;
import org.mapdb.Serializer;

import java.io.IOException;
import java.io.Serializable;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.FileVisitResult;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.stream.Collectors;

/**
 * Generic incremental analysis cache using MapDB.
 * Can be used by any analyzer to cache results keyed by project path + file hashes.
 * Supports module-scoped caching for multi-module projects.
 */
public class AnalysisCache implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(AnalysisCache.class);

    private final DB db;
    private final ConcurrentMap<String, CacheEntry> cache;
    private final Path cacheDir;
    private final boolean corrupted;

    public AnalysisCache(Path cacheDir) {
        this.cacheDir = cacheDir;
        try {
            Files.createDirectories(cacheDir);
        } catch (IOException ignored) {
            // Best-effort; MapDB/file fallback logic below handles unusable dirs.
        }
        Path dbFile = cacheDir.resolve("analysis-cache.db");

        boolean corrupted = false;
        DB database = null;
        ConcurrentMap<String, CacheEntry> map = null;

        try {
            database = DBMaker.fileDB(dbFile.toFile())
                    .fileMmapEnable()
                    .fileMmapPreclearDisable()
                    .closeOnJvmShutdown()
                    .make();

            map = database.hashMap("analysis-cache")
                    .keySerializer(Serializer.STRING)
                    .valueSerializer(Serializer.JAVA)
                    .createOrOpen();
        } catch (Throwable e) {
            log.warn("MapDB initialization failed, using in-memory fallback: {}", e.getMessage());
            database = null;
            map = new ConcurrentHashMap<>();
        }

        this.db = database;
        this.cache = map;
        this.corrupted = database == null;
    }

    public static AnalysisCache createDefault(Path projectRoot) {
        return new AnalysisCache(resolveCacheDir(projectRoot.resolve(".analysis-cache")));
    }

    /**
     * Create a module-scoped cache for a specific module within a multi-module project.
     * Uses a subdirectory under the main cache directory.
     */
    public static AnalysisCache createModuleCache(Path projectRoot, String moduleName) {
        Path moduleCacheDir = projectRoot.resolve(".analysis-cache").resolve(moduleName);
        return new AnalysisCache(resolveCacheDir(moduleCacheDir));
    }

    private static Path resolveCacheDir(Path defaultCacheDir) {
        String override = System.getProperty("backendmcp.analysisCacheDir");
        if (override == null || override.isBlank()) {
            override = System.getProperty("backendmcp.cacheDir");
        }
        if (override == null || override.isBlank()) {
            override = System.getenv("BACKENDMCP_ANALYSIS_CACHE_DIR");
        }
        if (override == null || override.isBlank()) {
            override = System.getenv("BACKENDMCP_CACHE_DIR");
        }
        if (override == null || override.isBlank()) {
            return defaultCacheDir;
        }
        Path normalized = defaultCacheDir.toAbsolutePath().normalize();
        Path cwd = Paths.get("").toAbsolutePath().normalize();
        boolean underCwd = normalized.startsWith(cwd);
        boolean defaultCache = normalized.toString().contains(java.io.File.separator + ".analysis-cache")
                || normalized.toString().endsWith(".analysis-cache");
        if (!underCwd || !defaultCache) {
            return defaultCacheDir;
        }
        String safeDefault = normalized.toString()
                .replace(':', '_')
                .replace('\\', '_')
                .replace('/', '_');
        long pid = ProcessHandle.current().pid();
        String unique = java.util.UUID.randomUUID().toString();
        return Paths.get(override).resolve("pid-" + pid).resolve(unique).resolve(safeDefault);
    }

    /**
     * Compute a content hash for a file.
     */
    public static String computeFileHash(Path file) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = Files.readAllBytes(file);
            md.update(bytes);
            byte[] digest = md.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (IOException | java.security.NoSuchAlgorithmException e) {
            return "error:" + e.getMessage();
        }
    }

    /**
     * Compute a hash for all relevant source files in a project.
     * Returns a map of relative file paths to their hashes.
     */
    public static Map<String, String> computeProjectHashes(Path projectRoot, String... extensions) {
        Set<String> extSet = new HashSet<>(Arrays.asList(extensions));
        Map<String, String> hashes = new LinkedHashMap<>();

        try {
            Files.walkFileTree(projectRoot, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    String fileName = file.getFileName().toString();
                    for (String ext : extensions) {
                        if (fileName.endsWith(ext)) {
                            Path relative = projectRoot.relativize(file);
                            hashes.put(relative.toString(), computeFileHash(file));
                            break;
                        }
                    }
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            // Return partial hashes
        }
        return hashes;
    }

    /**
     * Compute a hash for all relevant source files in a specific module.
     * Only walks files within the module directory.
     */
    public static Map<String, String> computeModuleHashes(Path moduleRoot, String... extensions) {
        return computeProjectHashes(moduleRoot, extensions);
    }

    /**
     * Create a cache key from project path and file hashes.
     */
    public static String createCacheKey(String analyzerName, Path projectRoot, Map<String, String> fileHashes) {
        StringBuilder sb = new StringBuilder();
        sb.append(analyzerName).append("|");
        sb.append(projectRoot.toAbsolutePath().normalize()).append("|");
        // Sort hashes for consistent key
        List<String> sorted = new ArrayList<>(fileHashes.values());
        Collections.sort(sorted);
        for (String hash : sorted) {
            sb.append(hash.substring(0, 16)).append(":");
        }
        return sb.toString();
    }

    /**
     * Create a module-scoped cache key.
     * Includes module name in the key for isolation.
     */
    public static String createModuleCacheKey(String analyzerName, String moduleName, Path moduleRoot, Map<String, String> fileHashes) {
        StringBuilder sb = new StringBuilder();
        sb.append(analyzerName).append("|");
        sb.append("module:").append(moduleName).append("|");
        sb.append(moduleRoot.toAbsolutePath().normalize()).append("|");
        List<String> sorted = new ArrayList<>(fileHashes.values());
        Collections.sort(sorted);
        for (String hash : sorted) {
            sb.append(hash.substring(0, 16)).append(":");
        }
        return sb.toString();
    }

    /**
     * Create a cache key for cross-module analysis (e.g., backend module A vs Vaadin module B).
     */
    public static String createCrossModuleCacheKey(String analyzerName, String moduleA, String moduleB, Path rootA, Path rootB, Map<String, String> hashesA, Map<String, String> hashesB) {
        StringBuilder sb = new StringBuilder();
        sb.append(analyzerName).append("|");
        sb.append("cross:").append(moduleA).append(":").append(moduleB).append("|");
        sb.append(rootA.toAbsolutePath().normalize()).append("|");
        sb.append(rootB.toAbsolutePath().normalize()).append("|");
        
        List<String> allHashes = new ArrayList<>(hashesA.values());
        allHashes.addAll(hashesB.values());
        Collections.sort(allHashes);
        for (String hash : allHashes) {
            sb.append(hash.substring(0, 16)).append(":");
        }
        return sb.toString();
    }

    /**
     * Create a cache key using TargetProject for multi-module awareness.
     */
    public static String createTargetProjectCacheKey(String analyzerName, TargetProject project, Map<String, String> fileHashes) {
        if (project.subModules().isEmpty()) {
            // Single module project
            return createCacheKey(analyzerName, project.root(), fileHashes);
        } else {
            // Multi-module project - use module-scoped key
            return createModuleCacheKey(analyzerName, project.name(), project.root(), fileHashes);
        }
    }

    /**
     * Get cached result if available and valid.
     * @param key Cache key
     * @param fileHashes Current file hashes for validation
     * @return Cached result or null if not found/stale
     */
    public <T> T get(String key, Map<String, String> fileHashes, Class<T> resultType) {
        if (corrupted || cache == null) return null;
        
        CacheEntry entry = cache.get(key);
        if (entry == null) return null;

        // Validate file hashes match
        if (!entry.fileHashes.equals(fileHashes)) {
            return null; // Files changed, cache invalid
        }

        @SuppressWarnings("unchecked")
        T result = (T) entry.result;
        return result;
    }

    /**
     * Store result in cache.
     */
    public void put(String key, Map<String, String> fileHashes, Object result) {
        if (corrupted || cache == null) return;
        
        CacheEntry entry = new CacheEntry(fileHashes, result, System.currentTimeMillis());
        cache.put(key, entry);
    }

    /**
     * Remove specific cache entry.
     */
    public void remove(String key) {
        if (corrupted || cache == null) return;
        cache.remove(key);
    }

    /**
     * Clear all cache entries.
     */
    public void clear() {
        if (corrupted || cache == null) return;
        cache.clear();
    }

    /**
     * Clear all cache entries for a specific module.
     */
    public void clearModule(String moduleName) {
        if (corrupted || cache == null) return;
        cache.entrySet().removeIf(entry -> entry.getKey().contains("module:" + moduleName + "|") || 
                                         entry.getKey().contains("cross:" + moduleName + ":") ||
                                         entry.getKey().contains("cross:" + moduleName + "|"));
    }

    /**
     * Clear all cross-module cache entries involving a specific module.
     */
    public void clearCrossModule(String moduleName) {
        if (corrupted || cache == null) return;
        cache.entrySet().removeIf(entry -> entry.getKey().contains("cross:" + moduleName + ":") ||
                                         entry.getKey().contains("cross:" + moduleName + "|"));
    }

    /**
     * Get cache statistics.
     */
    public CacheStats stats() {
        return new CacheStats(
            cache != null ? cache.size() : 0,
            corrupted,
            cacheDir.toString()
        );
    }

    /**
     * Get cache statistics for a specific module.
     */
    public ModuleCacheStats moduleStats(String moduleName) {
        if (corrupted || cache == null) {
            return new ModuleCacheStats(moduleName, 0, 0, cacheDir.toString());
        }
        
        int moduleEntries = 0;
        int crossEntries = 0;
        long totalSize = 0;
        
        for (Map.Entry<String, CacheEntry> entry : cache.entrySet()) {
            if (entry.getKey().contains("module:" + moduleName + "|")) {
                moduleEntries++;
                totalSize += entry.getValue().toString().length();
            } else if (entry.getKey().contains("cross:" + moduleName + ":") || 
                       entry.getKey().contains("cross:" + moduleName + "|")) {
                crossEntries++;
                totalSize += entry.getValue().toString().length();
            }
        }
        
        return new ModuleCacheStats(moduleName, moduleEntries, crossEntries, cacheDir.toString());
    }

    @Override
    public void close() {
        if (db != null) {
            try {
                db.close();
            } catch (Exception e) {
                log.warn("Error closing AnalysisCache: {}", e.getMessage());
            }
        }
    }

    public static class CacheEntry implements Serializable {
        private final Map<String, String> fileHashes;
        private final Object result;
        private final long timestamp;

        public CacheEntry(Map<String, String> fileHashes, Object result, long timestamp) {
            this.fileHashes = new HashMap<>(fileHashes);
            this.result = result;
            this.timestamp = timestamp;
        }
    }

    public static class CacheStats {
        public final int entryCount;
        public final boolean corrupted;
        public final String cacheDir;

        public CacheStats(int entryCount, boolean corrupted, String cacheDir) {
            this.entryCount = entryCount;
            this.corrupted = corrupted;
            this.cacheDir = cacheDir;
        }
    }

    public static class ModuleCacheStats {
        public final String moduleName;
        public final int moduleEntries;
        public final int crossModuleEntries;
        public final String cacheDir;

        public ModuleCacheStats(String moduleName, int moduleEntries, int crossModuleEntries, String cacheDir) {
            this.moduleName = moduleName;
            this.moduleEntries = moduleEntries;
            this.crossModuleEntries = crossModuleEntries;
            this.cacheDir = cacheDir;
        }
    }
}