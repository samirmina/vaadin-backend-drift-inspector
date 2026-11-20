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
}
