package com.backendmcp.analysis.auditing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AuditingSoftDeleteAnalyzerTest {

    @Test
    void emptyProjectHasNoFindings(@TempDir Path root) {
        AuditingSoftDeleteAnalyzer analyzer = new AuditingSoftDeleteAnalyzer();
        AuditingSoftDeleteAnalyzer.AuditingSoftDeleteAnalysisResult r = analyzer.analyze(root);
        assertNotNull(r);
        assertEquals(0, r.entityCount());
        assertEquals(0, r.totalFindings());
        assertFalse(r.hasEnableJpaAuditing());
        assertFalse(r.hasAuditorAware());
        assertTrue(r.toSummary().contains("Auditing"));
    }

    @Test
    void entityWithoutAuditAndSoftDeleteFindings(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("User.java"),
                "import jakarta.persistence.Entity;\n" +
                "@Entity\n" +
                "public class User { private Long id; }\n");
        AuditingSoftDeleteAnalyzer analyzer = new AuditingSoftDeleteAnalyzer();
        AuditingSoftDeleteAnalyzer.AuditingSoftDeleteAnalysisResult r = analyzer.analyze(root);
        assertEquals(1, r.entityCount());
        assertTrue(r.entitiesWithoutAuditDateCount() >= 1);
        assertTrue(r.entitiesWithoutAuditByCount() >= 1);
        assertTrue(r.entitiesWithoutSoftDeleteCount() >= 1);
        assertTrue(r.totalFindings() >= 1);
        assertTrue(r.hasHigh() || r.highCount() >= 1);
        assertTrue(r.toSummary().contains("ENTITY_WITHOUT_AUDIT_DATE") || r.toSummary().contains("Entities"));
    }

    @Test
    void enabledAuditingWithAuditorAwareAndAuditedEntity(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"),
                "import org.springframework.data.jpa.repository.config.EnableJpaAuditing;\n" +
                "import org.springframework.data.domain.AuditorAware;\n" +
                "@EnableJpaAuditing\n" +
                "public class Cfg implements AuditorAware<String> {}\n");
        Files.writeString(src.resolve("Post.java"),
                "import jakarta.persistence.Entity;\n" +
                "import org.springframework.data.annotation.CreatedDate;\n" +
                "import org.springframework.data.annotation.LastModifiedDate;\n" +
                "import org.springframework.data.annotation.CreatedBy;\n" +
                "import org.springframework.data.annotation.LastModifiedBy;\n" +
                "import org.hibernate.annotations.SQLDelete;\n" +
                "import org.hibernate.annotations.Where;\n" +
                "@Entity\n" +
                "public class Post {\n" +
                "  @CreatedDate private java.time.Instant createdDate;\n" +
                "  @LastModifiedDate private java.time.Instant lastModifiedDate;\n" +
                "  @CreatedBy private String createdBy;\n" +
                "  @LastModifiedBy private String lastModifiedBy;\n" +
                "}\n");
        AuditingSoftDeleteAnalyzer analyzer = new AuditingSoftDeleteAnalyzer();
        AuditingSoftDeleteAnalyzer.AuditingSoftDeleteAnalysisResult r = analyzer.analyze(root);
        assertTrue(r.hasEnableJpaAuditing());
        assertTrue(r.hasAuditorAware());
        assertTrue(r.entityCount() >= 1);
        assertNotNull(r.findings());
        assertTrue(r.toSummary().contains("Has @EnableJpaAuditing"));
    }

    @Test
    void findingAndResultAccessors() {
        AuditingSoftDeleteAnalyzer.AuditingSoftDeleteFinding f = new AuditingSoftDeleteAnalyzer.AuditingSoftDeleteFinding(
                "R", "Critical", "fp", "d", "rec");
        assertEquals("R", f.ruleId());
        assertEquals("Critical", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        AuditingSoftDeleteAnalyzer.AuditingSoftDeleteAnalysisResult r = new AuditingSoftDeleteAnalyzer.AuditingSoftDeleteAnalysisResult(
                java.util.List.of(f), 2, 1, 1, 1, true, true);
        assertEquals(1, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(0, r.highCount());
        assertEquals(0, r.mediumCount());
        assertEquals(0, r.lowCount());
        assertEquals(2, r.entityCount());
        assertEquals(1, r.entitiesWithoutAuditDateCount());
        assertEquals(1, r.entitiesWithoutAuditByCount());
        assertEquals(1, r.entitiesWithoutSoftDeleteCount());
        assertTrue(r.hasEnableJpaAuditing());
        assertTrue(r.hasAuditorAware());
        assertTrue(r.hasCritical());
        assertFalse(r.hasHigh());
        assertTrue(r.toSummary().contains("R"));
    }

    @Test
    void ignoresNonJavaAndDirectories(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/Fake.java"));
        Files.writeString(root.resolve("src/readme.txt"), "@Entity @EnableJpaAuditing AuditorAware @CreatedDate @LastModifiedDate @CreatedBy @LastModifiedBy @SQLDelete @Where createdDate");
        Files.writeString(root.resolve("src/script.js"), "@Entity class E{}");
        AuditingSoftDeleteAnalyzer.AuditingSoftDeleteAnalysisResult r = new AuditingSoftDeleteAnalyzer().analyze(root);
        assertEquals(0, r.entityCount());
        assertEquals(0, r.totalFindings());
        assertFalse(r.hasEnableJpaAuditing());
        assertFalse(r.hasAuditorAware());
    }

    @Test
    void missingEnableJpaAuditingBoundary(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("E.java"), "@Entity class E { java.time.Instant createdDate; java.time.Instant lastModifiedDate; @CreatedBy String c; @LastModifiedBy String m; @SQLDelete String s; @Where String w; }");
        AuditingSoftDeleteAnalyzer.AuditingSoftDeleteAnalysisResult r = new AuditingSoftDeleteAnalyzer().analyze(root);
        assertEquals(1, r.entityCount());
        assertFalse(r.hasEnableJpaAuditing());
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_ENABLE_JPA_AUDITING".equals(f.ruleId()) && "High".equals(f.severity())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("Cfg.java"), "@EnableJpaAuditing class Cfg{}");
        Files.writeString(src2.resolve("E.java"), "@Entity class E { java.time.Instant createdDate; java.time.Instant lastModifiedDate; @CreatedBy String c; @LastModifiedBy String m; @SQLDelete String s; @Where String w; }");
        AuditingSoftDeleteAnalyzer.AuditingSoftDeleteAnalysisResult r2 = new AuditingSoftDeleteAnalyzer().analyze(src2);
        assertTrue(r2.hasEnableJpaAuditing());
        assertTrue(r2.findings().stream().noneMatch(f -> "MISSING_ENABLE_JPA_AUDITING".equals(f.ruleId())));
    }

    @Test
    void missingAuditorAwareBoundary(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Cfg.java"), "@EnableJpaAuditing class Cfg{}");
        AuditingSoftDeleteAnalyzer.AuditingSoftDeleteAnalysisResult r = new AuditingSoftDeleteAnalyzer().analyze(root);
        assertTrue(r.hasEnableJpaAuditing());
        assertFalse(r.hasAuditorAware());
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_AUDITOR_AWARE".equals(f.ruleId()) && "Medium".equals(f.severity())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("Cfg.java"), "@EnableJpaAuditing class Cfg implements AuditorAware<String>{}");
        AuditingSoftDeleteAnalyzer.AuditingSoftDeleteAnalysisResult r2 = new AuditingSoftDeleteAnalyzer().analyze(src2);
        assertTrue(r2.hasAuditorAware());
        assertTrue(r2.findings().stream().noneMatch(f -> "MISSING_AUDITOR_AWARE".equals(f.ruleId())));
    }

    @Test
    void auditDateByAndSoftDeleteBoundaries(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("E.java"), "@Entity class E { createdDate x; @CreatedBy c; @SQLDelete d; }");
        AuditingSoftDeleteAnalyzer.AuditingSoftDeleteAnalysisResult r = new AuditingSoftDeleteAnalyzer().analyze(root);
        assertEquals(1, r.entityCount());
        assertEquals(1, r.entitiesWithoutAuditDateCount());
        assertEquals(1, r.entitiesWithoutAuditByCount());
        assertEquals(0, r.entitiesWithoutSoftDeleteCount());
        assertTrue(r.findings().stream().anyMatch(f -> "ENTITY_WITHOUT_AUDIT_DATE".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "ENTITY_WITHOUT_AUDIT_BY".equals(f.ruleId())));
        assertTrue(r.findings().stream().noneMatch(f -> "ENTITY_WITHOUT_SOFT_DELETE".equals(f.ruleId())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("E.java"), "@Entity class E { createdDate a; lastModifiedDate b; @CreatedBy c; @LastModifiedBy d; @Where w; }");
        AuditingSoftDeleteAnalyzer.AuditingSoftDeleteAnalysisResult r2 = new AuditingSoftDeleteAnalyzer().analyze(src2);
        assertEquals(0, r2.entitiesWithoutAuditDateCount());
        assertEquals(0, r2.entitiesWithoutAuditByCount());
        assertEquals(0, r2.entitiesWithoutSoftDeleteCount());
        assertTrue(r2.findings().stream().noneMatch(f -> "ENTITY_WITHOUT_AUDIT_DATE".equals(f.ruleId())));
        assertTrue(r2.findings().stream().noneMatch(f -> "ENTITY_WITHOUT_AUDIT_BY".equals(f.ruleId())));
        assertTrue(r2.findings().stream().noneMatch(f -> "ENTITY_WITHOUT_SOFT_DELETE".equals(f.ruleId())));
    }

    @Test
    void findingAndResultAccessorsFull() {
        AuditingSoftDeleteAnalyzer.AuditingSoftDeleteFinding f = new AuditingSoftDeleteAnalyzer.AuditingSoftDeleteFinding("R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        AuditingSoftDeleteAnalyzer.AuditingSoftDeleteFinding crit = new AuditingSoftDeleteAnalyzer.AuditingSoftDeleteFinding("C","Critical","fp","d","rec");
        AuditingSoftDeleteAnalyzer.AuditingSoftDeleteFinding med = new AuditingSoftDeleteAnalyzer.AuditingSoftDeleteFinding("M","Medium","fp","d","rec");
        AuditingSoftDeleteAnalyzer.AuditingSoftDeleteFinding low = new AuditingSoftDeleteAnalyzer.AuditingSoftDeleteFinding("L","Low","fp","d","rec");
        AuditingSoftDeleteAnalyzer.AuditingSoftDeleteAnalysisResult r = new AuditingSoftDeleteAnalyzer.AuditingSoftDeleteAnalysisResult(
                java.util.List.of(f,crit,med,low),1,2,3,4,true,true);
        assertEquals(4, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(1, r.entityCount());
        assertEquals(2, r.entitiesWithoutAuditDateCount());
        assertEquals(3, r.entitiesWithoutAuditByCount());
        assertEquals(4, r.entitiesWithoutSoftDeleteCount());
        assertTrue(r.hasEnableJpaAuditing());
        assertTrue(r.hasAuditorAware());
        assertTrue(r.hasCritical());
        assertTrue(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  Critical: 1"));
        assertTrue(s.contains("  High: 1"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Low: 1"));
        AuditingSoftDeleteAnalyzer.AuditingSoftDeleteAnalysisResult empty = new AuditingSoftDeleteAnalyzer.AuditingSoftDeleteAnalysisResult(
                java.util.List.of(),0,0,0,0,false,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
        assertFalse(empty.hasEnableJpaAuditing());
        assertFalse(empty.hasAuditorAware());
    }

}
