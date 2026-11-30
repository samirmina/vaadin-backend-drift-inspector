package com.backendmcp.analysis.auditing;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes auditing and soft delete configuration in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing @EnableJpaAuditing annotation</li>
 *   <li>Entities without @CreatedDate/@LastModifiedDate</li>
 *   <li>Entities without @CreatedBy/@LastModifiedBy</li>
 *   <li>Entities without soft delete (@SQLDelete/@Where)</li>
 *   <li>Missing auditor auditor configuration</li>
 *   <li>Entities missing createdDate field</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class AuditingSoftDeleteAnalyzer {

    private static final Pattern ENABLE_JPA_AUDITING_PATTERN =
        Pattern.compile("@EnableJpaAuditing");
    private static final Pattern CREATED_DATE_PATTERN =
        Pattern.compile("@CreatedDate");
    private static final Pattern LAST_MODIFIED_DATE_PATTERN =
        Pattern.compile("@LastModifiedDate");
    private static final Pattern CREATED_BY_PATTERN =
        Pattern.compile("@CreatedBy");
    private static final Pattern LAST_MODIFIED_BY_PATTERN =
        Pattern.compile("@LastModifiedBy");
    private static final Pattern SQL_DELETE_PATTERN =
        Pattern.compile("@SQLDelete");
    private static final Pattern WHERE_PATTERN =
        Pattern.compile("@Where");
    private static final Pattern ENTITY_PATTERN =
        Pattern.compile("@Entity");
    private static final Pattern AUDITOR_AWARE_PATTERN =
        Pattern.compile("AuditorAware");
    private static final Pattern CREATED_DATE_FIELD_PATTERN =
        Pattern.compile("createdDate|createdAt");
    private static final Pattern LAST_MODIFIED_DATE_FIELD_PATTERN =
        Pattern.compile("lastModifiedDate|lastModifiedAt|updatedDate|updatedAt");

        public AuditingSoftDeleteAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public AuditingSoftDeleteAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<AuditingSoftDeleteFinding> findings = new ArrayList<>();
        List<String> entityClasses = new ArrayList<>();
        List<String> entitiesWithoutAuditDate = new ArrayList<>();
        List<String> entitiesWithoutAuditBy = new ArrayList<>();
        List<String> entitiesWithoutSoftDelete = new ArrayList<>();
        AtomicBoolean hasEnableJpaAuditing = new AtomicBoolean(false);
        AtomicBoolean hasAuditorAware = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);
                        String filePath = file.toString();

                        // Detect @EnableJpaAuditing
                        if (ENABLE_JPA_AUDITING_PATTERN.matcher(content).find()) {
                            hasEnableJpaAuditing.set(true);
                        }

                        // Detect AuditorAware bean
                        if (AUDITOR_AWARE_PATTERN.matcher(content).find()) {
                            hasAuditorAware.set(true);
                        }

                        // Detect @Entity classes
                        if (ENTITY_PATTERN.matcher(content).find()) {
                            entityClasses.add(filePath);

                            // Check for audit date fields
                            boolean hasCreatedDate = CREATED_DATE_FIELD_PATTERN.matcher(content).find();
                            boolean hasLastModifiedDate = LAST_MODIFIED_DATE_FIELD_PATTERN.matcher(content).find();
                            boolean hasCreatedBy = CREATED_BY_PATTERN.matcher(content).find();
                            boolean hasLastModifiedBy = LAST_MODIFIED_BY_PATTERN.matcher(content).find();

                            if (!hasCreatedDate || !hasLastModifiedDate) {
                                entitiesWithoutAuditDate.add(filePath);
                                findings.add(new AuditingSoftDeleteFinding(
                                    "ENTITY_WITHOUT_AUDIT_DATE",
                                    "Medium",
                                    filePath,
                                    "Entity missing @CreatedDate or @LastModifiedDate fields",
                                    "Add @CreatedDate and @LastModifiedDate fields for audit trail"
                                ));
                            }

                            if (!hasCreatedBy || !hasLastModifiedBy) {
                                entitiesWithoutAuditBy.add(filePath);
                                findings.add(new AuditingSoftDeleteFinding(
                                    "ENTITY_WITHOUT_AUDIT_BY",
                                    "Low",
                                    filePath,
                                    "Entity missing @CreatedBy or @LastModifiedBy fields",
                                    "Add @CreatedBy and @LastModifiedBy fields to track who modified data"
                                ));
                            }

                            // Check for soft delete
                            if (!SQL_DELETE_PATTERN.matcher(content).find() &&
                                !WHERE_PATTERN.matcher(content).find()) {
                                entitiesWithoutSoftDelete.add(filePath);
                                findings.add(new AuditingSoftDeleteFinding(
                                    "ENTITY_WITHOUT_SOFT_DELETE",
                                    "Low",
                                    filePath,
                                    "Entity without soft delete (@SQLDelete/@Where)",
                                    "Add @SQLDelete and @Where for soft delete support"
                                ));
                            }
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for missing @EnableJpaAuditing
        if (!entityClasses.isEmpty() && !hasEnableJpaAuditing.get()) {
            findings.add(new AuditingSoftDeleteFinding(
                "MISSING_ENABLE_JPA_AUDITING",
                "High",
                backendRoot.toString(),
                "Entities exist but @EnableJpaAuditing is missing",
                "Add @EnableJpaAuditing to a @Configuration class for audit support"
            ));
        }

        // Check for missing AuditorAware
        if (hasEnableJpaAuditing.get() && !hasAuditorAware.get()) {
            findings.add(new AuditingSoftDeleteFinding(
                "MISSING_AUDITOR_AWARE",
                "Medium",
                backendRoot.toString(),
                "@EnableJpaAuditing used but no AuditorAware bean configured",
                "Implement AuditorAware bean to populate @CreatedBy/@LastModifiedBy"
            ));
        }

                List<AuditingSoftDeleteFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new AuditingSoftDeleteAnalysisResult(
            filteredFindings,
            entityClasses.size(),
            entitiesWithoutAuditDate.size(),
            entitiesWithoutAuditBy.size(),
            entitiesWithoutSoftDelete.size(),
            hasEnableJpaAuditing.get(),
            hasAuditorAware.get()
        );
    }

    public static class AuditingSoftDeleteFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public AuditingSoftDeleteFinding(String ruleId, String severity, String filePath,
                                         String description, String recommendation) {
            this.ruleId = ruleId;
            this.severity = severity;
            this.filePath = filePath;
            this.description = description;
            this.recommendation = recommendation;
        }

        public String ruleId() { return ruleId; }
        public String severity() { return severity; }
        public String filePath() { return filePath; }
        public String description() { return description; }
        public String recommendation() { return recommendation; }
    }

    public static class AuditingSoftDeleteAnalysisResult {
        private final List<AuditingSoftDeleteFinding> findings;
        private final int entityCount;
        private final int entitiesWithoutAuditDateCount;
        private final int entitiesWithoutAuditByCount;
        private final int entitiesWithoutSoftDeleteCount;
        private final boolean hasEnableJpaAuditing;
        private final boolean hasAuditorAware;
        private final String schemaVersion;

                public AuditingSoftDeleteAnalysisResult(List<AuditingSoftDeleteFinding> findings,
                                                int entityCount,
                                                int entitiesWithoutAuditDateCount,
                                                int entitiesWithoutAuditByCount,
                                                int entitiesWithoutSoftDeleteCount,
                                                boolean hasEnableJpaAuditing,
                                                boolean hasAuditorAware) {
            this(findings, entityCount, entitiesWithoutAuditDateCount, entitiesWithoutAuditByCount, entitiesWithoutSoftDeleteCount, hasEnableJpaAuditing, hasAuditorAware, "2.0");
        }

        public AuditingSoftDeleteAnalysisResult(List<AuditingSoftDeleteFinding> findings,
                                                int entityCount,
                                                int entitiesWithoutAuditDateCount,
                                                int entitiesWithoutAuditByCount,
                                                int entitiesWithoutSoftDeleteCount,
                                                boolean hasEnableJpaAuditing,
                                                boolean hasAuditorAware, String schemaVersion) {
            this.findings = findings;
            this.entityCount = entityCount;
            this.entitiesWithoutAuditDateCount = entitiesWithoutAuditDateCount;
            this.entitiesWithoutAuditByCount = entitiesWithoutAuditByCount;
            this.entitiesWithoutSoftDeleteCount = entitiesWithoutSoftDeleteCount;
            this.hasEnableJpaAuditing = hasEnableJpaAuditing;
            this.hasAuditorAware = hasAuditorAware;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<AuditingSoftDeleteFinding> findings() { return findings; }
        public int totalFindings() { return findings.size(); }
        public int criticalCount() {
            return (int) findings.stream().filter(f -> "Critical".equals(f.severity())).count();
        }
        public int highCount() {
            return (int) findings.stream().filter(f -> "High".equals(f.severity())).count();
        }
        public int mediumCount() {
            return (int) findings.stream().filter(f -> "Medium".equals(f.severity())).count();
        }
        public int lowCount() {
            return (int) findings.stream().filter(f -> "Low".equals(f.severity())).count();
        }
        public int entityCount() { return entityCount; }
        public int entitiesWithoutAuditDateCount() { return entitiesWithoutAuditDateCount; }
        public int entitiesWithoutAuditByCount() { return entitiesWithoutAuditByCount; }
        public int entitiesWithoutSoftDeleteCount() { return entitiesWithoutSoftDeleteCount; }
        public boolean hasEnableJpaAuditing() { return hasEnableJpaAuditing; }
        public boolean hasAuditorAware() { return hasAuditorAware; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Auditing & Soft Delete Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Entities: ").append(entityCount).append("\n");
            sb.append("Entities without audit date fields: ").append(entitiesWithoutAuditDateCount).append("\n");
            sb.append("Entities without audit by fields: ").append(entitiesWithoutAuditByCount).append("\n");
            sb.append("Entities without soft delete: ").append(entitiesWithoutSoftDeleteCount).append("\n");
            sb.append("Has @EnableJpaAuditing: ").append(hasEnableJpaAuditing).append("\n");
            sb.append("Has AuditorAware bean: ").append(hasAuditorAware).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (AuditingSoftDeleteFinding f : findings) {
                sb.append("[").append(f.severity()).append("] ")
                    .append(f.ruleId()).append(" - ")
                    .append(f.filePath()).append(": ")
                    .append(f.description()).append("\n")
                    .append("    Recommendation: ").append(f.recommendation()).append("\n");
            }
            return sb.toString();
        }
    }
}
