package com.backendmcp.verification;

import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.vaadin.VaadinView;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class EndpointViewMappingTest {

    private ControllerEndpoint createEndpoint(String path, String method, String className) {
        return new ControllerEndpoint(
            className, "testMethod", method, path, "returnType",
            List.of(), List.of(), List.of(), "testService",
            List.of(), List.of(), null, null, List.of(), List.of()
        );
    }

    private VaadinView createView(String routePath, String viewClass) {
        return new VaadinView(
            viewClass, routePath, List.of(), List.of(), List.of(), List.of(),
            List.of(), List.of(), false, false
        );
    }

    @Test
    void matchedMapping_isMatched() {
        ControllerEndpoint endpoint = createEndpoint("/users", "GET", "UserController");
        VaadinView view = createView("/users", "UserView");
        
        EndpointViewMapping mapping = new EndpointViewMapping(endpoint, view, MappingStatus.MATCHED);

        assertThat(mapping.isMatched()).isTrue();
        assertThat(mapping.hasIssue()).isFalse();
    }

    @Test
    void missingViewMapping_hasIssue() {
        ControllerEndpoint endpoint = createEndpoint("/users", "GET", "UserController");
        
        EndpointViewMapping mapping = new EndpointViewMapping(endpoint, null, MappingStatus.MISSING_VIEW);

        assertThat(mapping.isMatched()).isFalse();
        assertThat(mapping.hasIssue()).isTrue();
    }

    @Test
    void missingEndpointMapping_hasIssue() {
        VaadinView view = createView("/users", "UserView");
        
        EndpointViewMapping mapping = new EndpointViewMapping(null, view, MappingStatus.MISSING_ENDPOINT);

        assertThat(mapping.isMatched()).isFalse();
        assertThat(mapping.hasIssue()).isTrue();
    }

    @Test
    void apiOnlyMapping_notMatchedNotIssue() {
        ControllerEndpoint endpoint = createEndpoint("/api/users", "GET", "UserController");
        
        EndpointViewMapping mapping = new EndpointViewMapping(endpoint, null, MappingStatus.API_ONLY);

        assertThat(mapping.isMatched()).isFalse();
        assertThat(mapping.hasIssue()).isFalse();
    }

    @Test
    void staticViewMapping_notMatchedNotIssue() {
        VaadinView view = createView("/about", "AboutView");
        
        EndpointViewMapping mapping = new EndpointViewMapping(null, view, MappingStatus.STATIC_VIEW);

        assertThat(mapping.isMatched()).isFalse();
        assertThat(mapping.hasIssue()).isFalse();
    }

    @Test
    void getPath_fromEndpoint_returnsEndpointPath() {
        ControllerEndpoint endpoint = createEndpoint("/users", "GET", "UserController");
        
        EndpointViewMapping mapping = new EndpointViewMapping(endpoint, null, MappingStatus.MATCHED);

        assertThat(mapping.getPath()).isEqualTo("/users");
    }

    @Test
    void getPath_fromView_returnsViewRoutePath() {
        VaadinView view = createView("/users", "UserView");
        
        EndpointViewMapping mapping = new EndpointViewMapping(null, view, MappingStatus.MATCHED);

        assertThat(mapping.getPath()).isEqualTo("/users");
    }

    @Test
    void getPath_unknown_returnsUnknown() {
        EndpointViewMapping mapping = new EndpointViewMapping(null, null, MappingStatus.MATCHED);

        assertThat(mapping.getPath()).isEqualTo("unknown");
    }

    @Test
    void getDescription_matched_returnsFormattedString() {
        ControllerEndpoint endpoint = createEndpoint("/users", "GET", "UserController");
        VaadinView view = createView("/users", "UserView");
        
        EndpointViewMapping mapping = new EndpointViewMapping(endpoint, view, MappingStatus.MATCHED);

        String desc = mapping.getDescription();

        assertThat(desc).contains("Matched:");
        assertThat(desc).contains("GET /users");
        assertThat(desc).contains("UserView");
    }

    @Test
    void getDescription_missingView_returnsFormattedString() {
        ControllerEndpoint endpoint = createEndpoint("/users", "GET", "UserController");
        
        EndpointViewMapping mapping = new EndpointViewMapping(endpoint, null, MappingStatus.MISSING_VIEW);

        String desc = mapping.getDescription();

        assertThat(desc).contains("Missing view for:");
        assertThat(desc).contains("GET /users");
    }

    @Test
    void getDescription_missingEndpoint_returnsFormattedString() {
        VaadinView view = createView("/users", "UserView");
        
        EndpointViewMapping mapping = new EndpointViewMapping(null, view, MappingStatus.MISSING_ENDPOINT);

        String desc = mapping.getDescription();

        assertThat(desc).contains("Missing endpoint for view:");
        assertThat(desc).contains("UserView");
        assertThat(desc).contains("/users");
    }

    @Test
    void getDescription_apiOnly_returnsFormattedString() {
        ControllerEndpoint endpoint = createEndpoint("/api/users", "GET", "UserController");
        
        EndpointViewMapping mapping = new EndpointViewMapping(endpoint, null, MappingStatus.API_ONLY);

        String desc = mapping.getDescription();

        assertThat(desc).contains("API-only endpoint:");
        assertThat(desc).contains("GET /api/users");
    }

    @Test
    void getDescription_staticView_returnsFormattedString() {
        VaadinView view = createView("/about", "AboutView");
        
        EndpointViewMapping mapping = new EndpointViewMapping(null, view, MappingStatus.STATIC_VIEW);

        String desc = mapping.getDescription();

        assertThat(desc).contains("Static view (no backend):");
        assertThat(desc).contains("AboutView");
    }
}