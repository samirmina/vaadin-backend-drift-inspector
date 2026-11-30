package com.backendmcp.verification;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;
import com.backendmcp.vaadin.NavigationItem;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Cross-tier verification between backend endpoints and frontend views.
 * Ensures every backend endpoint has a corresponding UI view and vice versa.
 */
public class CrossTierVerifier {

    private final BackendModel backendModel;
    private final VaadinModel vaadinModel;

    public CrossTierVerifier(BackendModel backendModel, VaadinModel vaadinModel) {
        this.backendModel = backendModel;
        this.vaadinModel = vaadinModel;
    }

    public CrossTierVerificationReport verify() {
        return verify(null);
    }

    public CrossTierVerificationReport verify(com.backendmcp.config.DriftInspectorConfig config) {
        List<EndpointViewMapping> mappings = new ArrayList<>();
        List<VerificationIssue> issues = new ArrayList<>();

        // Build lookup maps
        Map<String, ControllerEndpoint> backendEndpoints = backendModel.endpoints().stream()
            .collect(Collectors.toMap(ControllerEndpoint::path, e -> e, (a, b) -> a));
        
        Map<String, VaadinView> vaadinViews = vaadinModel.views().stream()
            .collect(Collectors.toMap(VaadinView::routePath, v -> v, (a, b) -> a));

        // Check each backend endpoint for corresponding view
        for (ControllerEndpoint endpoint : backendModel.endpoints()) {
            String normalizedPath = normalizePath(endpoint.path());
            VaadinView matchingView = findMatchingView(normalizedPath, vaadinViews);
            
            if (matchingView != null) {
                mappings.add(new EndpointViewMapping(endpoint, matchingView, MappingStatus.MATCHED));
            } else {
                // Check if it's an API-only endpoint (no UI needed)
                if (isApiOnlyEndpoint(endpoint)) {
                    mappings.add(new EndpointViewMapping(endpoint, null, MappingStatus.API_ONLY));
                } else {
                    mappings.add(new EndpointViewMapping(endpoint, null, MappingStatus.MISSING_VIEW));
                    issues.add(new VerificationIssue(
                        VerificationIssue.Type.MISSING_VIEW_FOR_ENDPOINT,
                        "Backend endpoint has no corresponding Vaadin view",
                        endpoint.path(),
                        endpoint.httpMethod() + " " + endpoint.path(),
                        VerificationIssue.Severity.HIGH,
                        "HIGH",
                        "CROSS_TIER_MISSING_VIEW",
                        List.of("endpoint=" + endpoint.httpMethod() + " " + endpoint.path(),
                                "controller=" + endpoint.controllerClass()),
                        Map.of("httpMethod", endpoint.httpMethod(), "controllerClass", endpoint.controllerClass())
                    ));
                }
            }
        }

        // Check each Vaadin view for corresponding backend endpoint
        for (VaadinView view : vaadinModel.views()) {
            if (view.routePath() == null || view.routePath().isEmpty()) {
                continue; // Skip views without routes
            }
            
            String normalizedRoute = normalizePath(view.routePath());
            ControllerEndpoint matchingEndpoint = findMatchingEndpoint(normalizedRoute, backendEndpoints);
            
            if (matchingEndpoint == null) {
                // Check if it's a static view (no backend needed)
                if (isStaticView(view)) {
                    mappings.add(new EndpointViewMapping(null, view, MappingStatus.STATIC_VIEW));
                } else {
                    mappings.add(new EndpointViewMapping(null, view, MappingStatus.MISSING_ENDPOINT));
                    issues.add(new VerificationIssue(
                        VerificationIssue.Type.MISSING_ENDPOINT_FOR_VIEW,
                        "Vaadin view has no corresponding backend endpoint",
                        view.routePath(),
                        view.viewClass(),
                        VerificationIssue.Severity.MEDIUM,
                        "MEDIUM",
                        "CROSS_TIER_MISSING_ENDPOINT",
                        List.of("view=" + view.viewClass(), "route=" + view.routePath()),
                        Map.of("viewClass", view.viewClass(), "routePath", view.routePath())
                    ));
                }
            }
        }

        // Check navigation consistency
        checkNavigationConsistency(issues);

        // Check security consistency
        checkSecurityConsistency(mappings, issues);

        // Check parameter consistency
        checkParameterConsistency(mappings, issues);

        List<VerificationIssue> filtered = com.backendmcp.model.FindingFilter.filter(
                issues,
                i -> i.severity() == null ? null : i.severity().name(),
                VerificationIssue::confidence,
                VerificationIssue::ruleId,
                config);
        return new CrossTierVerificationReport(mappings, filtered, backendModel, vaadinModel);
    }

    private String normalizePath(String path) {
        if (path == null) return "";
        // Remove leading/trailing slashes, normalize
        String normalized = path.replaceAll("^/+", "").replaceAll("/+$", "");
        // Replace path variables with placeholder
        normalized = normalized.replaceAll("\\{[^}]+\\}", "{param}");
        normalized = normalized.replaceAll(":[^/]+", "{param}");
        return normalized.toLowerCase();
    }

    private VaadinView findMatchingView(String normalizedEndpointPath, Map<String, VaadinView> views) {
        // Exact match
        if (views.containsKey(normalizedEndpointPath)) {
            return views.get(normalizedEndpointPath);
        }
        
        // Try without leading slash
        String withoutSlash = normalizedEndpointPath.replaceFirst("^/", "");
        if (views.containsKey(withoutSlash)) {
            return views.get(withoutSlash);
        }
        
        // Try prefix match for nested routes
        for (Map.Entry<String, VaadinView> entry : views.entrySet()) {
            String viewPath = normalizePath(entry.getKey());
            if (viewPath.equals(normalizedEndpointPath) || 
                normalizedEndpointPath.startsWith(viewPath + "/") ||
                viewPath.startsWith(normalizedEndpointPath + "/")) {
                return entry.getValue();
            }
        }
        
        return null;
    }

    private ControllerEndpoint findMatchingEndpoint(String normalizedViewPath, Map<String, ControllerEndpoint> endpoints) {
        // Exact match
        if (endpoints.containsKey(normalizedViewPath)) {
            return endpoints.get(normalizedViewPath);
        }
        
        // Try prefix match
        for (Map.Entry<String, ControllerEndpoint> entry : endpoints.entrySet()) {
            String endpointPath = normalizePath(entry.getKey());
            if (endpointPath.equals(normalizedViewPath) ||
                normalizedViewPath.startsWith(endpointPath + "/") ||
                endpointPath.startsWith(normalizedViewPath + "/")) {
                return entry.getValue();
            }
        }
        
        return null;
    }

    private boolean isApiOnlyEndpoint(ControllerEndpoint endpoint) {
        String path = endpoint.path().toLowerCase();
        return path.startsWith("/api/") || 
               path.startsWith("/actuator/") ||
               path.startsWith("/swagger") ||
               path.startsWith("/openapi") ||
               path.contains("/v1/") || path.contains("/v2/") || path.contains("/v3/") ||
               endpoint.httpMethod().equals("DELETE") || // DELETE often API-only
               hasAnnotation(endpoint, "RestController");
    }

    private boolean isStaticView(VaadinView view) {
        // Views with no injected services and no binder/grid are likely static
        // but also check for known static routes
        if (!view.injectedServices().isEmpty() || 
            !view.binderFields().isEmpty() || 
            !view.gridFields().isEmpty()) {
            return false;
        }
        
        String route = view.routePath();
        if (route == null || route.isEmpty()) {
            return false;
        }
        
        // Common static routes
        String normalized = route.toLowerCase().replaceAll("^/+", "").replaceAll("/+$", "");
        return normalized.equals("about") || 
               normalized.equals("contact") || 
               normalized.equals("home") || 
               normalized.equals("index") ||
               normalized.equals("login") ||
               normalized.equals("help") ||
               normalized.equals("privacy") ||
               normalized.equals("terms");
    }

    private boolean hasAnnotation(ControllerEndpoint endpoint, String annotation) {
        return endpoint.methodAnnotations().stream()
            .anyMatch(a -> a.contains(annotation)) ||
            endpoint.classAnnotations().stream()
            .anyMatch(a -> a.contains(annotation));
    }

    private void checkNavigationConsistency(List<VerificationIssue> issues) {
        Set<String> viewRoutes = vaadinModel.views().stream()
            .map(VaadinView::routePath)
            .filter(Objects::nonNull)
            .filter(s -> !s.isEmpty())
            .collect(Collectors.toSet());

        for (NavigationItem nav : vaadinModel.navigation()) {
            String target = nav.route();
            if (target != null && !target.isEmpty() && !target.startsWith("http")) {
                String normalizedTarget = normalizePath(target);
                boolean found = viewRoutes.stream()
                    .map(this::normalizePath)
                    .anyMatch(normalizedTarget::equals);
                
                if (!found) {
                    issues.add(new VerificationIssue(
                        VerificationIssue.Type.NAVIGATION_TARGET_MISSING,
                        "Navigation target has no corresponding view",
                        target,
                        nav.viewClass() + " -> " + target,
                        VerificationIssue.Severity.MEDIUM,
                        "MEDIUM",
                        "CROSS_TIER_NAVIGATION_TARGET_MISSING",
                        List.of("navigationView=" + nav.viewClass(), "target=" + target),
                        Map.of("viewClass", nav.viewClass(), "target", target)
                    ));
                }
            }
        }
    }

    private void checkSecurityConsistency(List<EndpointViewMapping> mappings, List<VerificationIssue> issues) {
        for (EndpointViewMapping mapping : mappings) {
            if (mapping.endpoint() != null && mapping.view() != null) {
                ControllerEndpoint endpoint = mapping.endpoint();
                VaadinView view = mapping.view();
                
                // Check if endpoint requires auth but view doesn't
                boolean endpointSecured = endpoint.methodAnnotations().stream()
                    .anyMatch(a -> a.contains("PreAuthorize") || a.contains("Secured") || a.contains("RolesAllowed")) ||
                    endpoint.classAnnotations().stream()
                    .anyMatch(a -> a.contains("PreAuthorize") || a.contains("Secured") || a.contains("RolesAllowed"));
                
                boolean viewSecured = view.securityAnnotations().stream()
                    .anyMatch(a -> a.contains("RolesAllowed") || a.contains("PermitAll") || a.contains("AnonymousAllowed"));
                
                if (endpointSecured && !viewSecured) {
                    issues.add(new VerificationIssue(
                        VerificationIssue.Type.SECURITY_MISMATCH,
                        "Backend endpoint secured but frontend view missing security annotations",
                        endpoint.path(),
                        endpoint.httpMethod() + " " + endpoint.path() + " vs " + view.viewClass(),
                        VerificationIssue.Severity.HIGH,
                        "HIGH",
                        "CROSS_TIER_SECURITY_MISMATCH",
                        List.of("endpoint=" + endpoint.httpMethod() + " " + endpoint.path(),
                                "view=" + view.viewClass()),
                        Map.of("viewClass", view.viewClass(), "httpMethod", endpoint.httpMethod())
                    ));
                }
                
                // Check roles consistency
                Set<String> endpointRoles = extractRoles(endpoint.methodAnnotations());
                endpointRoles.addAll(extractRoles(endpoint.classAnnotations()));
                Set<String> viewRoles = extractRoles(view.securityAnnotations());
                
                if (!endpointRoles.isEmpty() && !viewRoles.isEmpty()) {
                    Set<String> missingInView = new HashSet<>(endpointRoles);
                    missingInView.removeAll(viewRoles);
                    if (!missingInView.isEmpty()) {
                        issues.add(new VerificationIssue(
                            VerificationIssue.Type.ROLE_MISMATCH,
                            "Backend roles not reflected in frontend view",
                            endpoint.path(),
                            "Endpoint roles: " + endpointRoles + ", View roles: " + viewRoles,
                            VerificationIssue.Severity.MEDIUM,
                            "MEDIUM",
                            "CROSS_TIER_ROLE_MISMATCH",
                            List.of("endpoint=" + endpoint.httpMethod() + " " + endpoint.path(),
                                    "view=" + view.viewClass(),
                                    "endpointRoles=" + endpointRoles,
                                    "viewRoles=" + viewRoles),
                            Map.of("viewClass", view.viewClass(), "httpMethod", endpoint.httpMethod())
                        ));
                    }
                }
            }
        }
    }

    private Set<String> extractRoles(List<String> annotations) {
        Set<String> roles = new HashSet<>();
        for (String ann : annotations) {
            if (ann.contains("RolesAllowed") || ann.contains("PreAuthorize")) {
                // Extract role names from annotation
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"([^\"]+)\"").matcher(ann);
                while (m.find()) {
                    roles.add(m.group(1));
                }
            }
        }
        return roles;
    }

    private void checkParameterConsistency(List<EndpointViewMapping> mappings, List<VerificationIssue> issues) {
        for (EndpointViewMapping mapping : mappings) {
            if (mapping.endpoint() != null && mapping.view() != null) {
                ControllerEndpoint endpoint = mapping.endpoint();
                VaadinView view = mapping.view();
                
                // Check if endpoint has path variables that should be in view
                Set<String> endpointPathVars = extractPathVariables(endpoint.path());
                if (!endpointPathVars.isEmpty()) {
                    // View should have corresponding binder fields or parameters
                    Set<String> viewFields = new HashSet<>();
                    viewFields.addAll(view.binderFields());
                    viewFields.addAll(view.gridFields());
                    
                    for (String pathVar : endpointPathVars) {
                        if (!viewFields.contains(pathVar) && !viewFields.contains(pathVar.toLowerCase())) {
                            issues.add(new VerificationIssue(
                                VerificationIssue.Type.PATH_VARIABLE_MISMATCH,
                                "Endpoint path variable not found in view binder/grid fields",
                                endpoint.path(),
                                "Path variable: " + pathVar,
                                VerificationIssue.Severity.MEDIUM,
                                "MEDIUM",
                                "CROSS_TIER_PATH_VARIABLE_MISMATCH",
                                List.of("endpoint=" + endpoint.httpMethod() + " " + endpoint.path(),
                                        "view=" + view.viewClass(),
                                        "pathVariable=" + pathVar),
                                Map.of("viewClass", view.viewClass(), "httpMethod", endpoint.httpMethod(),
                                        "pathVariable", pathVar)
                            ));
                        }
                    }
                }
            }
        }
    }

    private Set<String> extractPathVariables(String path) {
        Set<String> vars = new HashSet<>();
        if (path == null) return vars;
        
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\{([^}]+)\\}").matcher(path);
        while (m.find()) {
            vars.add(m.group(1));
        }
        m = java.util.regex.Pattern.compile(":([^/]+)").matcher(path);
        while (m.find()) {
            vars.add(m.group(1));
        }
        return vars;
    }

    public static class Builder {
        private BackendModel backendModel;
        private VaadinModel vaadinModel;
        private com.backendmcp.config.DriftInspectorConfig config;

        public Builder backendModel(BackendModel model) {
            this.backendModel = model;
            return this;
        }

        public Builder vaadinModel(VaadinModel model) {
            this.vaadinModel = model;
            return this;
        }

        public Builder config(com.backendmcp.config.DriftInspectorConfig config) {
            this.config = config;
            return this;
        }

        public CrossTierVerificationReport verify() {
            return build().verify(config);
        }

        public CrossTierVerifier build() {
            if (backendModel == null || vaadinModel == null) {
                throw new IllegalStateException("Both backendModel and vaadinModel required");
            }
            return new CrossTierVerifier(backendModel, vaadinModel);
        }
    }
}