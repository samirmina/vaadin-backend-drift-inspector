package com.backendmcp.verification;

import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.vaadin.VaadinView;

public record EndpointViewMapping(
    ControllerEndpoint endpoint,
    VaadinView view,
    MappingStatus status
) {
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
        return switch (status) {
            case MATCHED -> "Matched: " + endpoint.httpMethod() + " " + endpoint.path() + " <-> " + view.viewClass();
            case MISSING_VIEW -> "Missing view for: " + endpoint.httpMethod() + " " + endpoint.path();
            case MISSING_ENDPOINT -> "Missing endpoint for view: " + view.viewClass() + " (" + view.routePath() + ")";
            case API_ONLY -> "API-only endpoint: " + endpoint.httpMethod() + " " + endpoint.path();
            case STATIC_VIEW -> "Static view (no backend): " + view.viewClass();
            default -> "Unknown";
        };
    }
}