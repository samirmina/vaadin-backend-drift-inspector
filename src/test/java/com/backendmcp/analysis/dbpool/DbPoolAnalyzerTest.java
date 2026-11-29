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

    @Test
    void analyzeNoFilesNoFindings(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/main/java/com/example"));
        Files.writeString(root.resolve("src/main/java/com/example/Plain.java"), "package com.example; class Plain {}");
        Files.writeString(root.resolve("notes.txt"), "ignore");
        Files.createDirectories(root.resolve("dir.java"));
        DbPoolAnalyzer analyzer = new DbPoolAnalyzer();
        DbPoolAnalyzer.DbPoolAnalysisResult r = analyzer.analyze(root);
        assertFalse(r.hasHikariConfig());
        assertFalse(r.hasDatasourceConfig());
        assertEquals(0, r.datasourceConfigFileCount());
        assertEquals(0, r.hikariConfigClassCount());
        assertTrue(r.findings().isEmpty());
    }

    @Test
    void analyzeHikariDepWithoutDatasourceConfig(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project><dependencies><dependency>com.zaxxer:HikariCP</dependency></dependencies></project>");
        DbPoolAnalyzer analyzer = new DbPoolAnalyzer();
        DbPoolAnalyzer.DbPoolAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.hasHikariConfig());
        assertFalse(r.hasDatasourceConfig());
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_DATASOURCE_CONFIG".equals(f.ruleId()) && "High".equals(f.severity())));
        assertTrue(r.findings().stream().noneMatch(f -> "MISSING_MAX_POOL_SIZE".equals(f.ruleId())));
        assertTrue(r.findings().stream().noneMatch(f -> "MISSING_CONNECTION_TIMEOUT".equals(f.ruleId())));
        assertTrue(r.findings().stream().noneMatch(f -> "MISSING_LEAK_DETECTION".equals(f.ruleId())));
        assertTrue(r.findings().stream().noneMatch(f -> "MISSING_VALIDATION_QUERY".equals(f.ruleId())));
        assertTrue(r.findings().stream().noneMatch(f -> "MISSING_IDLE_TIMEOUT".equals(f.ruleId())));
    }

    @Test
    void analyzeDatasourceConfigMissingAllPoolOptions(@TempDir Path root) throws Exception {
        Path res = root.resolve("src/main/resources");
        Files.createDirectories(res);
        Files.writeString(res.resolve("application.properties"), "spring.datasource.url=jdbc:h2:mem:test\n");
        DbPoolAnalyzer analyzer = new DbPoolAnalyzer();
        DbPoolAnalyzer.DbPoolAnalysisResult r = analyzer.analyze(root);
        assertFalse(r.hasHikariConfig());
        assertTrue(r.hasDatasourceConfig());
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_MAX_POOL_SIZE".equals(f.ruleId()) && "Medium".equals(f.severity())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_CONNECTION_TIMEOUT".equals(f.ruleId()) && "Medium".equals(f.severity())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_LEAK_DETECTION".equals(f.ruleId()) && "Low".equals(f.severity())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_VALIDATION_QUERY".equals(f.ruleId()) && "Low".equals(f.severity())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_IDLE_TIMEOUT".equals(f.ruleId()) && "Low".equals(f.severity())));
        assertTrue(r.findings().stream().noneMatch(f -> "MISSING_DATASOURCE_CONFIG".equals(f.ruleId())));
    }

    @Test
    void nonConfigJavaFilesAreIgnored(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("application.properties"), "spring.datasource.url=jdbc:h2:mem:x\nspring.datasource.hikari.maximum-pool-size=5\n");
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("README.txt"), "hikari");
        DbPoolAnalyzer.DbPoolAnalysisResult r = new DbPoolAnalyzer().analyze(root);
        assertFalse(r.findings().stream().anyMatch(f -> f.filePath().endsWith("README.txt")));
    }

    @Test
    void datasourceWithoutPoolSettingsReportsMissing(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("application.properties"), "spring.datasource.url=jdbc:h2:mem:x\n");
        DbPoolAnalyzer.DbPoolAnalysisResult r = new DbPoolAnalyzer().analyze(root);
        assertTrue(r.hasDatasourceConfig());
        assertFalse(r.hasMaxPoolSize());
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_MAX_POOL_SIZE".equals(f.ruleId())));
    }

    @Test
    void findingAndResultAccessors() {
        DbPoolAnalyzer.DbPoolFinding f = new DbPoolAnalyzer.DbPoolFinding("R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        DbPoolAnalyzer.DbPoolFinding crit = new DbPoolAnalyzer.DbPoolFinding("C","Critical","fp","d","rec");
        DbPoolAnalyzer.DbPoolFinding med = new DbPoolAnalyzer.DbPoolFinding("M","Medium","fp","d","rec");
        DbPoolAnalyzer.DbPoolFinding low = new DbPoolAnalyzer.DbPoolFinding("L","Low","fp","d","rec");
        DbPoolAnalyzer.DbPoolAnalysisResult r = new DbPoolAnalyzer.DbPoolAnalysisResult(
                java.util.List.of(f, crit, med, low), 1,2,true,true,true,true,true,true,true);
        assertEquals(4, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(1, r.datasourceConfigFileCount());
        assertEquals(2, r.hikariConfigClassCount());
        assertTrue(r.hasHikariConfig());
        assertTrue(r.hasDatasourceConfig());
        assertTrue(r.hasMaxPoolSize());
        assertTrue(r.hasConnectionTimeout());
        assertTrue(r.hasLeakDetection());
        assertTrue(r.hasValidationQuery());
        assertTrue(r.hasIdleTimeout());
        assertTrue(r.hasCritical());
        assertTrue(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  Critical: 1"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Low: 1"));
        DbPoolAnalyzer.DbPoolAnalysisResult empty = new DbPoolAnalyzer.DbPoolAnalysisResult(
                java.util.List.of(), 0,0,false,false,false,false,false,false,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
    }
}
