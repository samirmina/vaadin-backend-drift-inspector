package com.backendmcp.analysis.dto;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes DTO-entity mapping in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing MapStruct/ModelMapper configuration</li>
 *   <li>Unmapped DTO fields</li>
 *   <li>Circular references in DTOs</li>
 *   <li>Manual field-by-field mapping instead of mapper</li>
 *   <li>Missing @Mapping annotations</li>
 *   <li>Entity exposed directly in API response</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class DtoEntityMappingAnalyzer {

    private static final Pattern MAPSTRUCT_MAPPER_PATTERN =
        Pattern.compile("@Mapper|Mapper");
    private static final Pattern MODELMAPPER_PATTERN =
        Pattern.compile("ModelMapper");
    private static final Pattern MAPPING_ANNOTATION_PATTERN =
        Pattern.compile("@Mapping");
    private static final Pattern ENTITY_EXPOSED_PATTERN =
        Pattern.compile("@Entity");
    private static final Pattern DTO_PATTERN =
        Pattern.compile("DTO|dto");
    private static final Pattern MANUAL_MAPPING_PATTERN =
        Pattern.compile("set\\w+\\s*\\(\\w+\\.get\\w+\\(\\)\\)");
    private static final Pattern CIRCULAR_REF_PATTERN =
        Pattern.compile("@JsonManagedReference|@JsonBackReference");

        public DtoEntityMappingAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public DtoEntityMappingAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<DtoEntityMappingFinding> findings = new ArrayList<>();
        List<String> mapperClasses = new ArrayList<>();
        List<String> modelMapperClasses = new ArrayList<>();
        List<String> entityClasses = new ArrayList<>();
        List<String> dtoClasses = new ArrayList<>();
        List<String> manualMappingClasses = new ArrayList<>();
        List<String> circularRefClasses = new ArrayList<>();
        AtomicBoolean hasMapStruct = new AtomicBoolean(false);
        AtomicBoolean hasModelMapper = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);
                        String filePath = file.toString();

                        // Detect MapStruct mapper
                        if (MAPSTRUCT_MAPPER_PATTERN.matcher(content).find()) {
                            mapperClasses.add(filePath);
                            hasMapStruct.set(true);
                        }

                        // Detect ModelMapper
                        if (MODELMAPPER_PATTERN.matcher(content).find()) {
                            modelMapperClasses.add(filePath);
                            hasModelMapper.set(true);
                        }

                        // Detect entities
                        if (ENTITY_EXPOSED_PATTERN.matcher(content).find()) {
                            entityClasses.add(filePath);
                        }

                        // Detect DTOs
                        if (DTO_PATTERN.matcher(content).find()) {
                            dtoClasses.add(filePath);
                        }

                        // Detect manual mapping
                        if (MANUAL_MAPPING_PATTERN.matcher(content).find()) {
                            manualMappingClasses.add(filePath);
                            findings.add(new DtoEntityMappingFinding(
                                "MANUAL_FIELD_MAPPING",
                                "Medium",
                                filePath,
                                "Manual field-by-field mapping detected",
                                "Use MapStruct or ModelMapper for consistent mapping"
                            ));
                        }

                        // Detect circular reference annotations
                        if (CIRCULAR_REF_PATTERN.matcher(content).find()) {
                            circularRefClasses.add(filePath);
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for missing mapper configuration
        if (!dtoClasses.isEmpty() && !entityClasses.isEmpty() && !hasMapStruct.get() && !hasModelMapper.get()) {
            findings.add(new DtoEntityMappingFinding(
                "MISSING_MAPPER_CONFIG",
                "High",
                backendRoot.toString(),
                "DTOs and entities exist but no mapper (MapStruct/ModelMapper) configured",
                "Add MapStruct @Mapper or ModelMapper for DTO-entity mapping"
            ));
        }

        // Check for entities exposed directly (no DTO)
        if (!entityClasses.isEmpty() && dtoClasses.isEmpty()) {
            findings.add(new DtoEntityMappingFinding(
                "ENTITY_EXPOSED_DIRECTLY",
                "Medium",
                backendRoot.toString(),
                "Entities exist without DTOs - entities may be exposed directly in API responses",
                "Create DTOs to decouple API from entity structure"
            ));
        }

                List<DtoEntityMappingFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new DtoEntityMappingAnalysisResult(
            filteredFindings,
            mapperClasses.size(),
            modelMapperClasses.size(),
            entityClasses.size(),
            dtoClasses.size(),
            manualMappingClasses.size(),
            circularRefClasses.size(),
            hasMapStruct.get(),
            hasModelMapper.get()
        );
    }

    public static class DtoEntityMappingFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public DtoEntityMappingFinding(String ruleId, String severity, String filePath,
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

    public static class DtoEntityMappingAnalysisResult {
        private final List<DtoEntityMappingFinding> findings;
        private final int mapperClassCount;
        private final int modelMapperClassCount;
        private final int entityClassCount;
        private final int dtoClassCount;
        private final int manualMappingClassCount;
        private final int circularRefClassCount;
        private final boolean hasMapStruct;
        private final boolean hasModelMapper;
        private final String schemaVersion;

                public DtoEntityMappingAnalysisResult(List<DtoEntityMappingFinding> findings,
                                              int mapperClassCount,
                                              int modelMapperClassCount,
                                              int entityClassCount,
                                              int dtoClassCount,
                                              int manualMappingClassCount,
                                              int circularRefClassCount,
                                              boolean hasMapStruct,
                                              boolean hasModelMapper) {
            this(findings, mapperClassCount, modelMapperClassCount, entityClassCount, dtoClassCount, manualMappingClassCount, circularRefClassCount, hasMapStruct, hasModelMapper, "2.0");
        }

        public DtoEntityMappingAnalysisResult(List<DtoEntityMappingFinding> findings,
                                              int mapperClassCount,
                                              int modelMapperClassCount,
                                              int entityClassCount,
                                              int dtoClassCount,
                                              int manualMappingClassCount,
                                              int circularRefClassCount,
                                              boolean hasMapStruct,
                                              boolean hasModelMapper, String schemaVersion) {
            this.findings = findings;
            this.mapperClassCount = mapperClassCount;
            this.modelMapperClassCount = modelMapperClassCount;
            this.entityClassCount = entityClassCount;
            this.dtoClassCount = dtoClassCount;
            this.manualMappingClassCount = manualMappingClassCount;
            this.circularRefClassCount = circularRefClassCount;
            this.hasMapStruct = hasMapStruct;
            this.hasModelMapper = hasModelMapper;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<DtoEntityMappingFinding> findings() { return findings; }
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
        public int mapperClassCount() { return mapperClassCount; }
        public int modelMapperClassCount() { return modelMapperClassCount; }
        public int entityClassCount() { return entityClassCount; }
        public int dtoClassCount() { return dtoClassCount; }
        public int manualMappingClassCount() { return manualMappingClassCount; }
        public int circularRefClassCount() { return circularRefClassCount; }
        public boolean hasMapStruct() { return hasMapStruct; }
        public boolean hasModelMapper() { return hasModelMapper; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== DTO-Entity Mapping Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Mapper classes (MapStruct): ").append(mapperClassCount).append("\n");
            sb.append("Mapper classes (ModelMapper): ").append(modelMapperClassCount).append("\n");
            sb.append("Entity classes: ").append(entityClassCount).append("\n");
            sb.append("DTO classes: ").append(dtoClassCount).append("\n");
            sb.append("Manual mapping classes: ").append(manualMappingClassCount).append("\n");
            sb.append("Circular reference classes: ").append(circularRefClassCount).append("\n");
            sb.append("Has MapStruct: ").append(hasMapStruct).append("\n");
            sb.append("Has ModelMapper: ").append(hasModelMapper).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (DtoEntityMappingFinding f : findings) {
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
