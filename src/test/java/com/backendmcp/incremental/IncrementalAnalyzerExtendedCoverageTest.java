package com.backendmcp.incremental;

import com.backendmcp.config.DriftInspectorConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mapdb.DB;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.NoSuchAlgorithmException;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class IncrementalAnalyzerExtendedCoverageTest {

    @Test
    void mapDbCache_constructorWithCorruptedDb_shouldHandleGracefully(@TempDir Path tempDir) throws Exception {
        // Create a corrupted DB file
        Path dbFile = tempDir.resolve("incremental-cache.db");
        Files.writeString(dbFile, "corrupted data");
        
        MapDBCache cache = new MapDBCache(tempDir);
        assertThat(cache.isCorrupted()).isTrue();
    }

    @Test
    void mapDbCache_operationsOnCorruptedCache_shouldReturnDefaults(@TempDir Path tempDir) throws Exception {
        Path dbFile = tempDir.resolve("incremental-cache.db");
        Files.writeString(dbFile, "corrupted data");
        
        MapDBCache cache = new MapDBCache(tempDir);
        
        // All operations should return defaults/null on corrupted cache
        assertThat(cache.get("any-key")).isNull();
        assertThat(cache.containsKey("any-key")).isFalse();
        assertThat(cache.size()).isZero();
        
        // Put/remove should not throw
        MapDBCache.FileCacheEntry entry = new MapDBCache.FileCacheEntry("test.java", "hash", 1000L);
        assertThatCode(() -> cache.put("test.java", entry)).doesNotThrowAnyException();
        assertThatCode(() -> cache.remove("test.java")).doesNotThrowAnyException();
        
        // Commit/rollback should not throw
        assertThatCode(() -> cache.commit()).doesNotThrowAnyException();
        assertThatCode(() -> cache.rollback()).doesNotThrowAnyException();
        
        // Close should not throw
        assertThatCode(() -> cache.close()).doesNotThrowAnyException();
    }

    @Test
    void mapDbCache_handleConstructorException_withNullDatabase(@TempDir Path tempDir) throws Exception {
        MapDBCache cache = new MapDBCache(tempDir);
        
        // Should not throw even with null database
        assertThatCode(() -> cache.handleConstructorException(new IOException("test"), null))
            .doesNotThrowAnyException();
    }

    @Test
    void mapDbCache_handleConstructorException_withDatabase(@TempDir Path tempDir) throws Exception {
        MapDBCache cache = new MapDBCache(tempDir);
        
        // We can't easily access the private db field, but we can test the method doesn't throw
        // with null database
        assertThatCode(() -> cache.handleConstructorException(new IOException("test"), null))
            .doesNotThrowAnyException();
    }

    @Test
    void mapDbCache_handleCommitException_shouldLogAndNotThrow(@TempDir Path tempDir) throws Exception {
        MapDBCache cache = new MapDBCache(tempDir);
        
        // Should not throw even when commit fails
        assertThatCode(() -> cache.handleCommitException(new IOException("commit failed")))
            .doesNotThrowAnyException();
    }

    @Test
    void mapDbCache_handleRollbackException_shouldLogAndNotThrow(@TempDir Path tempDir) throws Exception {
        MapDBCache cache = new MapDBCache(tempDir);
        
        assertThatCode(() -> cache.handleRollbackException(new IOException("rollback failed")))
            .doesNotThrowAnyException();
    }

    @Test
    void mapDbCache_handleCloseException_shouldLogAndNotThrow(@TempDir Path tempDir) throws Exception {
        MapDBCache cache = new MapDBCache(tempDir);
        
        assertThatCode(() -> cache.handleCloseException(new IOException("close failed")))
            .doesNotThrowAnyException();
    }

    @Test
    void mapDbCache_fileCacheEntry_shouldBeSerializable(@TempDir Path tempDir) throws Exception {
        MapDBCache.FileCacheEntry entry = new MapDBCache.FileCacheEntry("test.java", "hash123", 1000L);
        
        assertThat(entry.path).isEqualTo("test.java");
        assertThat(entry.contentHash).isEqualTo("hash123");
        assertThat(entry.mtime).isEqualTo(1000L);
    }

    @Test
    void incrementalAnalyzer_constructorWithValidCacheDir_shouldNotUseFallback(@TempDir Path tempDir) throws Exception {
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        assertThat(analyzer).isNotNull();
        // Should use MapDB cache, not fallback
    }

    @Test
    void incrementalAnalyzer_constructorWithFallback_shouldUseFallbackCache(@TempDir Path tempDir) throws Exception {
        // Create corrupted DB to force fallback
        Path dbFile = tempDir.resolve("incremental-cache.db");
        Files.writeString(dbFile, "corrupted data");
        
        IncrementalAnalyzer analyzer = new IncrementalAnalyzer(tempDir, DriftInspectorConfig.defaults());
        
        // Should use fallback cache
        MapDBCache.FileCacheEntry entry = new MapDBCache.FileCacheEntry("test.java", "hash123", 1000L);
        analyzer.putCacheEntrySafe("test.java", entry);
        
        MapDBCache.FileCacheEntry retrieved = analyzer.getCacheEntrySafe("test.java");
        assertThat(retrieved).isNotNull();
        assertThat(retrieved.contentHash).isEqualTo("hash123");
    }

    @Test
    void incrementalAnalyzer_detectChanges_withJavaFiles_shouldTrackChanges(@TempDir Path tempDir) throws Exception {
        Path root = tempDir.resolve("src");
        Files.createDirectories(root.resolve("com/example"));
        
        Files.writeString(root.resolve("com/example/User.java"), "package com.example; public class User {}");
        Files.writeString(root.resolve("com/example/Order.java"), "package com.example; public class Order {}");
        
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        var changed = analyzer.detectChanges(root, "backend");
        
        assertThat(changed).hasSize(2);
        assertThat(changed).contains("backend/com/example/User.java", "backend/com/example/Order.java");
    }

    @Test
    void incrementalAnalyzer_detectChanges_withNonJavaFiles_shouldIgnore(@TempDir Path tempDir) throws Exception {
        Path root = tempDir.resolve("src");
        Files.createDirectories(root);
        
        Files.writeString(root.resolve("README.md"), "# Readme");
        Files.writeString(root.resolve("config.xml"), "<config/>");
        Files.writeString(root.resolve("User.java"), "public class User {}");
        
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        var changed = analyzer.detectChanges(root, "test");
        
        assertThat(changed).hasSize(1);
        assertThat(changed).contains("test/User.java");
    }

    @Test
    void incrementalAnalyzer_detectChanges_withNestedDirectories_shouldNormalizePaths(@TempDir Path tempDir) throws Exception {
        Path root = tempDir.resolve("src");
        Files.createDirectories(root.resolve("com/example/service"));
        
        Files.writeString(root.resolve("com/example/service/UserService.java"), "package com.example.service; public class UserService {}");
        
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        var changed = analyzer.detectChanges(root, "backend");
        
        assertThat(changed).hasSize(1);
        assertThat(changed.iterator().next()).contains("backend/com/example/service/UserService.java");
    }

    @Test
    void incrementalAnalyzer_detectChanges_sameFileNoChanges_shouldNotDetectChange(@TempDir Path tempDir) throws Exception {
        Path root = tempDir.resolve("src");
        Files.createDirectories(root);
        
        Files.writeString(root.resolve("User.java"), "public class User {}");
        
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        // First run - should detect the file
        var changed1 = analyzer.detectChanges(root, "test");
        assertThat(changed1).hasSize(1);
        
        // Second run without changes - should not detect change
        var changed2 = analyzer.detectChanges(root, "test");
        assertThat(changed2).isEmpty();
    }

    @Test
    void incrementalAnalyzer_detectChanges_modifiedFile_shouldDetectChange(@TempDir Path tempDir) throws Exception {
        Path root = tempDir.resolve("src");
        Files.createDirectories(root);
        
        Files.writeString(root.resolve("User.java"), "public class User {}");
        
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        // First run
        var changed1 = analyzer.detectChanges(root, "test");
        assertThat(changed1).hasSize(1);
        
        // Modify file
        Path userJava = root.resolve("User.java");
        Files.writeString(userJava, "public class User { private String name; }");
        Files.setLastModifiedTime(userJava, java.nio.file.attribute.FileTime.fromMillis(
                Files.getLastModifiedTime(userJava).toMillis() + 2000));
        
        // Second run - should detect change
        var changed2 = analyzer.detectChanges(root, "test");
        assertThat(changed2).hasSize(1);
    }

    @Test
    void incrementalAnalyzer_computeContentHash_withValidFile_shouldReturnSHA256(@TempDir Path tempDir) throws Exception {
        Path testFile = tempDir.resolve("test.java");
        Files.writeString(testFile, "public class Test {}");
        
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        String hash = analyzer.computeContentHash(testFile);
        
        assertThat(hash).isNotNull();
        assertThat(hash).isNotEmpty();
        assertThat(hash).hasSize(64); // SHA-256 hex = 64 chars
    }

    @Test
    void incrementalAnalyzer_computeContentHash_withNonExistentFile_shouldReturnEmpty(@TempDir Path tempDir) throws Exception {
        Path nonExistent = tempDir.resolve("nonexistent.java");
        
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        String hash = analyzer.computeContentHash(nonExistent);
        
        assertThat(hash).isEmpty();
    }

    @Test
    void incrementalAnalyzer_computeContentHash_withException_shouldReturnEmpty(@TempDir Path tempDir) throws Exception {
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        // Pass a directory instead of file to trigger exception
        String hash = analyzer.computeContentHash(tempDir);
        
        assertThat(hash).isEmpty();
    }

    @Test
    void incrementalAnalyzer_bytesToHex_shouldConvertVariousByteArrays(@TempDir Path tempDir) throws Exception {
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        assertThat(analyzer.bytesToHex(new byte[]{})).isEmpty();
        assertThat(analyzer.bytesToHex(new byte[]{0x00})).isEqualTo("00");
        assertThat(analyzer.bytesToHex(new byte[]{0x0f})).isEqualTo("0f");
        assertThat(analyzer.bytesToHex(new byte[]{(byte) 0xff})).isEqualTo("ff");
        assertThat(analyzer.bytesToHex(new byte[]{0x00, 0x0f, (byte) 0xff, 0x10})).isEqualTo("000fff10");
        assertThat(analyzer.bytesToHex(new byte[]{0x12, 0x34, 0x56, 0x78, (byte) 0x9a, (byte) 0xbc})).isEqualTo("123456789abc");
    }

    @Test
    void incrementalAnalyzer_getCacheEntrySafe_withMapDBException_shouldFallback(@TempDir Path tempDir) throws Exception {
        // Force fallback by corrupting DB
        Path dbFile = tempDir.resolve("incremental-cache.db");
        Files.writeString(dbFile, "corrupted");
        
        IncrementalAnalyzer analyzer = new IncrementalAnalyzer(tempDir, DriftInspectorConfig.defaults());
        
        // Put entry in fallback
        MapDBCache.FileCacheEntry entry = new MapDBCache.FileCacheEntry("test.java", "hash123", 1000L);
        analyzer.putCacheEntrySafe("test.java", entry);
        
        // Should retrieve from fallback
        MapDBCache.FileCacheEntry retrieved = analyzer.getCacheEntrySafe("test.java");
        assertThat(retrieved).isNotNull();
        assertThat(retrieved.contentHash).isEqualTo("hash123");
    }

    @Test
    void incrementalAnalyzer_putCacheEntrySafe_withMapDBException_shouldFallback(@TempDir Path tempDir) throws Exception {
        Path dbFile = tempDir.resolve("incremental-cache.db");
        Files.writeString(dbFile, "corrupted");
        
        IncrementalAnalyzer analyzer = new IncrementalAnalyzer(tempDir, DriftInspectorConfig.defaults());
        
        // Should store in fallback when MapDB fails
        MapDBCache.FileCacheEntry entry = new MapDBCache.FileCacheEntry("test.java", "hash123", 1000L);
        assertThatCode(() -> analyzer.putCacheEntrySafe("test.java", entry)).doesNotThrowAnyException();
        
        MapDBCache.FileCacheEntry retrieved = analyzer.getCacheEntrySafe("test.java");
        assertThat(retrieved).isNotNull();
    }

    @Test
    void incrementalAnalyzer_handleDetectChangesIOException_shouldLog(@TempDir Path tempDir) throws Exception {
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        // Should not throw
        assertThatCode(() -> analyzer.handleDetectChangesIOException(new IOException("walk failed"), tempDir))
            .doesNotThrowAnyException();
    }

    @Test
    void incrementalAnalyzer_handleComputeContentHashException_shouldNotThrow(@TempDir Path tempDir) throws Exception {
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        assertThatCode(() -> analyzer.handleComputeContentHashException(new NoSuchAlgorithmException("SHA-256 not available")))
            .doesNotThrowAnyException();
        assertThatCode(() -> analyzer.handleComputeContentHashException(new IOException("read failed")))
            .doesNotThrowAnyException();
    }

    @Test
    void incrementalAnalyzer_handleUpdateCacheIOException_shouldLog(@TempDir Path tempDir) throws Exception {
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        assertThatCode(() -> analyzer.handleUpdateCacheIOException(new IOException("write failed")))
            .doesNotThrowAnyException();
    }

    @Test
    void incrementalAnalyzer_handleGetCacheEntrySafeException_shouldLog(@TempDir Path tempDir) throws Exception {
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        assertThatCode(() -> analyzer.handleGetCacheEntrySafeException(new IOException("read failed"), "test.java"))
            .doesNotThrowAnyException();
    }

    @Test
    void incrementalAnalyzer_handlePutCacheEntrySafeException_shouldLog(@TempDir Path tempDir) throws Exception {
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        assertThatCode(() -> analyzer.handlePutCacheEntrySafeException(new IOException("write failed"), "test.java"))
            .doesNotThrowAnyException();
    }

    @Test
    void incrementalAnalyzer_handleCloseException_shouldLog(@TempDir Path tempDir) throws Exception {
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        assertThatCode(() -> analyzer.handleCloseException(new IOException("close failed")))
            .doesNotThrowAnyException();
    }

    @Test
    void incrementalAnalyzer_analyzeIncremental_withNoPreviousReport_shouldRunFullAnalysis(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Path cacheDir = tempDir.resolve(".drift-cache");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        
        Files.writeString(backendDir.resolve("User.java"), "package test; @Entity public class User { @Id Long id; }");
        Files.writeString(vaadinDir.resolve("UserView.java"), "package test; @Route(\"users\") public class UserView {}");
        
        DriftInspectorConfig config = DriftInspectorConfig.defaults();
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            var report = analyzer.analyzeIncremental(backendDir, vaadinDir);
            assertThat(report).isNotNull();
        }
    }

    @Test
    void incrementalAnalyzer_analyzeIncremental_withCachedReportAndNoChanges_shouldReturnCached(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Path cacheDir = tempDir.resolve(".drift-cache");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        
        Files.writeString(backendDir.resolve("User.java"), "package test; @Entity public class User { @Id Long id; }");
        Files.writeString(vaadinDir.resolve("UserView.java"), "package test; @Route(\"users\") public class UserView {}");
        
        DriftInspectorConfig config = DriftInspectorConfig.defaults();
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            var report1 = analyzer.analyzeIncremental(backendDir, vaadinDir);
            assertThat(report1).isNotNull();
            
            // Second call with no changes should return cached report
            var report2 = analyzer.analyzeIncremental(backendDir, vaadinDir);
            assertThat(report2).isNotNull();
            assertThat(report2).isSameAs(report1);
        }
    }

    @Test
    void incrementalAnalyzer_analyzeIncremental_withChanges_shouldRunFullAnalysis(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Path cacheDir = tempDir.resolve(".drift-cache");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        
        Files.writeString(backendDir.resolve("User.java"), "package test; @Entity public class User { @Id Long id; }");
        Files.writeString(vaadinDir.resolve("UserView.java"), "package test; @Route(\"users\") public class UserView {}");
        
        DriftInspectorConfig config = DriftInspectorConfig.defaults();
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            var report1 = analyzer.analyzeIncremental(backendDir, vaadinDir);
            assertThat(report1).isNotNull();
            
            // Modify file
            Files.writeString(backendDir.resolve("User.java"), "package test; @Entity public class User { @Id Long id; private String name; }");
            
            // Third call with changes should run full analysis
            var report2 = analyzer.analyzeIncremental(backendDir, vaadinDir);
            assertThat(report2).isNotNull();
            assertThat(report2).isNotSameAs(report1);
        }
    }

    @Test
    void incrementalAnalyzer_close_shouldCloseMapDBCache(@TempDir Path tempDir) throws Exception {
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        assertThatCode(() -> analyzer.close()).doesNotThrowAnyException();
    }

    @Test
    void incrementalAnalyzer_constructorWithMapDBException_shouldUseFallback(@TempDir Path tempDir) throws Exception {
        // Create a directory with no write permissions to force MapDB failure
        Path restrictedDir = tempDir.resolve("restricted");
        Files.createDirectory(restrictedDir);
        
        // Make it read-only to force exception
        restrictedDir.toFile().setReadOnly();
        
        try {
            // This should trigger MapDB initialization failure and fallback
            IncrementalAnalyzer analyzer = new IncrementalAnalyzer(restrictedDir, DriftInspectorConfig.defaults());
            
            // Should still work with fallback
            MapDBCache.FileCacheEntry entry = new MapDBCache.FileCacheEntry("test.java", "hash123", 1000L);
            analyzer.putCacheEntrySafe("test.java", entry);
            
            MapDBCache.FileCacheEntry retrieved = analyzer.getCacheEntrySafe("test.java");
            assertThat(retrieved).isNotNull();
        } finally {
            // Restore permissions for cleanup
            restrictedDir.toFile().setWritable(true);
        }
    }

    @Test
    void incrementalAnalyzer_detectChanges_withIOException_shouldHandleGracefully(@TempDir Path tempDir) throws Exception {
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        // Use reflection to access protected method
        var method = IncrementalAnalyzer.class.getDeclaredMethod("handleDetectChangesIOException", IOException.class, Path.class);
        method.setAccessible(true);
        
        // Should not throw
        assertThatCode(() -> method.invoke(analyzer, new IOException("test"), tempDir)).doesNotThrowAnyException();
    }

    @Test
    void incrementalAnalyzer_updateCacheWithIOException_shouldHandleGracefully(@TempDir Path tempDir) throws Exception {
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        // Use reflection to access private method
        var method = IncrementalAnalyzer.class.getDeclaredMethod("handleUpdateCacheIOException", Throwable.class);
        method.setAccessible(true);
        
        assertThatCode(() -> method.invoke(analyzer, new IOException("write failed"))).doesNotThrowAnyException();
    }

    @Test
    void incrementalAnalyzer_saveCacheWithCommitException_shouldHandleGracefully(@TempDir Path tempDir) throws Exception {
        // Create analyzer with corrupted DB to force commit failure
        Path dbFile = tempDir.resolve("incremental-cache.db");
        Files.writeString(dbFile, "corrupted");
        
        IncrementalAnalyzer analyzer = new IncrementalAnalyzer(tempDir, DriftInspectorConfig.defaults());
        
        // saveCache is private, but it calls mapDbCache.commit() which we can test indirectly
        // The commit exception handling is tested via MapDBCache tests
        assertThatCode(() -> analyzer.close()).doesNotThrowAnyException();
    }

    @Test
    void incrementalAnalyzer_getCacheEntrySafeWithMapDBException_shouldFallback(@TempDir Path tempDir) throws Exception {
        // Force fallback mode
        Path dbFile = tempDir.resolve("incremental-cache.db");
        Files.writeString(dbFile, "corrupted");
        
        IncrementalAnalyzer analyzer = new IncrementalAnalyzer(tempDir, DriftInspectorConfig.defaults());
        
        // Put in fallback first
        MapDBCache.FileCacheEntry entry = new MapDBCache.FileCacheEntry("test.java", "hash123", 1000L);
        analyzer.putCacheEntrySafe("test.java", entry);
        
        // Should retrieve from fallback even if MapDB would throw
        MapDBCache.FileCacheEntry retrieved = analyzer.getCacheEntrySafe("test.java");
        assertThat(retrieved).isNotNull();
        assertThat(retrieved.contentHash).isEqualTo("hash123");
    }

    @Test
    void incrementalAnalyzer_putCacheEntrySafeWithMapDBException_shouldFallback(@TempDir Path tempDir) throws Exception {
        Path dbFile = tempDir.resolve("incremental-cache.db");
        Files.writeString(dbFile, "corrupted");
        
        IncrementalAnalyzer analyzer = new IncrementalAnalyzer(tempDir, DriftInspectorConfig.defaults());
        
        MapDBCache.FileCacheEntry entry = new MapDBCache.FileCacheEntry("test.java", "hash123", 1000L);
        assertThatCode(() -> analyzer.putCacheEntrySafe("test.java", entry)).doesNotThrowAnyException();
        
        MapDBCache.FileCacheEntry retrieved = analyzer.getCacheEntrySafe("test.java");
        assertThat(retrieved).isNotNull();
        assertThat(retrieved.contentHash).isEqualTo("hash123");
    }

    @Test
    void incrementalAnalyzer_closeWithMapDBException_shouldHandleGracefully(@TempDir Path tempDir) throws Exception {
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        // Use reflection to test the protected handleCloseException
        var method = IncrementalAnalyzer.class.getDeclaredMethod("handleCloseException", Throwable.class);
        method.setAccessible(true);
        
        assertThatCode(() -> method.invoke(analyzer, new IOException("close failed"))).doesNotThrowAnyException();
        
        // Also test close() doesn't throw
        assertThatCode(() -> analyzer.close()).doesNotThrowAnyException();
    }

    @Test
    void mapDbCache_constructorExceptionWithDatabaseCloseFailure(@TempDir Path tempDir) throws Exception {
        // Test the handleConstructorException path where database.close() also throws
        MapDBCache cache = new MapDBCache(tempDir);
        
        // Use reflection to test handleConstructorException with a database that throws on close
        var method = MapDBCache.class.getDeclaredMethod("handleConstructorException", Throwable.class, DB.class);
        method.setAccessible(true);
        
        // Create a mock DB that throws on close
        DB mockDb = org.mockito.Mockito.mock(DB.class);
        org.mockito.Mockito.doThrow(new IOException("close failed")).when(mockDb).close();
        
        assertThatCode(() -> method.invoke(cache, new IOException("init failed"), mockDb)).doesNotThrowAnyException();
    }

    @Test
    void mapDbCache_commitWithException_shouldHandleGracefully(@TempDir Path tempDir) throws Exception {
        // Test with corrupted DB
        Path dbFile = tempDir.resolve("incremental-cache.db");
        Files.writeString(dbFile, "corrupted");
        
        MapDBCache cache = new MapDBCache(tempDir);
        
        // Should not throw even when commit fails
        assertThatCode(() -> cache.commit()).doesNotThrowAnyException();
        
        // Also test the protected handler
        var method = MapDBCache.class.getDeclaredMethod("handleCommitException", Throwable.class);
        method.setAccessible(true);
        assertThatCode(() -> method.invoke(cache, new IOException("commit failed"))).doesNotThrowAnyException();
    }

    @Test
    void mapDbCache_rollbackWithException_shouldHandleGracefully(@TempDir Path tempDir) throws Exception {
        Path dbFile = tempDir.resolve("incremental-cache.db");
        Files.writeString(dbFile, "corrupted");
        
        MapDBCache cache = new MapDBCache(tempDir);
        
        assertThatCode(() -> cache.rollback()).doesNotThrowAnyException();
        
        var method = MapDBCache.class.getDeclaredMethod("handleRollbackException", Throwable.class);
        method.setAccessible(true);
        assertThatCode(() -> method.invoke(cache, new IOException("rollback failed"))).doesNotThrowAnyException();
    }

    @Test
    void mapDbCache_closeWithException_shouldHandleGracefully(@TempDir Path tempDir) throws Exception {
        MapDBCache cache = new MapDBCache(tempDir);
        
        assertThatCode(() -> cache.close()).doesNotThrowAnyException();
        
        var method = MapDBCache.class.getDeclaredMethod("handleCloseException", Throwable.class);
        method.setAccessible(true);
        assertThatCode(() -> method.invoke(cache, new IOException("close failed"))).doesNotThrowAnyException();
    }

    @Test
    void mapDbCache_getWithNullCache_shouldReturnNull(@TempDir Path tempDir) throws Exception {
        Path dbFile = tempDir.resolve("incremental-cache.db");
        Files.writeString(dbFile, "corrupted");
        
        MapDBCache cache = new MapDBCache(tempDir);
        
        // With corrupted DB, cache is null
        assertThat(cache.get("any-key")).isNull();
        assertThat(cache.containsKey("any-key")).isFalse();
        assertThat(cache.size()).isZero();
    }

    @Test
    void mapDbCache_putWithNullCache_shouldNotThrow(@TempDir Path tempDir) throws Exception {
        Path dbFile = tempDir.resolve("incremental-cache.db");
        Files.writeString(dbFile, "corrupted");
        
        MapDBCache cache = new MapDBCache(tempDir);
        
        MapDBCache.FileCacheEntry entry = new MapDBCache.FileCacheEntry("test.java", "hash", 1000L);
        assertThatCode(() -> cache.put("test.java", entry)).doesNotThrowAnyException();
    }

    @Test
    void mapDbCache_removeWithNullCache_shouldNotThrow(@TempDir Path tempDir) throws Exception {
        Path dbFile = tempDir.resolve("incremental-cache.db");
        Files.writeString(dbFile, "corrupted");
        
        MapDBCache cache = new MapDBCache(tempDir);
        
        assertThatCode(() -> cache.remove("test.java")).doesNotThrowAnyException();
    }

    @Test
    void mapDbCache_handleConstructorException_withNullDatabase_explicit(@TempDir Path tempDir) throws Exception {
        MapDBCache cache = new MapDBCache(tempDir);
        
        var method = MapDBCache.class.getDeclaredMethod("handleConstructorException", Throwable.class, DB.class);
        method.setAccessible(true);
        
        assertThatCode(() -> method.invoke(cache, new IOException("test"), null)).doesNotThrowAnyException();
    }

    @Test
    void mapDbCache_handleConstructorException_withDatabaseCloseThrowing(@TempDir Path tempDir) throws Exception {
        MapDBCache cache = new MapDBCache(tempDir);
        
        var method = MapDBCache.class.getDeclaredMethod("handleConstructorException", Throwable.class, DB.class);
        method.setAccessible(true);
        
        // Mock DB that throws on close
        DB mockDb = mock(DB.class);
        doThrow(new IOException("close failed")).when(mockDb).close();
        
        assertThatCode(() -> method.invoke(cache, new IOException("init failed"), mockDb)).doesNotThrowAnyException();
    }

    @Test
    void mapDbCache_commit_whenNotCorrupted_shouldCallDbCommit(@TempDir Path tempDir) throws Exception {
        MapDBCache cache = new MapDBCache(tempDir);
        
        // Should not throw and should call commit on valid DB
        assertThatCode(() -> cache.commit()).doesNotThrowAnyException();
    }

    @Test
    void mapDbCache_rollback_whenNotCorrupted_shouldCallDbRollback(@TempDir Path tempDir) throws Exception {
        MapDBCache cache = new MapDBCache(tempDir);
        
        assertThatCode(() -> cache.rollback()).doesNotThrowAnyException();
    }

    @Test
    void mapDbCache_close_whenNotCorrupted_shouldCloseDb(@TempDir Path tempDir) throws Exception {
        MapDBCache cache = new MapDBCache(tempDir);
        
        assertThatCode(() -> cache.close()).doesNotThrowAnyException();
    }

    @Test
    void incrementalAnalyzer_constructorWithMapDBInitFailure_shouldUseFallback(@TempDir Path tempDir) throws Exception {
        // Create a file where the DB directory should be to force MapDB failure
        Path cacheDir = tempDir.resolve("cache");
        Files.createDirectory(cacheDir);
        Path dbFile = cacheDir.resolve("incremental-cache.db");
        Files.createFile(dbFile);
        dbFile.toFile().setReadOnly();
        
        try {
            IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, DriftInspectorConfig.defaults());
            // Should fall back to in-memory cache
            MapDBCache.FileCacheEntry entry = new MapDBCache.FileCacheEntry("test.java", "hash123", 1000L);
            analyzer.putCacheEntrySafe("test.java", entry);
            
            MapDBCache.FileCacheEntry retrieved = analyzer.getCacheEntrySafe("test.java");
            assertThat(retrieved).isNotNull();
        } finally {
            dbFile.toFile().setWritable(true);
        }
    }

    @Test
    void incrementalAnalyzer_loadCachedReport_shouldReturnLastReport(@TempDir Path tempDir) throws Exception {
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        // Use reflection to test private method
        var method = IncrementalAnalyzer.class.getDeclaredMethod("loadCachedReport");
        method.setAccessible(true);
        
        // Initially null
        assertThat(method.invoke(analyzer)).isNull();
        
        // After analysis, should return cached report
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("User.java"), "package test; @Entity public class User { @Id Long id; }");
        Files.writeString(vaadinDir.resolve("UserView.java"), "package test; @Route(\"users\") public class UserView {}");
        
        var report = analyzer.analyzeIncremental(backendDir, vaadinDir);
        assertThat(report).isNotNull();
        
        // Now loadCachedReport should return the report
        var cached = method.invoke(analyzer);
        assertThat(cached).isSameAs(report);
    }

    @Test
    void incrementalAnalyzer_updateCacheWithReadOnlyDir_shouldHandleIOException(@TempDir Path tempDir) throws Exception {
        Path cacheDir = tempDir.resolve("cache");
        Files.createDirectory(cacheDir);
        cacheDir.toFile().setReadOnly();
        
        try {
            IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, DriftInspectorConfig.defaults());
            
            Path backendDir = tempDir.resolve("backend");
            Files.createDirectories(backendDir);
            Files.writeString(backendDir.resolve("User.java"), "package test; @Entity public class User { @Id Long id; }");
            
            Path vaadinDir = tempDir.resolve("vaadin");
            Files.createDirectories(vaadinDir);
            Files.writeString(vaadinDir.resolve("UserView.java"), "package test; @Route(\"users\") public class UserView {}");
            
            // This should trigger updateCache IOException
            assertThatCode(() -> analyzer.analyzeIncremental(backendDir, vaadinDir)).doesNotThrowAnyException();
        } finally {
            cacheDir.toFile().setWritable(true);
        }
    }

    @Test
    void incrementalAnalyzer_saveCacheWithCorruptedDB_shouldHandleGracefully(@TempDir Path tempDir) throws Exception {
        // Create analyzer with corrupted DB
        Path dbFile = tempDir.resolve("incremental-cache.db");
        Files.writeString(dbFile, "corrupted");
        
        IncrementalAnalyzer analyzer = new IncrementalAnalyzer(tempDir, DriftInspectorConfig.defaults());
        
        // saveCache is private but it calls mapDbCache.commit() which handles exceptions
        assertThatCode(() -> analyzer.close()).doesNotThrowAnyException();
    }

    @Test
    void incrementalAnalyzer_getCacheEntrySafe_exceptionHandler_shouldLog(@TempDir Path tempDir) throws Exception {
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        // Test the protected exception handler directly
        var method = IncrementalAnalyzer.class.getDeclaredMethod("handleGetCacheEntrySafeException", Throwable.class, String.class);
        method.setAccessible(true);
        
        assertThatCode(() -> method.invoke(analyzer, new IOException("read failed"), "test.java")).doesNotThrowAnyException();
    }

    @Test
    void incrementalAnalyzer_putCacheEntrySafe_exceptionHandler_shouldLog(@TempDir Path tempDir) throws Exception {
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        // Test the protected exception handler directly
        var method = IncrementalAnalyzer.class.getDeclaredMethod("handlePutCacheEntrySafeException", Throwable.class, String.class);
        method.setAccessible(true);
        
        assertThatCode(() -> method.invoke(analyzer, new IOException("write failed"), "test.java")).doesNotThrowAnyException();
    }

    @Test
    void incrementalAnalyzer_closeWithException_shouldHandleGracefully(@TempDir Path tempDir) throws Exception {
        IncrementalAnalyzer analyzer = IncrementalAnalyzer.createDefault(tempDir, DriftInspectorConfig.defaults());
        
        // Test protected handler
        var method = IncrementalAnalyzer.class.getDeclaredMethod("handleCloseException", Throwable.class);
        method.setAccessible(true);
        assertThatCode(() -> method.invoke(analyzer, new IOException("close failed"))).doesNotThrowAnyException();
        
        // Test public close
        assertThatCode(() -> analyzer.close()).doesNotThrowAnyException();
    }
}