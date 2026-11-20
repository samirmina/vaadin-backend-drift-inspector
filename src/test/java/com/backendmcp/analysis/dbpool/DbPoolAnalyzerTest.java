package com.backendmcp.analysis.dbpool;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DbPoolAnalyzerTest {

    @Test
    void emptyProject_producesResult(@TempDir Path root) {
        DbPoolAnalyzer analyzer = new DbPoolAnalyzer();
        DbPoolAnalyzer.DbPoolAnalysisResult r = analyzer.analyze(root);
        assertNotNull(r);
        assertEquals(0, r.datasourceConfigFileCount());
        assertEquals(0, r.hikariConfigClassCount());
        assertFalse(r.hasHikariConfig());
        assertFalse(r.hasDatasourceConfig());
        assertNotNull(r.findings());
        assertNotNull(r.toSummary());
        assertTrue(r.toSummary().contains("Database Connection Pool"));
    }

    @Test
    void detectsHikariDatasourceAndMissingSettings(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"),
                "<project><dependencies><dependency><artifactId>HikariCP</artifactId></dependency></dependencies></project>");
        Path res = root.resolve("src/main/resources");
        Files.createDirectories(res);
        Files.writeString(res.resolve("application.properties"),
                "spring.datasource.url=jdbc:h2:mem:test\nspring.datasource.username=sa\n");
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"),
                "import com.zaxxer.hikari.HikariConfig; public class Cfg { HikariConfig c; }");

        DbPoolAnalyzer analyzer = new DbPoolAnalyzer();
        DbPoolAnalyzer.DbPoolAnalysisResult r = analyzer.analyze(root);

        assertTrue(r.hasHikariConfig());
        assertTrue(r.hasDatasourceConfig());
        assertTrue(r.datasourceConfigFileCount() >= 1);
        assertTrue(r.hikariConfigClassCount() >= 1);
        assertFalse(r.hasMaxPoolSize());
        assertFalse(r.hasConnectionTimeout());
        assertFalse(r.hasLeakDetection());
        assertFalse(r.hasValidationQuery());
        assertFalse(r.hasIdleTimeout());
        assertTrue(r.totalFindings() >= 1);
        String summary = r.toSummary();
        assertTrue(summary.contains("Has HikariCP dependency"));
        for (DbPoolAnalyzer.DbPoolFinding f : r.findings()) {
            assertNotNull(f.ruleId());
            assertNotNull(f.severity());
            assertNotNull(f.filePath());
            assertNotNull(f.description());
            assertNotNull(f.recommendation());
        }
    }

    @Test
    void detectsConfiguredPoolOptions(@TempDir Path root) throws Exception {
        Path res = root.resolve("src/main/resources");
        Files.createDirectories(res);
        Files.writeString(res.resolve("application.properties"), String.join("\n",
                "spring.datasource.url=jdbc:h2:mem:test",
                "spring.datasource.hikari.maximum-pool-size=10",
                "spring.datasource.hikari.maximumPoolSize=10",
                "spring.datasource.hikari.connection-timeout=30000",
                "spring.datasource.hikari.connectionTimeout=30000",
                "spring.datasource.hikari.leak-detection-threshold=2000",
                "spring.datasource.hikari.leakDetectionThreshold=2000",
                "spring.datasource.hikari.validation-query=SELECT 1",
                "spring.datasource.hikari.validationQuery=SELECT 1",
                "spring.datasource.hikari.idle-timeout=600000",
                "spring.datasource.hikari.idleTimeout=600000"));

        DbPoolAnalyzer analyzer = new DbPoolAnalyzer();
        DbPoolAnalyzer.DbPoolAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.hasDatasourceConfig());
        assertTrue(r.datasourceConfigFileCount() >= 1);
        assertTrue(r.hasMaxPoolSize());
        assertTrue(r.hasConnectionTimeout());
        assertTrue(r.hasLeakDetection());
        assertTrue(r.hasValidationQuery());
        assertTrue(r.hasIdleTimeout());
        assertNotNull(r.toSummary());
        assertTrue(r.toSummary().contains("Has datasource config"));
    }

    @Test
    void findingAndCountersAccessible() {
        DbPoolAnalyzer.DbPoolFinding f =
                new DbPoolAnalyzer.DbPoolFinding("R", "Critical", "f", "d", "rec");
        assertEquals("R", f.ruleId());
        assertEquals("Critical", f.severity());
        assertEquals("f", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        DbPoolAnalyzer.DbPoolAnalysisResult r =
                new DbPoolAnalyzer.DbPoolAnalysisResult(java.util.List.of(f), 1,2,true,true,true,false,true,false,true);
        assertEquals(1, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(0, r.highCount());
        assertEquals(1, r.datasourceConfigFileCount());
        assertEquals(2, r.hikariConfigClassCount());
        assertTrue(r.hasHikariConfig());
        assertTrue(r.hasDatasourceConfig());
        assertTrue(r.hasMaxPoolSize());
        assertFalse(r.hasConnectionTimeout());
        assertTrue(r.hasLeakDetection());
        assertFalse(r.hasValidationQuery());
        assertTrue(r.hasIdleTimeout());
        assertTrue(r.hasCritical());
        assertFalse(r.hasHigh());
        assertNotNull(r.toSummary());
    }
}
