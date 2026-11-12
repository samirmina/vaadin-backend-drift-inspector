package com.backendmcp.incremental;

import org.mapdb.DB;
import org.mapdb.DBMaker;
import org.mapdb.Serializer;

import java.io.*;
import java.nio.file.Path;
import java.util.concurrent.ConcurrentMap;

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
        } catch (Throwable e) {
            handleConstructorException(e, database);
        }

        this.db = database;
        this.cache = map;
    }

    protected void handleConstructorException(Throwable e, DB database) {
        System.err.println("MapDB database corrupted, will use fallback: " + e.getMessage());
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
        System.err.println("MapDB commit failed: " + e.getMessage());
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
        System.err.println("MapDB rollback failed: " + e.getMessage());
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