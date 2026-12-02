package com.backendmcp.verification;

import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.vaadin.VaadinView;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY, getterVisibility = JsonAutoDetect.Visibility.NONE, isGetterVisibility = JsonAutoDetect.Visibility.NONE)
public record EndpointViewMapping(
    String schemaVersion,
    ControllerEndpoint endpoint,
    VaadinView view,
    MappingStatus status,
    String confidence,
    String ruleId,
    List<String> evidence,
    Map<String, String> metadata
) {
    public static final String SCHEMA_V2 = "2.0";

    public EndpointViewMapping {
        if (schemaVersion == null || schemaVersion.isBlank()) schemaVersion = SCHEMA_V2;
        if (confidence == null || confidence.isBlank()) confidence = "HIGH";
        if (ruleId == null || ruleId.isBlank()) ruleId = status == null ? "ENDPOINT_VIEW_MAPPING" : "ENDPOINT_VIEW_" + status.name();
        if (evidence == null) evidence = List.of(); else evidence = List.copyOf(evidence);
        if (metadata == null) metadata = Map.of(); else metadata = Map.copyOf(metadata);
    }

    public EndpointViewMapping(ControllerEndpoint endpoint, VaadinView view, MappingStatus status) {
        this(SCHEMA_V2, endpoint, view, status, "HIGH", status == null ? "ENDPOINT_VIEW_MAPPING" : "ENDPOINT_VIEW_" + status.name(), List.of(), Map.of());
    }

    @JsonProperty("schemaVersion") public String schemaVersion() { return schemaVersion; }

    public boolean isMatched() {
        return status == MappingStatus.MATCHED;
    }

    public boolean hasIssue() {
        return status == MappingStatus.MISSING_VIEW ||
               status == MappingStatus.MISSING_ENDPOINT;
    }

    public String getPath() {
        if (endpoint != null) return endpoint.path();
        if (view != null) return view.routePath();
        return "unknown";
    }

    public String getDescription() {
        if (status == null) return "Unknown";
        return switch (status) {
            case MATCHED -> "Matched: " + endpoint.httpMethod() + " " + endpoint.path() + " <-> " + view.viewClass();
            case MISSING_VIEW -> "Missing view for: " + endpoint.httpMethod() + " " + endpoint.path();
            case MISSING_ENDPOINT -> "Missing endpoint for view: " + view.viewClass() + " (" + view.routePath() + ")";
            case API_ONLY -> "API-only endpoint: " + endpoint.httpMethod() + " " + endpoint.path();
            case STATIC_VIEW -> "Static view (no backend): " + view.viewClass();
        };
    }
}
