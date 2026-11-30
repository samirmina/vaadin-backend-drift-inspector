package com.backendmcp.analysis;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.model.*;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class OpenApiDriftAnalyzer {

    private static final Pattern PATH_VARIABLE_PATTERN = Pattern.compile("\\{([^}]+)\\}");

    public List<OpenApiDrift> analyze(BackendModel backendModel, OpenApiSpec openApiSpec, VaadinModel vaadinModel) {
        return analyze(backendModel, openApiSpec, vaadinModel, null);
    }

    public List<OpenApiDrift> analyze(BackendModel backendModel, OpenApiSpec openApiSpec, VaadinModel vaadinModel,
                                      com.backendmcp.config.DriftInspectorConfig config) {
        List<OpenApiDrift> drifts = new ArrayList<>();

        // Build lookup maps
        Map<String, ControllerEndpoint> controllerByPath = buildControllerPathMap(backendModel);
        Map<String, OpenApiEndpoint> openApiByPath = buildOpenApiPathMap(openApiSpec);
        Map<String, VaadinView> vaadinByPath = buildVaadinPathMap(vaadinModel);

        // Check controller endpoints vs OpenAPI
        checkControllerVsOpenApi(controllerByPath, openApiByPath, drifts);
        
        // Check OpenAPI vs controller endpoints
        checkOpenApiVsController(controllerByPath, openApiByPath, drifts);

        // Check Vaadin views vs OpenAPI
        checkVaadinVsOpenApi(vaadinByPath, openApiByPath, drifts);

        // Check OpenAPI vs Vaadin views
        checkOpenApiVsVaadin(vaadinByPath, openApiByPath, drifts);

        // Check path variable consistency
        checkPathVariableConsistency(controllerByPath, openApiByPath, drifts);

        return com.backendmcp.model.FindingFilter.filter(
                drifts,
                d -> d.severity().name(),
                OpenApiDrift::confidence,
                OpenApiDrift::ruleId,
                config);
    }

    private Map<String, ControllerEndpoint> buildControllerPathMap(BackendModel backendModel) {
        Map<String, ControllerEndpoint> map = new HashMap<>();
        for (ControllerEndpoint endpoint : backendModel.endpoints()) {
            String key = endpoint.httpMethod() + " " + normalizePath(endpoint.path());
            map.put(key, endpoint);
        }
        return map;
    }

    private Map<String, OpenApiEndpoint> buildOpenApiPathMap(OpenApiSpec openApiSpec) {
        Map<String, OpenApiEndpoint> map = new HashMap<>();
        for (OpenApiEndpoint endpoint : openApiSpec.endpoints()) {
            String key = endpoint.httpMethod() + " " + normalizePath(endpoint.path());
            map.put(key, endpoint);
        }
        return map;
    }

    private Map<String, VaadinView> buildVaadinPathMap(VaadinModel vaadinModel) {
        Map<String, VaadinView> map = new HashMap<>();
        for (VaadinView view : vaadinModel.views()) {
            String normalizedPath = normalizePath(view.routePath());
            map.put(normalizedPath, view);
        }
        return map;
    }

    private String normalizePath(String path) {
        if (path == null || path.isEmpty()) {
            return "/";
        }
        // Normalize path variables: {id} -> {id}
        return path.replaceAll("\\{([^}]+)\\}", "{$1}");
    }

    private void checkControllerVsOpenApi(Map<String, ControllerEndpoint> controllerByPath,
                                           Map<String, OpenApiEndpoint> openApiByPath,
                                           List<OpenApiDrift> drifts) {
        for (Map.Entry<String, ControllerEndpoint> entry : controllerByPath.entrySet()) {
            String key = entry.getKey();
            ControllerEndpoint controller = entry.getValue();
            
            if (!openApiByPath.containsKey(key)) {
                // Try fuzzy matching for path variables
                OpenApiEndpoint fuzzyMatch = findFuzzyMatchOpenApi(key, openApiByPath);
                if (fuzzyMatch == null) {
                    drifts.add(new OpenApiDrift(
                        OpenApiDrift.DriftType.CONTROLLER_NOT_IN_OPENAPI,
                        OpenApiDrift.Severity.HIGH,
                        controller.controllerClass() + "." + controller.methodName(),
                        "Controller endpoint " + controller.httpMethod() + " " + controller.path() + " is not documented in OpenAPI spec",
                        "Add @Operation and @ApiResponse annotations to the controller method, or update OpenAPI spec",
                        controller.httpMethod() + " " + controller.path(),
                        "",
                        "",
                        Map.of("controllerClass", controller.controllerClass(), "methodName", controller.methodName(), "serviceCalled", controller.serviceCalled())
                    ));
                } else {
                    // Check if methods match
                    if (!controller.httpMethod().equalsIgnoreCase(fuzzyMatch.httpMethod())) {
                        drifts.add(new OpenApiDrift(
                            OpenApiDrift.DriftType.METHOD_MISMATCH,
                            OpenApiDrift.Severity.HIGH,
                            controller.controllerClass() + "." + controller.methodName(),
                            "HTTP method mismatch: controller has " + controller.httpMethod() + ", OpenAPI has " + fuzzyMatch.httpMethod(),
                            "Ensure HTTP method matches between controller and OpenAPI spec",
                            controller.httpMethod() + " " + controller.path(),
                            fuzzyMatch.httpMethod() + " " + fuzzyMatch.path(),
                            "",
                            Map.of("controllerMethod", controller.httpMethod(), "openApiMethod", fuzzyMatch.httpMethod())
                        ));
                    }
                    
                    // Check path variable consistency
                    List<String> controllerPathVars = extractPathVariables(controller.path());
                    List<String> openApiPathVars = extractPathVariables(fuzzyMatch.path());
                    if (!controllerPathVars.equals(openApiPathVars)) {
                        drifts.add(new OpenApiDrift(
                            OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH,
                            OpenApiDrift.Severity.MEDIUM,
                            controller.controllerClass() + "." + controller.methodName(),
                            "Path variable mismatch: controller has " + controllerPathVars + ", OpenAPI has " + openApiPathVars,
                            "Ensure path variable names match exactly between controller and OpenAPI spec",
                            controller.httpMethod() + " " + controller.path(),
                            fuzzyMatch.httpMethod() + " " + fuzzyMatch.path(),
                            "",
                            Map.of("controllerPathVars", String.join(",", controllerPathVars), "openApiPathVars", String.join(",", openApiPathVars))
                        ));
                    } else if (controller.httpMethod().equalsIgnoreCase(fuzzyMatch.httpMethod())) {
                        // Path variables match and methods match - exact path mismatch (shouldn't happen with fuzzy match)
                        drifts.add(new OpenApiDrift(
                            OpenApiDrift.DriftType.PATH_MISMATCH,
                            OpenApiDrift.Severity.MEDIUM,
                            controller.controllerClass() + "." + controller.methodName(),
                            "Controller path " + controller.path() + " does not exactly match OpenAPI path " + fuzzyMatch.path(),
                            "Ensure path variable names match between controller and OpenAPI spec",
                            controller.httpMethod() + " " + controller.path(),
                            fuzzyMatch.httpMethod() + " " + fuzzyMatch.path(),
                            "",
                            Map.of("controllerPath", controller.path(), "openApiPath", fuzzyMatch.path())
                        ));
                    }
                    
                    // Check security consistency for fuzzy matches
                    checkSecurityConsistency(controller, fuzzyMatch, drifts);
                }
            }
        }
    }

    private void checkOpenApiVsController(Map<String, ControllerEndpoint> controllerByPath,
                                           Map<String, OpenApiEndpoint> openApiByPath,
                                           List<OpenApiDrift> drifts) {
        for (Map.Entry<String, OpenApiEndpoint> entry : openApiByPath.entrySet()) {
            String key = entry.getKey();
            OpenApiEndpoint openApi = entry.getValue();
            
            if (!controllerByPath.containsKey(key)) {
                ControllerEndpoint fuzzyMatch = findFuzzyMatchController(key, controllerByPath);
                if (fuzzyMatch == null) {
                    drifts.add(new OpenApiDrift(
                        OpenApiDrift.DriftType.OPENAPI_NOT_IN_CONTROLLER,
                        OpenApiDrift.Severity.HIGH,
                        openApi.path(),
                        "OpenAPI path " + openApi.httpMethod() + " " + openApi.path() + " is not implemented in any controller",
                        "Implement the controller endpoint or remove from OpenAPI spec",
                        "",
                        openApi.httpMethod() + " " + openApi.path(),
                        "",
                        Map.of("operationId", openApi.operationId(), "tags", String.join(",", openApi.tags()))
                    ));
                } else {
                    // Check if methods match
                    if (!openApi.httpMethod().equalsIgnoreCase(fuzzyMatch.httpMethod())) {
                        drifts.add(new OpenApiDrift(
                            OpenApiDrift.DriftType.METHOD_MISMATCH,
                            OpenApiDrift.Severity.HIGH,
                            fuzzyMatch.controllerClass() + "." + fuzzyMatch.methodName(),
                            "HTTP method mismatch: controller has " + fuzzyMatch.httpMethod() + ", OpenAPI has " + openApi.httpMethod(),
                            "Ensure HTTP method matches between controller and OpenAPI spec",
                            fuzzyMatch.httpMethod() + " " + fuzzyMatch.path(),
                            openApi.httpMethod() + " " + openApi.path(),
                            "",
                            Map.of("controllerMethod", fuzzyMatch.httpMethod(), "openApiMethod", openApi.httpMethod())
                        ));
                    }
                    
                    // Check path variable consistency
                    List<String> controllerPathVars = extractPathVariables(fuzzyMatch.path());
                    List<String> openApiPathVars = extractPathVariables(openApi.path());
                    if (!controllerPathVars.equals(openApiPathVars)) {
                        drifts.add(new OpenApiDrift(
                            OpenApiDrift.DriftType.CONTROLLER_PATH_VARIABLE_MISMATCH,
                            OpenApiDrift.Severity.MEDIUM,
                            fuzzyMatch.controllerClass() + "." + fuzzyMatch.methodName(),
                            "Path variable mismatch: controller has " + controllerPathVars + ", OpenAPI has " + openApiPathVars,
                            "Ensure path variable names match exactly between controller and OpenAPI spec",
                            fuzzyMatch.httpMethod() + " " + fuzzyMatch.path(),
                            openApi.httpMethod() + " " + openApi.path(),
                            "",
                            Map.of("controllerPathVars", String.join(",", controllerPathVars), "openApiPathVars", String.join(",", openApiPathVars))
                        ));
                    } else if (openApi.httpMethod().equalsIgnoreCase(fuzzyMatch.httpMethod())) {
                        drifts.add(new OpenApiDrift(
                            OpenApiDrift.DriftType.PATH_MISMATCH,
                            OpenApiDrift.Severity.MEDIUM,
                            fuzzyMatch.controllerClass() + "." + fuzzyMatch.methodName(),
                            "Controller path " + fuzzyMatch.path() + " does not exactly match OpenAPI path " + openApi.path(),
                            "Ensure path variable names match between controller and OpenAPI spec",
                            fuzzyMatch.httpMethod() + " " + fuzzyMatch.path(),
                            openApi.httpMethod() + " " + openApi.path(),
                            "",
                            Map.of("controllerPath", fuzzyMatch.path(), "openApiPath", openApi.path())
                        ));
                    }
                    
                    // Check security consistency for fuzzy matches
                    checkSecurityConsistency(fuzzyMatch, openApi, drifts);
                }
            }
        }
    }

    private void checkVaadinVsOpenApi(Map<String, VaadinView> vaadinByPath,
                                       Map<String, OpenApiEndpoint> openApiByPath,
                                       List<OpenApiDrift> drifts) {
        for (Map.Entry<String, VaadinView> entry : vaadinByPath.entrySet()) {
            String vaadinPath = entry.getKey();
            VaadinView view = entry.getValue();
            
            // Check if there's a matching OpenAPI GET endpoint for this Vaadin view
            String openApiKey = "GET " + vaadinPath;
            if (!openApiByPath.containsKey(openApiKey)) {
                // Try fuzzy match
                OpenApiEndpoint fuzzyMatch = findVaadinFuzzyMatchOpenApi(vaadinPath, openApiByPath);
                if (fuzzyMatch == null) {
                    drifts.add(new OpenApiDrift(
                        OpenApiDrift.DriftType.VAADIN_NOT_IN_OPENAPI,
                        OpenApiDrift.Severity.MEDIUM,
                        view.viewClass(),
                        "Vaadin view at " + view.routePath() + " is not documented in OpenAPI spec",
                        "Add corresponding OpenAPI endpoint for this view, or ensure @Route path matches API path",
                        "",
                        "",
                        view.routePath(),
                        Map.of("viewClass", view.viewClass())
                    ));
                } else {
                    drifts.add(new OpenApiDrift(
                        OpenApiDrift.DriftType.PATH_MISMATCH,
                        OpenApiDrift.Severity.LOW,
                        view.viewClass(),
                        "Vaadin route " + view.routePath() + " does not exactly match OpenAPI path " + fuzzyMatch.path(),
                        "Align Vaadin @Route path with OpenAPI path",
                        "",
                        fuzzyMatch.path(),
                        view.routePath(),
                        Map.of("vaadinRoute", view.routePath(), "openApiPath", fuzzyMatch.path())
                    ));
                }
            }
        }
    }

    private void checkOpenApiVsVaadin(Map<String, VaadinView> vaadinByPath,
                                       Map<String, OpenApiEndpoint> openApiByPath,
                                       List<OpenApiDrift> drifts) {
        for (Map.Entry<String, OpenApiEndpoint> entry : openApiByPath.entrySet()) {
            OpenApiEndpoint openApi = entry.getValue();
            
            // Only check GET endpoints that could correspond to Vaadin views
            if ("GET".equals(openApi.httpMethod())) {
                String openApiPath = normalizePath(openApi.path());
                if (!vaadinByPath.containsKey(openApiPath)) {
                    VaadinView fuzzyMatch = findVaadinFuzzyMatchVaadin(openApiPath, vaadinByPath);
                    if (fuzzyMatch == null) {
                        drifts.add(new OpenApiDrift(
                            OpenApiDrift.DriftType.OPENAPI_NOT_IN_VAADIN,
                            OpenApiDrift.Severity.LOW,
                            openApi.path(),
                            "OpenAPI GET path " + openApi.path() + " is not covered by any Vaadin view",
                            "Create a Vaadin view for this endpoint or mark as API-only",
                            "",
                            openApi.httpMethod() + " " + openApi.path(),
                            "",
                            Map.of("operationId", openApi.operationId(), "tags", String.join(",", openApi.tags()))
                        ));
                    }
                }
            }
        }
    }

    private void checkPathVariableConsistency(Map<String, ControllerEndpoint> controllerByPath,
                                               Map<String, OpenApiEndpoint> openApiByPath,
                                               List<OpenApiDrift> drifts) {
        // Only check exact key matches (where path variables already match in the key)
        // Fuzzy matches are handled in checkControllerVsOpenApi and checkOpenApiVsController
        for (Map.Entry<String, ControllerEndpoint> entry : controllerByPath.entrySet()) {
            ControllerEndpoint controller = entry.getValue();
            String key = entry.getKey();
            
            OpenApiEndpoint openApi = openApiByPath.get(key);
            if (openApi == null) {
                continue;
            }
            
            // For exact key matches, path variables already match (same normalized path)
            // Check method match
            if (!controller.httpMethod().equalsIgnoreCase(openApi.httpMethod())) {
                drifts.add(new OpenApiDrift(
                    OpenApiDrift.DriftType.METHOD_MISMATCH,
                    OpenApiDrift.Severity.HIGH,
                    controller.controllerClass() + "." + controller.methodName(),
                    "HTTP method mismatch: controller has " + controller.httpMethod() + ", OpenAPI has " + openApi.httpMethod(),
                    "Ensure HTTP method matches between controller and OpenAPI spec",
                    controller.httpMethod() + " " + controller.path(),
                    openApi.httpMethod() + " " + openApi.path(),
                    "",
                    Map.of("controllerMethod", controller.httpMethod(), "openApiMethod", openApi.httpMethod())
                ));
            }
            
            // Check parameters
            checkParameterConsistency(controller, openApi, drifts);
            
            // Check response type
            checkResponseConsistency(controller, openApi, drifts);
            
            // Check security
            checkSecurityConsistency(controller, openApi, drifts);
        }
    }

    private void checkParameterConsistency(ControllerEndpoint controller, OpenApiEndpoint openApi, List<OpenApiDrift> drifts) {
        // Extract controller parameters
        List<String> controllerParams = new ArrayList<>();
        for (int i = 0; i < controller.parameterNames().size(); i++) {
            String name = controller.parameterNames().get(i);
            String type = i < controller.parameterTypes().size() ? controller.parameterTypes().get(i) : "";
            String annotations = i < controller.parameterAnnotations().size() ? controller.parameterAnnotations().get(i) : "";
            controllerParams.add(name + ":" + type + "(" + annotations + ")");
        }
        
        // Extract OpenAPI parameters
        List<String> openApiParams = new ArrayList<>();
        for (OpenApiParameter param : openApi.parameters()) {
            openApiParams.add(param.name() + ":" + param.in() + "(" + param.schemaType() + ")");
        }
        
        // Check for missing required parameters
        for (OpenApiParameter param : openApi.parameters()) {
            if (param.required()) {
                boolean found = controller.parameterNames().contains(param.name());
                if (!found && !param.name().equals("Authorization")) { // Skip auth header
                    drifts.add(new OpenApiDrift(
                        OpenApiDrift.DriftType.MISSING_REQUIRED_PARAMETER,
                        OpenApiDrift.Severity.HIGH,
                        openApi.path(),
                        "Required parameter '" + param.name() + "' in OpenAPI not found in controller",
                        "Add the parameter to controller method or make it optional in OpenAPI",
                        "",
                        openApi.httpMethod() + " " + openApi.path(),
                        "",
                        Map.of("parameterName", param.name(), "parameterIn", param.in(), "schemaType", param.schemaType())
                    ));
                }
            }
        }
        
        // Check for extra parameters in OpenAPI
        for (OpenApiParameter param : openApi.parameters()) {
            if (!param.name().equals("Authorization")) {
                boolean found = controller.parameterNames().contains(param.name());
                if (!found && "path".equals(param.in())) {
                    // Path parameters might have different names due to @PathVariable
                    boolean pathVarMatch = controller.parameterAnnotations().stream()
                        .anyMatch(ann -> ann.contains("PathVariable") && ann.contains(param.name()));
                    if (!pathVarMatch) {
                        drifts.add(new OpenApiDrift(
                            OpenApiDrift.DriftType.EXTRA_PARAMETER_IN_OPENAPI,
                            OpenApiDrift.Severity.MEDIUM,
                            openApi.path(),
                            "Extra path parameter '" + param.name() + "' in OpenAPI not in controller",
                            "Remove from OpenAPI or add to controller with matching @PathVariable",
                            "",
                            openApi.httpMethod() + " " + openApi.path(),
                            "",
                            Map.of("parameterName", param.name(), "parameterIn", param.in())
                        ));
                    }
                }
            }
        }
    }

    private void checkResponseConsistency(ControllerEndpoint controller, OpenApiEndpoint openApi, List<OpenApiDrift> drifts) {
        String controllerReturnType = controller.returnType();
        if (controllerReturnType == null || controllerReturnType.isEmpty()) {
            return;
        }
        
        OpenApiResponse successResponse = openApi.successResponse();
        if (successResponse == null) {
            return;
        }
        
        String openApiSchemaType = successResponse.schemaType();
        String openApiSchemaRef = successResponse.schemaRef();
        
        if (openApiSchemaRef != null && !openApiSchemaRef.isEmpty()) {
            String refType = openApiSchemaRef.substring(openApiSchemaRef.lastIndexOf("/") + 1);
            if (!controllerReturnType.contains(refType) && !refType.contains(controllerReturnType)) {
                drifts.add(new OpenApiDrift(
                    OpenApiDrift.DriftType.RESPONSE_MISMATCH,
                    OpenApiDrift.Severity.MEDIUM,
                    controller.controllerClass() + "." + controller.methodName(),
                    "Response type mismatch: controller returns " + controllerReturnType + ", OpenAPI defines " + refType,
                    "Align return type with OpenAPI schema or update OpenAPI spec",
                    controller.httpMethod() + " " + controller.path(),
                    openApi.httpMethod() + " " + openApi.path(),
                    "",
                    Map.of("controllerReturnType", controllerReturnType, "openApiSchemaRef", openApiSchemaRef)
                ));
            }
        } else if (openApiSchemaType != null && !openApiSchemaType.isEmpty()) {
            if (!controllerReturnType.toLowerCase().contains(openApiSchemaType.toLowerCase()) &&
                !openApiSchemaType.toLowerCase().contains(controllerReturnType.toLowerCase())) {
                drifts.add(new OpenApiDrift(
                    OpenApiDrift.DriftType.RESPONSE_MISMATCH,
                    OpenApiDrift.Severity.MEDIUM,
                    controller.controllerClass() + "." + controller.methodName(),
                    "Response type mismatch: controller returns " + controllerReturnType + ", OpenAPI defines " + openApiSchemaType,
                    "Align return type with OpenAPI schema or update OpenAPI spec",
                    controller.httpMethod() + " " + controller.path(),
                    openApi.httpMethod() + " " + openApi.path(),
                    "",
                    Map.of("controllerReturnType", controllerReturnType, "openApiSchemaType", openApiSchemaType)
                ));
            }
        }
    }

    private void checkSecurityConsistency(ControllerEndpoint controller, OpenApiEndpoint openApi, List<OpenApiDrift> drifts) {
        boolean controllerHasSecurity = controller.preAuthorizeExpression() != null || 
                                       controller.postAuthorizeExpression() != null ||
                                       !controller.securedRoles().isEmpty() ||
                                       !controller.rolesAllowed().isEmpty();
        
        boolean openApiHasSecurity = !openApi.securityRequirements().isEmpty();
        
        if (controllerHasSecurity && !openApiHasSecurity) {
            drifts.add(new OpenApiDrift(
                OpenApiDrift.DriftType.SECURITY_MISMATCH,
                OpenApiDrift.Severity.HIGH,
                controller.controllerClass() + "." + controller.methodName(),
                "Controller has security annotations but OpenAPI has no security requirements",
                "Add security requirements to OpenAPI operation or remove security from controller",
                controller.httpMethod() + " " + controller.path(),
                openApi.httpMethod() + " " + openApi.path(),
                "",
                Map.of("controllerSecurity", "PreAuthorize/PostAuthorize/Secured/RolesAllowed", "openApiSecurity", "none")
            ));
        } else if (!controllerHasSecurity && openApiHasSecurity) {
            drifts.add(new OpenApiDrift(
                OpenApiDrift.DriftType.SECURITY_MISMATCH,
                OpenApiDrift.Severity.MEDIUM,
                controller.controllerClass() + "." + controller.methodName(),
                "OpenAPI has security requirements but controller has no security annotations",
                "Add security annotations to controller or remove security from OpenAPI",
                controller.httpMethod() + " " + controller.path(),
                openApi.httpMethod() + " " + openApi.path(),
                "",
                Map.of("controllerSecurity", "none", "openApiSecurity", String.join(",", openApi.securityRequirements()))
            ));
        }
    }

    private List<String> extractPathVariables(String path) {
        List<String> vars = new ArrayList<>();
        if (path == null) return vars;
        
        Matcher matcher = PATH_VARIABLE_PATTERN.matcher(path);
        while (matcher.find()) {
            vars.add(matcher.group(1));
        }
        return vars;
    }

    private OpenApiEndpoint findFuzzyMatchOpenApi(String key, Map<String, OpenApiEndpoint> openApiByPath) {
        String[] parts = key.split(" ", 2);
        if (parts.length != 2) return null;
        String method = parts[0];
        String path = parts[1];
        
        // First try to find exact method + fuzzy path match
        for (OpenApiEndpoint endpoint : openApiByPath.values()) {
            if (endpoint.httpMethod().equalsIgnoreCase(method) && pathsMatch(path, endpoint.path())) {
                return endpoint;
            }
        }
        
        // If not found, try fuzzy path match regardless of method
        for (OpenApiEndpoint endpoint : openApiByPath.values()) {
            if (pathsMatch(path, endpoint.path())) {
                return endpoint;
            }
        }
        return null;
    }

    private ControllerEndpoint findFuzzyMatchController(String key, Map<String, ControllerEndpoint> controllerByPath) {
        String[] parts = key.split(" ", 2);
        if (parts.length != 2) return null;
        String method = parts[0];
        String path = parts[1];
        
        // First try to find exact method + fuzzy path match
        for (ControllerEndpoint endpoint : controllerByPath.values()) {
            if (endpoint.httpMethod().equalsIgnoreCase(method) && pathsMatch(path, endpoint.path())) {
                return endpoint;
            }
        }
        
        // If not found, try fuzzy path match regardless of method
        for (ControllerEndpoint endpoint : controllerByPath.values()) {
            if (pathsMatch(path, endpoint.path())) {
                return endpoint;
            }
        }
        return null;
    }

    private OpenApiEndpoint findVaadinFuzzyMatchOpenApi(String vaadinPath, Map<String, OpenApiEndpoint> openApiByPath) {
        for (OpenApiEndpoint endpoint : openApiByPath.values()) {
            if ("GET".equalsIgnoreCase(endpoint.httpMethod()) && pathsMatch(vaadinPath, endpoint.path())) {
                return endpoint;
            }
        }
        return null;
    }

    private VaadinView findVaadinFuzzyMatchVaadin(String openApiPath, Map<String, VaadinView> vaadinByPath) {
        for (VaadinView view : vaadinByPath.values()) {
            if (pathsMatch(openApiPath, view.routePath())) {
                return view;
            }
        }
        return null;
    }

    private boolean pathsMatch(String path1, String path2) {
        if (path1 == null || path2 == null) return false;
        if (path1.equals(path2)) return true;
        
        // Normalize both paths by replacing path variables with placeholder
        String norm1 = normalizePathVariables(path1);
        String norm2 = normalizePathVariables(path2);
        
        return norm1.equals(norm2);
    }

    private String normalizePathVariables(String path) {
        return path.replaceAll("\\{[^}]+\\}", "{*}");
    }
}