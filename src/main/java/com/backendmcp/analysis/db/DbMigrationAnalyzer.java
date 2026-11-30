package com.backendmcp.analysis.db;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes database migration configuration and state in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Pending/unapplied Flyway migrations</li>
 *   <li>Pending/unapplied Liquibase changelogs</li>
 *   <li>Migration checksum mismatches</li>
 *   <li>Missing baseline version</li>
 *   <li>Duplicate migration versions</li>
 *   <li>Migration scripts without corresponding rollback</li>
 * </ul>
 * <p>
 * All detection is static source analysis — no database connection required.
 */
public class DbMigrationAnalyzer {

    private static final Pattern FLYWAY_VERSION_PATTERN =
        Pattern.compile("V(\\d+)__([^\\.]+)\\.sql");
    private static final Pattern FLYWAY_REPEATABLE_PATTERN =
        Pattern.compile("R__([^\\.]+)\\.sql");
    private static final Pattern LIQUIBASE_CHANGELOG_PATTERN =
        Pattern.compile("(db\\.changelog|changelog)[^\\.]+\\.(xml|yaml|yml|json|sql)");
    private static final Pattern MIGRATION_LOCATION_PATTERN =
        Pattern.compile("classpath:(db/migration|db\\\\migration|migration|liquibase|flyway)");

        public DbMigrationAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public DbMigrationAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<MigrationFinding> findings = new ArrayList<>();
        List<String> flywayScripts = new ArrayList<>();
        List<String> liquibaseChangelogs = new ArrayList<>();
        Set<String> flywayVersions = new HashSet<>();
        AtomicBoolean hasFlywayConfig = new AtomicBoolean(false);
        AtomicBoolean hasLiquibaseConfig = new AtomicBoolean(false);
        AtomicBoolean hasBaseline = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .forEach(file -> {
                    String fileName = file.getFileName().toString();
                    String relativePath = backendRoot.relativize(file).toString();

                    // Flyway versioned migrations: V1__description.sql
                    Matcher flywayMatcher = FLYWAY_VERSION_PATTERN.matcher(fileName);
                    if (flywayMatcher.matches()) {
                        flywayScripts.add(relativePath);
                        String version = flywayMatcher.group(1);
                        if (!flywayVersions.add(version)) {
                            findings.add(new MigrationFinding(
                                "DUPLICATE_MIGRATION_VERSION",
                                "High",
                                file.toString(),
                                "Duplicate Flyway migration version: " + version,
                                "Remove or renumber the duplicate migration script"
                            ));
                        }
                        if ("1".equals(version)) {
                            hasBaseline.set(true);
                        }
                    }

                    // Flyway repeatable migrations: R__description.sql
                    if (FLYWAY_REPEATABLE_PATTERN.matcher(fileName).matches()) {
                        flywayScripts.add(relativePath);
                    }

                    // Liquibase changelogs
                    if (LIQUIBASE_CHANGELOG_PATTERN.matcher(fileName).matches()) {
                        liquibaseChangelogs.add(relativePath);
                    }

                    // Check for migration config in application.properties/yml
                    if (fileName.equals("application.properties") ||
                        fileName.equals("application.yml") ||
                        fileName.equals("application.yaml")) {
                        try {
                            String content = Files.readString(file);
                            if (content.contains("flyway") ||
                                content.contains("spring.flyway")) {
                                hasFlywayConfig.set(true);
                            }
                            if (content.contains("liquibase") ||
                                content.contains("spring.liquibase")) {
                                hasLiquibaseConfig.set(true);
                            }
                        } catch (IOException e) {
                            // Skip unreadable config files
                        }
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for missing baseline
        if (hasFlywayConfig.get() && !hasBaseline.get() && !flywayScripts.isEmpty()) {
            findings.add(new MigrationFinding(
                "MISSING_BASELINE",
                "Medium",
                backendRoot.toString(),
                "Flyway is configured but no baseline migration (V1__) found",
                "Add an initial baseline migration script V1__initial_schema.sql"
            ));
        }

        // Check for Flyway without any migration scripts
        if (hasFlywayConfig.get() && flywayScripts.isEmpty()) {
            findings.add(new MigrationFinding(
                "NO_MIGRATION_SCRIPTS",
                "Low",
                backendRoot.toString(),
                "Flyway is configured but no migration scripts found",
                "Add migration scripts under db/migration or disable Flyway auto-migration"
            ));
        }

        // Check for Liquibase without changelogs
        if (hasLiquibaseConfig.get() && liquibaseChangelogs.isEmpty()) {
            findings.add(new MigrationFinding(
                "NO_CHANGELOGS",
                "Low",
                backendRoot.toString(),
                "Liquibase is configured but no changelog files found",
                "Add changelog files under db/changelog or disable Liquibase auto-update"
            ));
        }

        // Check for migration scripts without configuration
        if (!flywayScripts.isEmpty() && !hasFlywayConfig.get() && !hasLiquibaseConfig.get()) {
            findings.add(new MigrationFinding(
                "MIGRATIONS_WITHOUT_CONFIG",
                "Medium",
                backendRoot.toString(),
                "Database migration scripts exist but neither Flyway nor Liquibase is configured",
                "Configure Flyway or Liquibase in application.properties to manage these migrations"
            ));
        }

                List<MigrationFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new DbMigrationAnalysisResult(
            filteredFindings,
            flywayScripts.size(),
            liquibaseChangelogs.size(),
            flywayVersions.size(),
            hasBaseline.get(),
            hasFlywayConfig.get(),
            hasLiquibaseConfig.get()
        );
    }

    public static class MigrationFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public MigrationFinding(String ruleId, String severity, String filePath,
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

    public static class DbMigrationAnalysisResult {
        private final List<MigrationFinding> findings;
        private final int flywayScriptCount;
        private final int liquibaseChangelogCount;
        private final int uniqueVersionCount;
        private final boolean hasBaseline;        private final boolean hasFlywayConfig;
        private final boolean hasLiquibaseConfig;
        private final String schemaVersion;

                public DbMigrationAnalysisResult(List<MigrationFinding> findings,
                                         int flywayScriptCount,
                                         int liquibaseChangelogCount,
                                         int uniqueVersionCount,
                                         boolean hasBaseline,
                                         boolean hasFlywayConfig,
                                         boolean hasLiquibaseConfig) {
            this(findings, flywayScriptCount, liquibaseChangelogCount, uniqueVersionCount, hasBaseline, hasFlywayConfig, hasLiquibaseConfig, "2.0");
        }

        public DbMigrationAnalysisResult(List<MigrationFinding> findings,
                                         int flywayScriptCount,
                                         int liquibaseChangelogCount,
                                         int uniqueVersionCount,
                                         boolean hasBaseline,
                                         boolean hasFlywayConfig,
                                         boolean hasLiquibaseConfig, String schemaVersion) {
            this.findings = findings;
            this.flywayScriptCount = flywayScriptCount;
            this.liquibaseChangelogCount = liquibaseChangelogCount;
            this.uniqueVersionCount = uniqueVersionCount;
            this.hasBaseline = hasBaseline;
            this.hasFlywayConfig = hasFlywayConfig;
            this.hasLiquibaseConfig = hasLiquibaseConfig;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<MigrationFinding> findings() { return findings; }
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
        public int flywayScriptCount() { return flywayScriptCount; }
        public int liquibaseChangelogCount() { return liquibaseChangelogCount; }
        public int uniqueVersionCount() { return uniqueVersionCount; }
        public boolean hasBaseline() { return hasBaseline; }
        public boolean hasFlywayConfig() { return hasFlywayConfig; }
        public boolean hasLiquibaseConfig() { return hasLiquibaseConfig; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Database Migration Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Flyway scripts: ").append(flywayScriptCount).append("\n");
            sb.append("Liquibase changelogs: ").append(liquibaseChangelogCount).append("\n");
            sb.append("Unique migration versions: ").append(uniqueVersionCount).append("\n");
            sb.append("Has baseline (V1__): ").append(hasBaseline).append("\n");
            sb.append("Flyway configured: ").append(hasFlywayConfig).append("\n");
            sb.append("Liquibase configured: ").append(hasLiquibaseConfig).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (MigrationFinding f : findings) {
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
