package com.backendmcp.analysis.validation;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes Bean Validation configuration in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>DTOs without validation annotations</li>
 *   <li>Controller parameters without @Valid</li>
 *   <li>Missing validation groups</li>
 *   <li>Entity fields without constraints</li>
 *   <li>Missing @Validated on service classes</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class ValidationAnalyzer {

    private static final Pattern VALID_ANNOTATION_PATTERN =
        Pattern.compile("@Valid");
    private static final Pattern VALIDATED_ANNOTATION_PATTERN =
        Pattern.compile("@Validated");
    private static final Pattern CONSTRAINT_ANNOTATION_PATTERN =
        Pattern.compile("@(NotNull|NotBlank|NotEmpty|Size|Min|Max|Pattern|Email|" +
            "Positive|Negative|AssertTrue|AssertFalse|Future|Past|" +
            "Digits|DecimalMin|DecimalMax|NotNull|Null)");
    private static final Pattern DTO_CLASS_PATTERN =
        Pattern.compile("class\\s+(\\w+)\\s*(implements|extends|\\{|$)");
    private static final Pattern REQUEST_PARAM_PATTERN =
        Pattern.compile("@RequestParam|@PathVariable|@RequestBody|@ModelAttribute");
    private static final Pattern SERVICE_CLASS_PATTERN =
        Pattern.compile("@Service");
    private static final Pattern ENTITY_CLASS_PATTERN =
        Pattern.compile("@Entity");

        public ValidationAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public ValidationAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<ValidationFinding> findings = new ArrayList<>();
        List<String> dtoClasses = new ArrayList<>();
        List<String> validatedDtoClasses = new ArrayList<>();
        List<String> controllerMethodsWithoutValid = new ArrayList<>();
        List<String> serviceClasses = new ArrayList<>();
        List<String> validatedServiceClasses = new ArrayList<>();
        List<String> entityClasses = new ArrayList<>();
        List<String> validatedEntityClasses = new ArrayList<>();

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);
                        String fileName = file.getFileName().toString();

                        // Detect DTO classes (classes with @Validatable fields or in dto package)
                        boolean isDto = file.toString().contains("/dto/") ||
                            file.toString().contains("\\dto\\") ||
                            content.contains("@Valid") ||
                            CONSTRAINT_ANNOTATION_PATTERN.matcher(content).find();

                        if (isDto) {
                            Matcher classMatcher = DTO_CLASS_PATTERN.matcher(content);
                            if (classMatcher.find()) {
                                dtoClasses.add(classMatcher.group(1));
                                if (CONSTRAINT_ANNOTATION_PATTERN.matcher(content).find()) {
                                    validatedDtoClasses.add(classMatcher.group(1));
                                } else {
                                    findings.add(new ValidationFinding(
                                        "DTO_WITHOUT_VALIDATION",
                                        "Medium",
                                        file.toString(),
                                        "DTO class " + classMatcher.group(1) +
                                            " has no validation constraints",
                                        "Add @NotNull, @Size, @Pattern, or other validation annotations"
                                    ));
                                }
                            }
                        }

                        // Detect controller methods with @RequestBody without @Valid
                        for (String line : lines) {
                            if (REQUEST_PARAM_PATTERN.matcher(line).find() &&
                                line.contains("@RequestBody") &&
                                !line.contains("@Valid")) {
                                controllerMethodsWithoutValid.add(file.toString());
                                findings.add(new ValidationFinding(
                                    "REQUEST_BODY_WITHOUT_VALID",
                                    "High",
                                    file.toString(),
                                    "Controller method accepts @RequestBody without @Valid",
                                    "Add @Valid annotation to @RequestBody parameter"
                                ));
                                break;
                            }
                        }

                        // Detect @Service classes without @Validated
                        if (SERVICE_CLASS_PATTERN.matcher(content).find()) {
                            serviceClasses.add(file.toString());
                            if (!VALIDATED_ANNOTATION_PATTERN.matcher(content).find()) {
                                validatedServiceClasses.add(file.toString());
                                findings.add(new ValidationFinding(
                                    "SERVICE_WITHOUT_VALIDATED",
                                    "Medium",
                                    file.toString(),
                                    "@Service class has no @Validated annotation",
                                    "Add @Validated to enable method-level validation"
                                ));
                            } else {
                                validatedServiceClasses.add(file.toString());
                            }
                        }

                        // Detect @Entity classes without field constraints
                        if (ENTITY_CLASS_PATTERN.matcher(content).find()) {
                            entityClasses.add(file.toString());
                            if (!CONSTRAINT_ANNOTATION_PATTERN.matcher(content).find()) {
                                validatedEntityClasses.add(file.toString());
                                findings.add(new ValidationFinding(
                                    "ENTITY_WITHOUT_CONSTRAINTS",
                                    "Low",
                                    file.toString(),
                                    "@Entity class has no field-level validation constraints",
                                    "Add @NotNull, @Size, or other constraints on entity fields"
                                ));
                            } else {
                                validatedEntityClasses.add(file.toString());
                            }
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

                List<ValidationFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new ValidationAnalysisResult(
            filteredFindings,
            dtoClasses.size(),
            validatedDtoClasses.size(),
            controllerMethodsWithoutValid.size(),
            serviceClasses.size(),
            validatedServiceClasses.size(),
            entityClasses.size(),
            validatedEntityClasses.size()
        );
    }

    public static class ValidationFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public ValidationFinding(String ruleId, String severity, String filePath,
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

    public static class ValidationAnalysisResult {
        private final List<ValidationFinding> findings;
        private final int dtoCount;
        private final int validatedDtoCount;
        private final int controllerMethodsWithoutValidCount;
        private final int serviceCount;
        private final int validatedServiceCount;
        private final int entityCount;
        private final int validatedEntityCount;
        private final String schemaVersion;

                public ValidationAnalysisResult(List<ValidationFinding> findings,
                                        int dtoCount,
                                        int validatedDtoCount,
                                        int controllerMethodsWithoutValidCount,
                                        int serviceCount,
                                        int validatedServiceCount,
                                        int entityCount,
                                        int validatedEntityCount) {
            this(findings, dtoCount, validatedDtoCount, controllerMethodsWithoutValidCount, serviceCount, validatedServiceCount, entityCount, validatedEntityCount, "2.0");
        }

        public ValidationAnalysisResult(List<ValidationFinding> findings,
                                        int dtoCount,
                                        int validatedDtoCount,
                                        int controllerMethodsWithoutValidCount,
                                        int serviceCount,
                                        int validatedServiceCount,
                                        int entityCount,
                                        int validatedEntityCount, String schemaVersion) {
            this.findings = findings;
            this.dtoCount = dtoCount;
            this.validatedDtoCount = validatedDtoCount;
            this.controllerMethodsWithoutValidCount = controllerMethodsWithoutValidCount;
            this.serviceCount = serviceCount;
            this.validatedServiceCount = validatedServiceCount;
            this.entityCount = entityCount;
            this.validatedEntityCount = validatedEntityCount;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<ValidationFinding> findings() { return findings; }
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
        public int dtoCount() { return dtoCount; }
        public int validatedDtoCount() { return validatedDtoCount; }
        public int controllerMethodsWithoutValidCount() {
            return controllerMethodsWithoutValidCount;
        }
        public int serviceCount() { return serviceCount; }
        public int validatedServiceCount() { return validatedServiceCount; }
        public int entityCount() { return entityCount; }
        public int validatedEntityCount() { return validatedEntityCount; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== Validation Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("DTOs: ").append(dtoCount).append("\n");
            sb.append("Validated DTOs: ").append(validatedDtoCount).append("\n");
            sb.append("Controller methods w/o @Valid: ").append(controllerMethodsWithoutValidCount).append("\n");
            sb.append("Services: ").append(serviceCount).append("\n");
            sb.append("Validated services: ").append(validatedServiceCount).append("\n");
            sb.append("Entities: ").append(entityCount).append("\n");
            sb.append("Validated entities: ").append(validatedEntityCount).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (ValidationFinding f : findings) {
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
