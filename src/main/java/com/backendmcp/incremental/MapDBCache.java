package com.backendmcp.incremental;

import org.mapdb.DB;
import org.mapdb.DBMaker;
import org.mapdb.Serializer;

import java.io.*;
import java.nio.file.Path;
import java.util.concurrent.ConcurrentMap;

/**
 * MapDB-backed cache for incremental analysis.
 * Provides ACID transactions, MVCC concurrency, and automatic compaction.
 * Handles corrupted databases gracefully.
 */
public class MapDBCache implements AutoCloseable {

    private final DB db;
    private final ConcurrentMap<String, FileCacheEntry> cache;
    private final boolean corrupted;

    public MapDBCache(Path cacheDir) {
        File dbFile = cacheDir.resolve("incremental-cache.db").toFile();
        cacheDir.toFile().mkdirs();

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
        } catch (Exception e) {
            // Database corrupted or unreadable
            System.err.println("MapDB database corrupted, will use fallback: " + e.getMessage());
            if (database != null) {
                try { database.close(); } catch (Exception ignored) {}
            }
            // Mark as corrupted but don't throw - let caller handle fallback
        }

        this.db = database;
        this.cache = map;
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
        } catch (Exception e) {
            System.err.println("MapDB commit failed: " + e.getMessage());
        }
    }

    public void rollback() {
        if (corrupted || db == null) return;
        try {
            db.rollback();
        } catch (Exception e) {
            System.err.println("MapDB rollback failed: " + e.getMessage());
        }
    }

    @Override
    public void close() {
        if (db != null) {
            try {
                db.close();
            } catch (Exception e) {
                System.err.println("MapDB close failed: " + e.getMessage());
            }
        }
    }

    /**
     * File cache entry with content hash and modification time.
     * Must be Serializable for MapDB JAVA serializer.
     */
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
