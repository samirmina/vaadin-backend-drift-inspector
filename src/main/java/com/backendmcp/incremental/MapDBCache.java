package com.backendmcp.incremental;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.mapdb.DB;
import org.mapdb.DBMaker;
import org.mapdb.Serializer;

import java.io.*;
import java.nio.file.Path;
import java.util.concurrent.ConcurrentMap;

public class MapDBCache implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(MapDBCache.class);

    private final DB db;
    private final ConcurrentMap<String, FileCacheEntry> cache;
    private final boolean corrupted;

    public MapDBCache(Path cacheDir) {
        Path resolvedCacheDir = resolveCacheDir(cacheDir);
        File dbFile = resolvedCacheDir.resolve("incremental-cache.db").toFile();
        resolvedCacheDir.toFile().mkdirs();

        this.corrupted = false;
        DB database = null;
        ConcurrentMap<String, FileCacheEntry> map = null;

        try {
            database = DBMaker.fileDB(dbFile)
                .fileMmapEnable()
                .fileMmapPreclearDisable()
                .closeOnJvmShutdown()
                .make();

            map = database.hashMap("file-cache")
                .keySerializer(Serializer.STRING)
                .valueSerializer(Serializer.JAVA)
                .createOrOpen();
        } catch (Throwable e) {
            handleConstructorException(e, database);
        }

        this.db = database;
        this.cache = map;
    }

    private static Path resolveCacheDir(Path cacheDir) {
        String override = System.getProperty("backendmcp.incrementalCacheDir");
        if (override == null || override.isBlank()) {
            override = System.getProperty("backendmcp.cacheDir");
        }
        if (override == null || override.isBlank()) {
            override = System.getenv("BACKENDMCP_INCREMENTAL_CACHE_DIR");
        }
        if (override == null || override.isBlank()) {
            override = System.getenv("BACKENDMCP_CACHE_DIR");
        }
        if (override == null || override.isBlank()) {
            return cacheDir;
        }
        Path normalized = cacheDir.toAbsolutePath().normalize();
        Path cwd = java.nio.file.Paths.get("").toAbsolutePath().normalize();
        boolean underCwd = normalized.startsWith(cwd);
        boolean defaultCache = normalized.toString().contains(java.io.File.separator + ".drift-cache")
                || normalized.toString().endsWith(".drift-cache");
        if (!underCwd || !defaultCache) {
            return cacheDir;
        }
        String safeDefault = normalized.toString()
                .replace(':', '_')
                .replace('\\', '_')
                .replace('/', '_');
        long pid = ProcessHandle.current().pid();
        String unique = java.util.UUID.randomUUID().toString();
        return Path.of(override).resolve("pid-" + pid).resolve(unique).resolve(safeDefault);
    }

    protected void handleConstructorException(Throwable e, DB database) {
        log.warn("MapDB database corrupted, will use fallback: {}", e.getMessage());
        if (database != null) {
            try { database.close(); } catch (Exception ignored) {
                handleCloseException(ignored);
            }
        }
    }

    protected void handleCloseException(Throwable ignored) {
        // Ignore close failures
    }

    public boolean isCorrupted() {
        return corrupted || db == null || cache == null;
    }

    public FileCacheEntry get(String key) {
        if (corrupted || cache == null) return null;
        return cache.get(key);
    }

    public void put(String key, FileCacheEntry entry) {
        if (corrupted || cache == null) return;
        cache.put(key, entry);
    }

    public void remove(String key) {
        if (corrupted || cache == null) return;
        cache.remove(key);
    }

    public boolean containsKey(String key) {
        if (corrupted || cache == null) return false;
        return cache.containsKey(key);
    }

    public int size() {
        if (corrupted || cache == null) return 0;
        return cache.size();
    }

    public void commit() {
        if (corrupted || db == null) return;
        try {
            db.commit();
        } catch (Throwable e) {
            handleCommitException(e);
        }
    }

    protected void handleCommitException(Throwable e) {
        log.warn("MapDB commit failed: {}", e.getMessage());
    }

    public void rollback() {
        if (corrupted || db == null) return;
        try {
            db.rollback();
        } catch (Throwable e) {
            handleRollbackException(e);
        }
    }

    protected void handleRollbackException(Throwable e) {
        log.warn("MapDB rollback failed: {}", e.getMessage());
    }

    @Override
    public void close() {
        if (db != null) {
            try {
                db.close();
            } catch (Throwable e) {
                handleCloseException(e);
            }
        }
    }

    public static class FileCacheEntry implements Serializable {
        private static final long serialVersionUID = 1L;

        public final String path;
        public final String contentHash;
        public final long mtime;

        public FileCacheEntry(String path, String contentHash, long mtime) {
            this.path = path;
            this.contentHash = contentHash;
            this.mtime = mtime;
        }
    }
}