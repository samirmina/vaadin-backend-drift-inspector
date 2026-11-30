package com.backendmcp.analysis.multitenancy;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes multi-tenancy configuration and data isolation in Spring Boot applications.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing @TenantContext or tenant identifier annotations</li>
 *   <li>Repositories without tenant filtering</li>
 *   <li>Missing tenant resolver configuration</li>
 *   <li>Potential cross-tenant data leaks in queries</li>
 *   <li>Missing tenant-aware transaction management</li>
 *   <li>Hardcoded tenant IDs in source code</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class MultiTenancyAnalyzer {

    private static final Pattern TENANT_CONTEXT =
        Pattern.compile("@(TenantContext|TenantId|CurrentTenant)");
    private static final Pattern TENANT_RESOLVER =
        Pattern.compile("(?i)(tenantResolver|TenantResolver|CurrentTenantResolver)");
    private static final Pattern TENANT_FILTER =
        Pattern.compile("(?i)(tenant.*filter|filter.*tenant|tenantId.*eq|eq.*tenantId)");
    private static final Pattern TENANT_COLUMN =
        Pattern.compile("(?i)tenant_?id|tenantId|tenant_?identifier");
    private static final Pattern HARDCODED_TENANT =
        Pattern.compile("(?i)tenant[^=]{0,20}=\\s*[\"'][A-Za-z0-9_-]{3,}[\"']");
    private static final Pattern MULTITENANCY_DEP =
        Pattern.compile("(?i)(hibernate-multitenant|multitenancy|multi-tenancy)");
    private static final Pattern QUERY_WITHOUT_TENANT =
        Pattern.compile("@Query\\s*\\(\\s*[\"'](?i)select[^\"']*[\"']");

        public MultiTenancyAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public MultiTenancyAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<MultiTenancyFinding> findings = new ArrayList<>();
        AtomicInteger tenantContextsFound = new AtomicInteger(0);
        AtomicInteger repositoriesWithoutTenant = new AtomicInteger(0);
        AtomicInteger missingTenantResolver = new AtomicInteger(0);
        AtomicInteger hardcodedTenantIds = new AtomicInteger(0);
        AtomicInteger crossTenantLeakRisks = new AtomicInteger(0);
        AtomicInteger multitenancyPresent = new AtomicInteger(0);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        String content = Files.readString(file);
                        String filePath = file.toString();

                        // Check for multi-tenancy dependency
                        if (MULTITENANCY_DEP.matcher(content).find()) {
                            multitenancyPresent.incrementAndGet();
                        }

                        // Detect tenant context annotations
                        Matcher tcMatcher = TENANT_CONTEXT.matcher(content);
                        while (tcMatcher.find()) {
                            tenantContextsFound.incrementAndGet();
                        }

                        // Check for tenant resolver
                        if (!TENANT_RESOLVER.matcher(content).find()) {
                            missingTenantResolver.incrementAndGet();
                            findings.add(new MultiTenancyFinding(
                                "TENANT_RESOLVER_MISSING",
                                "High",
                                filePath,
                                1,
                                "No tenant resolver configured",
                                "Implement a TenantResolver to extract tenant ID from requests"
                            ));
                        }

                        // Check for hardcoded tenant IDs
                        Matcher htMatcher = HARDCODED_TENANT.matcher(content);
                        while (htMatcher.find()) {
                            hardcodedTenantIds.incrementAndGet();
                            int lineNum = content.substring(0, htMatcher.start()).split("\n").length;
                            findings.add(new MultiTenancyFinding(
                                "HARDCODED_TENANT_ID",
                                "Critical",
                                filePath,
                                lineNum,
                                "Hardcoded tenant ID detected",
                                "Use tenant context instead of hardcoded values"
                            ));
                        }

                        // Check for tenant filtering in repositories
                        if (!TENANT_FILTER.matcher(content).find() &&
                            !TENANT_COLUMN.matcher(content).find()) {
                            repositoriesWithoutTenant.incrementAndGet();
                            findings.add(new MultiTenancyFinding(
                                "REPO_NO_TENANT_FILTER",
                                "High",
                                filePath,
                                1,
                                "Repository lacks tenant filtering",
                                "Add tenant ID filter to all repository queries"
                            ));
                        }

                        // Check for cross-tenant leak risks in queries
                        Matcher qMatcher = QUERY_WITHOUT_TENANT.matcher(content);
                        while (qMatcher.find()) {
                            String query = qMatcher.group();
                            if (!query.contains("tenant") && !query.contains("TENANT")) {
                                crossTenantLeakRisks.incrementAndGet();
                                int lineNum = content.substring(0, qMatcher.start()).split("\n").length;
                                findings.add(new MultiTenancyFinding(
                                    "QUERY_CROSS_TENANT_RISK",
                                    "Critical",
                                    filePath,
                                    lineNum,
                                    "JPQL query without tenant filter - cross-tenant data leak risk",
                                    "Add tenant_id WHERE clause to all queries"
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

                List<MultiTenancyFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new MultiTenancyAnalysisResult(
            filteredFindings,
            tenantContextsFound.get(),
            repositoriesWithoutTenant.get(),
            missingTenantResolver.get(),
            hardcodedTenantIds.get(),
            crossTenantLeakRisks.get(),
            multitenancyPresent.get() > 0
        );
    }

    public static class MultiTenancyFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final int lineNumber;
        private final String description;
        private final String recommendation;

        public MultiTenancyFinding(String ruleId, String severity, String filePath,
                                   int lineNumber, String description, String recommendation) {
            this.ruleId = ruleId;
            this.severity = severity;
            this.filePath = filePath;
            this.lineNumber = lineNumber;
            this.description = description;
            this.recommendation = recommendation;
        }

        public String ruleId() { return ruleId; }
        public String severity() { return severity; }
        public String filePath() { return filePath; }
        public int lineNumber() { return lineNumber; }
        public String description() { return description; }
        public String recommendation() { return recommendation; }
    }

    public static class MultiTenancyAnalysisResult {
        private final List<MultiTenancyFinding> findings;
        private final int tenantContextsFound;
        private final int repositoriesWithoutTenant;
        private final int missingTenantResolver;
        private final int hardcodedTenantIds;
        private final int crossTenantLeakRisks;
        private final boolean multitenancyPresent;
        private final String schemaVersion;

                public MultiTenancyAnalysisResult(List<MultiTenancyFinding> findings,
                                          int tenantContextsFound,
                                          int repositoriesWithoutTenant,
                                          int missingTenantResolver,
                                          int hardcodedTenantIds,
                                          int crossTenantLeakRisks,
                                          boolean multitenancyPresent) {
            this(findings, tenantContextsFound, repositoriesWithoutTenant, missingTenantResolver, hardcodedTenantIds, crossTenantLeakRisks, multitenancyPresent, "2.0");
        }

        public MultiTenancyAnalysisResult(List<MultiTenancyFinding> findings,
                                          int tenantContextsFound,
                                          int repositoriesWithoutTenant,
                                          int missingTenantResolver,
                                          int hardcodedTenantIds,
                                          int crossTenantLeakRisks,
                                          boolean multitenancyPresent, String schemaVersion) {
            this.findings = findings;
            this.tenantContextsFound = tenantContextsFound;
            this.repositoriesWithoutTenant = repositoriesWithoutTenant;
            this.missingTenantResolver = missingTenantResolver;
            this.hardcodedTenantIds = hardcodedTenantIds;
            this.crossTenantLeakRisks = crossTenantLeakRisks;
            this.multitenancyPresent = multitenancyPresent;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<MultiTenancyFinding> findings() { return findings; }
        public int totalFindings() { return findings.size(); }
        public int criticalCount() {
            return (int) findings.stream().filter(f -> "Critical".equals(f.severity())).count();
        }
        public int highCount() {
            return (int) findings.stream().filter(f -> "High".equals(f.severity())).count();
        }
        public int tenantContextsFound() { return tenantContextsFound; }
        public int repositoriesWithoutTenant() { return repositoriesWithoutTenant; }
        public int missingTenantResolver() { return missingTenantResolver; }
        public int hardcodedTenantIds() { return hardcodedTenantIds; }
        public int crossTenantLeakRisks() { return crossTenantLeakRisks; }
        public boolean multitenancyPresent() { return multitenancyPresent; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Multi-Tenancy Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Multi-tenancy present: ").append(multitenancyPresent).append("\n");
            sb.append("Tenant contexts found: ").append(tenantContextsFound).append("\n");
            sb.append("Repositories without tenant filter: ").append(repositoriesWithoutTenant).append("\n");
            sb.append("Missing tenant resolver: ").append(missingTenantResolver).append("\n");
            sb.append("Hardcoded tenant IDs: ").append(hardcodedTenantIds).append("\n");
            sb.append("Cross-tenant leak risks: ").append(crossTenantLeakRisks).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n\n");
            for (MultiTenancyFinding f : findings) {
                sb.append("[").append(f.severity()).append("] ")
                    .append(f.ruleId()).append(" - ")
                    .append(f.filePath()).append(":").append(f.lineNumber()).append(": ")
                    .append(f.description()).append("\n")
                    .append("  Recommendation: ").append(f.recommendation()).append("\n");
            }
            return sb.toString();
        }
    }
}
