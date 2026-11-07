package com.backendmcp.config;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

public record DriftInspectorConfig(
    @JsonProperty("exclude") ExcludeConfig exclude,
    @JsonProperty("severity") Map<String, String> severityOverrides,
    @JsonProperty("output") OutputConfig output,
    @JsonProperty("annotation") AnnotationConfig annotation
) {
    public static DriftInspectorConfig defaults() {
        return new DriftInspectorConfig(
            new ExcludeConfig(
                List.of(
                    "**/health/**",
                    "**/actuator/**",
                    "**/metrics/**",
                    "**/swagger/**",
                    "**/api-docs/**",
                    "**/h2-console/**"
                ),
                List.of("count*", "findById", "findAll*", "search", "exists*"),
                List.of("version", "createdAt", "updatedAt", "password", "secret", "token")
            ),
            Map.of(
                "CONTROLLER_ENDPOINT", "HIGH",
                "SERVICE_METHOD", "MEDIUM",
                "ENTITY_FIELD", "MEDIUM",
                "ORPHANED_BINDING", "CRITICAL"
            ),
            new OutputConfig("drift-report.json", "JSON", true),
            new AnnotationConfig(true, "com.backendmcp.annotation.NeedsVaadinView")
        );
    }
    
    public record ExcludeConfig(
        @JsonProperty("paths") List<String> paths,
        @JsonProperty("methods") List<String> methods,
        @JsonProperty("fields") List<String> fields
    ) {}
    
    public record OutputConfig(
        @JsonProperty("file") String file,
        @JsonProperty("format") String format,
        @JsonProperty("prettyPrint") boolean prettyPrint
    ) {}
    
    public record AnnotationConfig(
        @JsonProperty("enabled") boolean enabled,
        @JsonProperty("className") String className
    ) {}
}
