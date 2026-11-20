package com.backendmcp.analysis.db;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DbMigrationAnalyzerTest {

    @Test
    void emptyProject_producesResult(@TempDir Path root) {
        DbMigrationAnalyzer analyzer = new DbMigrationAnalyzer();
        DbMigrationAnalyzer.DbMigrationAnalysisResult r = analyzer.analyze(root);
        assertNotNull(r);
        assertEquals(0, r.flywayScriptCount());
        assertEquals(0, r.liquibaseChangelogCount());
        assertEquals(0, r.uniqueVersionCount());
        assertFalse(r.hasBaseline());
        assertFalse(r.hasFlywayConfig());
        assertFalse(r.hasLiquibaseConfig());
        assertNotNull(r.findings());
        assertNotNull(r.toSummary());
        assertTrue(r.toSummary().contains("Database Migration"));
    }

    @Test
    void detectsFlywayScriptsDuplicateAndConfigFindings(@TempDir Path root) throws Exception {
        Path mig = root.resolve("src/main/resources/db/migration");
        Files.createDirectories(mig);
        Files.writeString(mig.resolve("V1__init.sql"), "create table a(id int);");
        Files.writeString(mig.resolve("V2__add.sql"), "alter table a add column b int;");
        Files.writeString(mig.resolve("V2__dup.sql"), "select 1;");
        Files.writeString(mig.resolve("R__view.sql"), "create view v as select 1;");

        Path props = root.resolve("src/main/resources");
        Files.createDirectories(props);
        Files.writeString(props.resolve("application.properties"), "spring.flyway.enabled=true\n");

        DbMigrationAnalyzer analyzer = new DbMigrationAnalyzer();
        DbMigrationAnalyzer.DbMigrationAnalysisResult r = analyzer.analyze(root);

        assertTrue(r.flywayScriptCount() >= 3);
        assertTrue(r.uniqueVersionCount() >= 2);
        assertTrue(r.hasBaseline());
        assertTrue(r.hasFlywayConfig());
        assertFalse(r.hasLiquibaseConfig());
        assertTrue(r.totalFindings() >= 1); // duplicate version
        assertTrue(r.highCount() >= 1 || r.totalFindings() > 0);
        String summary = r.toSummary();
        assertTrue(summary.contains("Flyway scripts"));
        for (DbMigrationAnalyzer.MigrationFinding f : r.findings()) {
            assertNotNull(f.ruleId());
            assertNotNull(f.severity());
            assertNotNull(f.filePath());
            assertNotNull(f.description());
            assertNotNull(f.recommendation());
        }
    }

    @Test
    void detectsLiquibaseConfigWithoutChangelogsAndMigrationsWithoutConfig(@TempDir Path root) throws Exception {
        Path props = root.resolve("src/main/resources");
        Files.createDirectories(props);
        Files.writeString(props.resolve("application.yml"), "spring:\n  liquibase:\n    enabled: true\n");

        DbMigrationAnalyzer analyzer = new DbMigrationAnalyzer();
        DbMigrationAnalyzer.DbMigrationAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.hasLiquibaseConfig());
        assertFalse(r.hasFlywayConfig());
        assertTrue(r.totalFindings() >= 1);

        // separate scenario: scripts without config
        Path mig = root.resolve("db/migration");
        Files.createDirectories(mig);
        Files.writeString(mig.resolve("V1__init.sql"), "select 1;");
        Path root2 = Files.createTempDirectory("dbmig2");
        Path mig2 = root2.resolve("src/main/resources/db/migration");
        Files.createDirectories(mig2);
        Files.writeString(mig2.resolve("V1__init.sql"), "select 1;");
        DbMigrationAnalyzer.DbMigrationAnalysisResult r2 = analyzer.analyze(root2);
        assertTrue(r2.flywayScriptCount() >= 1);
        assertTrue(r2.totalFindings() >= 1);
        assertNotNull(r2.toSummary());
    }

    @Test
    void findingAndCountersAccessible() {
        DbMigrationAnalyzer.MigrationFinding f =
                new DbMigrationAnalyzer.MigrationFinding("R", "High", "f", "d", "rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("f", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        DbMigrationAnalyzer.DbMigrationAnalysisResult r =
                new DbMigrationAnalyzer.DbMigrationAnalysisResult(java.util.List.of(f), 1,2,3,true,true,false);
        assertEquals(1, r.totalFindings());
        assertEquals(0, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.flywayScriptCount());
        assertEquals(2, r.liquibaseChangelogCount());
        assertEquals(3, r.uniqueVersionCount());
        assertTrue(r.hasBaseline());
        assertTrue(r.hasFlywayConfig());
        assertFalse(r.hasLiquibaseConfig());
        assertFalse(r.hasCritical());
        assertTrue(r.hasHigh());
        assertNotNull(r.toSummary());
    }
}
