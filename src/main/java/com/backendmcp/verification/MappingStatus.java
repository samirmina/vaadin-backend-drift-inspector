package com.backendmcp.verification;

import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.vaadin.VaadinView;

public enum MappingStatus {
    MATCHED,           // Endpoint and view both exist and match
    MISSING_VIEW,      // Backend endpoint exists but no corresponding view
    MISSING_ENDPOINT,  // Vaadin view exists but no corresponding backend endpoint
    API_ONLY,          // Backend endpoint is API-only, no view needed
    STATIC_VIEW        // Vaadin view is static, no backend endpoint needed
}