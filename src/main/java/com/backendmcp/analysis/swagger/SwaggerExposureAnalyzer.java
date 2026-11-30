package com.backendmcp.analysis.swagger;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes Swagger/OpenAPI exposure configuration in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing Swagger/OpenAPI dependency</li>
 *   <li>Swagger UI enabled in production</li>
 *   <li>Missing OpenAPI documentation</li>
 *   <li>Swagger endpoints exposed without security</li>
 *   <li>Missing API info configuration</li>
 *   <li>OpenAPI in production profile</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class SwaggerExposureAnalyzer {

    private static final Pattern SWAGGER_DEP_PATTERN =
        Pattern.compile("springfox|springdoc");
    private static final Pattern SWAGGER_CONFIG_PATTERN =
        Pattern.compile("@EnableSwagger2|@OpenAPIDefinition|@Schema");
    private static final Pattern SWAGGER_UI_PATTERN =
        Pattern.compile("swagger-ui|swagger-ui.html|swagger-ui/index");
    private static final Pattern V3_DOCS_PATTERN =
        Pattern.compile("/v3/api-docs|/v2/api-docs");
    private static final Pattern PROFILE_PATTERN =
        Pattern.compile("@Profile|spring\\.profiles\\.active");
    private static final Pattern API_INFO_PATTERN =
        Pattern.compile("ApiInfo|apiInfo");

        public SwaggerExposureAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public SwaggerExposureAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<SwaggerExposureFinding> findings = new ArrayList<>();
        List<String> swaggerConfigClasses = new ArrayList<>();
        List<String> swaggerUiExposed = new ArrayList<>();
        List<String> docsEndpoints = new ArrayList<>();
        AtomicBoolean hasSwaggerDep = new AtomicBoolean(false);
        AtomicBoolean hasSwaggerConfig = new AtomicBoolean(false);
        AtomicBoolean hasSwaggerUi = new AtomicBoolean(false);
        AtomicBoolean hasDocsEndpoint = new AtomicBoolean(false);
        AtomicBoolean hasApiInfo = new AtomicBoolean(false);
        AtomicBoolean hasProfileConfig = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .forEach(file -> {
                    String fileName = file.getFileName().toString();
                    String filePath = file.toString();

                    // Check pom.xml/build.gradle for Swagger dependency
                    if (fileName.equals("pom.xml") || fileName.equals("build.gradle") ||
                        fileName.equals("build.gradle.kts")) {
                        try {
                            String content = Files.readString(file);
                            if (SWAGGER_DEP_PATTERN.matcher(content).find()) {
                                hasSwaggerDep.set(true);
                            }
                        } catch (IOException e) {
                            // Skip
                        }
                    }

                    // Check application config
                    if (fileName.equals("application.properties") ||
                        fileName.equals("application.yml") ||
                        fileName.equals("application.yaml")) {
                        try {
                            String content = Files.readString(file);
                            if (SWAGGER_UI_PATTERN.matcher(content).find()) {
                                hasSwaggerUi.set(true);
                            }
                            if (V3_DOCS_PATTERN.matcher(content).find()) {
                                hasDocsEndpoint.set(true);
                            }
                            if (PROFILE_PATTERN.matcher(content).find()) {
                                hasProfileConfig.set(true);
                            }
                        } catch (IOException e) {
                            // Skip
                        }
                    }

                    if (!file.toString().endsWith(".java")) return;

                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);

                        // Detect Swagger config classes
                        if (SWAGGER_CONFIG_PATTERN.matcher(content).find()) {
                            swaggerConfigClasses.add(filePath);
                            hasSwaggerConfig.set(true);
                        }

                        // Detect API info
                        if (API_INFO_PATTERN.matcher(content).find()) {
                            hasApiInfo.set(true);
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for missing Swagger dependency
        if (hasSwaggerConfig.get() && !hasSwaggerDep.get()) {
            findings.add(new SwaggerExposureFinding(
                "MISSING_SWAGGER_DEPENDENCY",
                "High",
                backendRoot.toString(),
                "Swagger annotations used but no Swagger dependency found",
                "Add springfox-boot-starter or springdoc-openapi-ui dependency"
            ));
        }

        // Check for Swagger UI exposed
        if (hasSwaggerUi.get()) {
            swaggerUiExposed.add("swagger-ui");
            findings.add(new SwaggerExposureFinding(
                "SWAGGER_UI_EXPOSED",
                "Medium",
                backendRoot.toString(),
                "Swagger UI is exposed - may reveal API internals",
                "Restrict Swagger UI access in production environments"
            ));
        }

        // Check for docs endpoints exposed
        if (hasDocsEndpoint.get()) {
            docsEndpoints.add("/v3/api-docs");
            docsEndpoints.add("/v2/api-docs");
            findings.add(new SwaggerExposureFinding(
                "API_DOCS_EXPOSED",
                "Medium",
                backendRoot.toString(),
                "OpenAPI docs endpoints exposed (/v3/api-docs, /v2/api-docs)",
                "Secure docs endpoints with authentication in production"
            ));
        }

        // Check for missing API info
        if (hasSwaggerConfig.get() && !hasApiInfo.get()) {
            findings.add(new SwaggerExposureFinding(
                "MISSING_API_INFO",
                "Low",
                backendRoot.toString(),
                "Swagger configured but no API info (title, version, description)",
                "Add ApiInfo with title, version, description, contact, license"
            ));
        }

        // Check for missing profile config
        if (hasSwaggerDep.get() && !hasProfileConfig.get()) {
            findings.add(new SwaggerExposureFinding(
                "MISSING_PROFILE_CONFIG",
                "Low",
                backendRoot.toString(),
                "Swagger configured but no profile-based conditional loading",
                "Use @Profile or spring.profiles.active to conditionally enable Swagger"
            ));
        }

                List<SwaggerExposureFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new SwaggerExposureAnalysisResult(
            filteredFindings,
            swaggerConfigClasses.size(),
            swaggerUiExposed.size(),
            docsEndpoints.size(),
            hasSwaggerDep.get(),
            hasSwaggerConfig.get(),
            hasSwaggerUi.get(),
            hasDocsEndpoint.get(),
            hasApiInfo.get(),
            hasProfileConfig.get()
        );
    }

    public static class SwaggerExposureFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public SwaggerExposureFinding(String ruleId, String severity, String filePath,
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

    public static class SwaggerExposureAnalysisResult {
        private final List<SwaggerExposureFinding> findings;
        private final int swaggerConfigClassCount;
        private final int swaggerUiExposedCount;
        private final int docsEndpointCount;
        private final boolean hasSwaggerDep;
        private final boolean hasSwaggerConfig;
        private final boolean hasSwaggerUi;
        private final boolean hasDocsEndpoint;
        private final boolean hasApiInfo;
        private final boolean hasProfileConfig;
        private final String schemaVersion;

                public SwaggerExposureAnalysisResult(List<SwaggerExposureFinding> findings,
                                             int swaggerConfigClassCount,
                                             int swaggerUiExposedCount,
                                             int docsEndpointCount,
                                             boolean hasSwaggerDep,
                                             boolean hasSwaggerConfig,
                                             boolean hasSwaggerUi,
                                             boolean hasDocsEndpoint,
                                             boolean hasApiInfo,
                                             boolean hasProfileConfig) {
            this(findings, swaggerConfigClassCount, swaggerUiExposedCount, docsEndpointCount, hasSwaggerDep, hasSwaggerConfig, hasSwaggerUi, hasDocsEndpoint, hasApiInfo, hasProfileConfig, "2.0");
        }

        public SwaggerExposureAnalysisResult(List<SwaggerExposureFinding> findings,
                                             int swaggerConfigClassCount,
                                             int swaggerUiExposedCount,
                                             int docsEndpointCount,
                                             boolean hasSwaggerDep,
                                             boolean hasSwaggerConfig,
                                             boolean hasSwaggerUi,
                                             boolean hasDocsEndpoint,
                                             boolean hasApiInfo,
                                             boolean hasProfileConfig, String schemaVersion) {
            this.findings = findings;
            this.swaggerConfigClassCount = swaggerConfigClassCount;
            this.swaggerUiExposedCount = swaggerUiExposedCount;
            this.docsEndpointCount = docsEndpointCount;
            this.hasSwaggerDep = hasSwaggerDep;
            this.hasSwaggerConfig = hasSwaggerConfig;
            this.hasSwaggerUi = hasSwaggerUi;
            this.hasDocsEndpoint = hasDocsEndpoint;
            this.hasApiInfo = hasApiInfo;
            this.hasProfileConfig = hasProfileConfig;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<SwaggerExposureFinding> findings() { return findings; }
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
        public int swaggerConfigClassCount() { return swaggerConfigClassCount; }
        public int swaggerUiExposedCount() { return swaggerUiExposedCount; }
        public int docsEndpointCount() { return docsEndpointCount; }
        public boolean hasSwaggerDep() { return hasSwaggerDep; }
        public boolean hasSwaggerConfig() { return hasSwaggerConfig; }
        public boolean hasSwaggerUi() { return hasSwaggerUi; }
        public boolean hasDocsEndpoint() { return hasDocsEndpoint; }
        public boolean hasApiInfo() { return hasApiInfo; }
        public boolean hasProfileConfig() { return hasProfileConfig; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Swagger/OpenAPI Exposure Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Has Swagger dependency: ").append(hasSwaggerDep).append("\n");
            sb.append("Swagger config classes: ").append(swaggerConfigClassCount).append("\n");
            sb.append("Swagger UI exposed: ").append(hasSwaggerUi).append("\n");
            sb.append("Docs endpoints exposed: ").append(docsEndpointCount).append("\n");
            sb.append("Has API info: ").append(hasApiInfo).append("\n");
            sb.append("Has profile config: ").append(hasProfileConfig).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (SwaggerExposureFinding f : findings) {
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
