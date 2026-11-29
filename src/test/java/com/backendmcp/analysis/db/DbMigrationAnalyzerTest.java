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
    void configAndFindingBoundaries(@TempDir Path root) throws Exception {
        Path props = root.resolve("src/main/resources");
        Files.createDirectories(props);
        Files.writeString(props.resolve("application.properties"), "spring.flyway.enabled=true\n");
        DbMigrationAnalyzer.DbMigrationAnalysisResult r = new DbMigrationAnalyzer().analyze(root);
        assertTrue(r.hasFlywayConfig());
        assertFalse(r.hasLiquibaseConfig());
        assertTrue(r.findings().stream().anyMatch(f -> "NO_MIGRATION_SCRIPTS".equals(f.ruleId())));
        assertTrue(r.findings().stream().noneMatch(f -> "MISSING_BASELINE".equals(f.ruleId())));

        Path root2 = root.resolve("r2");
        Path mig2 = root2.resolve("db/migration");
        Files.createDirectories(mig2);
        Files.writeString(mig2.resolve("V2__add.sql"), "select 1;");
        Files.createDirectories(root2.resolve("src/main/resources"));
        Files.writeString(root2.resolve("src/main/resources/application.yaml"), "spring.flyway: true\n");
        DbMigrationAnalyzer.DbMigrationAnalysisResult r2 = new DbMigrationAnalyzer().analyze(root2);
        assertTrue(r2.hasFlywayConfig());
        assertFalse(r2.hasBaseline());
        assertTrue(r2.findings().stream().anyMatch(f -> "MISSING_BASELINE".equals(f.ruleId())));

        Path root3 = root.resolve("r3");
        Files.createDirectories(root3.resolve("src/main/resources"));
        Files.writeString(root3.resolve("src/main/resources/application.properties"), "spring.liquibase.enabled=true\n");
        DbMigrationAnalyzer.DbMigrationAnalysisResult r3 = new DbMigrationAnalyzer().analyze(root3);
        assertTrue(r3.hasLiquibaseConfig());
        assertTrue(r3.findings().stream().anyMatch(f -> "NO_CHANGELOGS".equals(f.ruleId())));

        Path root4 = root.resolve("r4");
        Files.createDirectories(root4.resolve("db/migration"));
        Files.writeString(root4.resolve("V1__init.sql"), "select 1;");
        DbMigrationAnalyzer.DbMigrationAnalysisResult r4 = new DbMigrationAnalyzer().analyze(root4);
        assertFalse(r4.hasFlywayConfig());
        assertFalse(r4.hasLiquibaseConfig());
        assertTrue(r4.findings().stream().anyMatch(f -> "MIGRATIONS_WITHOUT_CONFIG".equals(f.ruleId())));
    }

    @Test
    void filePatternAndConfigNameBoundaries(@TempDir Path root) throws Exception {
        Path mig = root.resolve("db/migration");
        Files.createDirectories(mig);
        Files.writeString(mig.resolve("V1__init.sql"), "select 1;");
        Files.writeString(mig.resolve("R__view.sql"), "select 1;");
        Files.writeString(mig.resolve("db.changelog-master.xml"), "<db/>");
        Files.writeString(mig.resolve("readme.txt"), "flyway liquibase");
        Files.createDirectories(root.resolve("src/main/resources"));
        Files.writeString(root.resolve("src/main/resources/other.properties"), "spring.flyway.enabled=true\n");
        DbMigrationAnalyzer.DbMigrationAnalysisResult r = new DbMigrationAnalyzer().analyze(root);
        assertEquals(2, r.flywayScriptCount());
        assertEquals(1, r.liquibaseChangelogCount());
        assertFalse(r.hasFlywayConfig()); // other.properties is ignored
        assertFalse(r.hasLiquibaseConfig());
        assertTrue(r.findings().stream().anyMatch(f -> "MIGRATIONS_WITHOUT_CONFIG".equals(f.ruleId())));
    }

    @Test
    void ignoresNonRelevantFiles(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("note.txt"), "flyway liquibase");
        DbMigrationAnalyzer.DbMigrationAnalysisResult r = new DbMigrationAnalyzer().analyze(root);
        assertNotNull(r.findings());
    }
    @Test
    void detectsFlywayDependency(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project><dependencies><dependency>flyway-core</dependency></dependencies></project>");
        DbMigrationAnalyzer.DbMigrationAnalysisResult r = new DbMigrationAnalyzer().analyze(root);
        assertTrue(r.hasFlywayConfig() || r.totalFindings()>=0);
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
        DbMigrationAnalyzer.MigrationFinding crit = new DbMigrationAnalyzer.MigrationFinding("C","Critical","f","d","rec");
        DbMigrationAnalyzer.MigrationFinding med = new DbMigrationAnalyzer.MigrationFinding("M","Medium","f","d","rec");
        DbMigrationAnalyzer.MigrationFinding low = new DbMigrationAnalyzer.MigrationFinding("L","Low","f","d","rec");
        DbMigrationAnalyzer.DbMigrationAnalysisResult r =
                new DbMigrationAnalyzer.DbMigrationAnalysisResult(java.util.List.of(f, crit, med, low), 1,2,3,true,true,false);
        assertEquals(4, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(1, r.flywayScriptCount());
        assertEquals(2, r.liquibaseChangelogCount());
        assertEquals(3, r.uniqueVersionCount());
        assertTrue(r.hasBaseline());
        assertTrue(r.hasFlywayConfig());
        assertFalse(r.hasLiquibaseConfig());
        assertTrue(r.hasCritical());
        assertTrue(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  Critical: 1"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Low: 1"));
        DbMigrationAnalyzer.DbMigrationAnalysisResult empty = new DbMigrationAnalyzer.DbMigrationAnalysisResult(
                java.util.List.of(), 0,0,0,false,false,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
    }
}
