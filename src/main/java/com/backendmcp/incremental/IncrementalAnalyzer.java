package com.backendmcp.incremental;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.drift.DriftDetector;
import com.backendmcp.model.DriftReport;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Incremental analysis with MapDB-backed file-hash caching.
 * Detects changes via SHA-256 content hash + mtime.
 * Gracefully handles MapDB corruption by falling back to in-memory cache.
 */
public class IncrementalAnalyzer implements AutoCloseable {

    private final MapDBCache mapDbCache;
    private final DriftInspectorConfig config;
    private final Path cacheDir;

    // In-memory fallback for when MapDB is unavailable or corrupted
    private final Map<String, MapDBCache.FileCacheEntry> fallbackCache = new ConcurrentHashMap<>();
    private final boolean useFallback;

    // Store last report for no-changes case
    private volatile DriftReport lastReport;

    public IncrementalAnalyzer(Path cacheDir, DriftInspectorConfig config) {
        this.cacheDir = cacheDir;
        this.config = config;
        MapDBCache dbCache = null;
        boolean fallback = false;
        try {
            dbCache = new MapDBCache(cacheDir);
        } catch (Exception e) {
            System.err.println("MapDB initialization failed, using in-memory fallback: " + e.getMessage());
            dbCache = null;
            fallback = true;
        }
        this.mapDbCache = dbCache;
        this.useFallback = fallback;
    }

    public static IncrementalAnalyzer createDefault(Path projectRoot, DriftInspectorConfig config) {
        Path cacheDir = projectRoot.resolve(".drift-cache");
        return new IncrementalAnalyzer(cacheDir, config);
    }

    public DriftReport analyzeIncremental(Path backendRoot, Path vaadinRoot) {
        Set<String> changedBackendFiles = detectChanges(backendRoot, "backend");
        Set<String> changedVaadinFiles = detectChanges(vaadinRoot, "vaadin");

        boolean hasChanges = !changedBackendFiles.isEmpty() || !changedVaadinFiles.isEmpty();

        if (!hasChanges && lastReport != null) {
            System.out.println("No changes detected, returning cached report");
            return lastReport;
        }

        System.out.println("Changes detected - backend: " + changedBackendFiles.size() + 
            ", vaadin: " + changedVaadinFiles.size());

        DriftDetector detector = new DriftDetector(config);
        DriftReport report = detector.detect(backendRoot, vaadinRoot);
        this.lastReport = report;

        updateCache(backendRoot, vaadinRoot, report);
        saveCache();

        return report;
    }

    private Set<String> detectChanges(Path root, String prefix) {
        Set<String> changed = new HashSet<>();
        if (!Files.exists(root)) return changed;

        try {
            Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (file.toString().endsWith(".java")) {
                        String relPath = prefix + "/" + root.relativize(file).toString().replace("\\", "/");
                        String contentHash = computeContentHash(file);
                        long mtime = attrs.lastModifiedTime().toMillis();

                        MapDBCache.FileCacheEntry entry = getCacheEntrySafe(relPath);
                        if (entry == null || entry.mtime != mtime || !entry.contentHash.equals(contentHash)) {
                            changed.add(relPath);
                            putCacheEntrySafe(relPath, new MapDBCache.FileCacheEntry(relPath, contentHash, mtime));
                        }
                    }
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            System.err.println("Error walking " + root + ": " + e.getMessage());
        }
        return changed;
    }

    private String computeContentHash(Path file) {
        try {
            byte[] content = Files.readAllBytes(file);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(content);
            return bytesToHex(hash);
        } catch (Exception e) {
            return "";
        }
    }

    private String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    private boolean hasValidFullCache() {
        return lastReport != null;
    }

    private DriftReport loadCachedReport() {
        return lastReport;
    }

    private void updateCache(Path backendRoot, Path vaadinRoot, DriftReport report) {
        try {
            Path reportCache = cacheDir.resolve("report.cache");
            Files.writeString(reportCache, "cached");
        } catch (IOException e) {
            System.err.println("Failed to cache report: " + e.getMessage());
        }
    }

    private void saveCache() {
        if (mapDbCache != null) {
            try {
                mapDbCache.commit();
            } catch (Exception e) {
                System.err.println("MapDB commit failed: " + e.getMessage());
            }
        }
    }

    // Safe cache access with corruption handling
    private MapDBCache.FileCacheEntry getCacheEntrySafe(String key) {
        if (useFallback || mapDbCache == null || mapDbCache.isCorrupted()) {
            return fallbackCache.get(key);
        }
        try {
            return mapDbCache.get(key);
        } catch (Exception e) {
            System.err.println("MapDB read failed, switching to fallback: " + e.getMessage());
            return fallbackCache.get(key);
        }
    }

    private void putCacheEntrySafe(String key, MapDBCache.FileCacheEntry entry) {
        if (useFallback || mapDbCache == null || mapDbCache.isCorrupted()) {
            fallbackCache.put(key, entry);
        } else {
            try {
                mapDbCache.put(key, entry);
            } catch (Exception e) {
                System.err.println("MapDB write failed, switching to fallback: " + e.getMessage());
                fallbackCache.put(key, entry);
            }
        }
    }

    @Override
    public void close() {
        if (mapDbCache != null) {
            try {
                mapDbCache.close();
            } catch (Exception e) {
                System.err.println("MapDB close failed: " + e.getMessage());
            }
        }
    }
}
