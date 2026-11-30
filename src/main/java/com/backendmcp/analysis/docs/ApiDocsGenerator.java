package com.backendmcp.analysis.docs;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Generates API documentation from Spring Boot controller annotations.
 * <p>
 * Extracts:
 * <ul>
 *   <li>REST endpoints (@RequestMapping, @GetMapping, @PostMapping, etc.)</li>
 *   <li>HTTP methods and paths</li>
 *   <li>Request parameters and path variables</li>
 *   <li>Response types and status codes</li>
 *   <li>Controller class names and base paths</li>
 * </ul>
 * <p>
 * All detection is static source analysis of Java source files.
 */
public class ApiDocsGenerator {

    private static final Pattern CONTROLLER_PATTERN =
        Pattern.compile("@(RestController|Controller)\\s+class\\s+(\\w+)");
    private static final Pattern REQUEST_MAPPING_CLASS =
        Pattern.compile("@RequestMapping\\(\\s*[\"']([^\"']+)[\"']");
    private static final Pattern ENDPOINT_PATTERN =
        Pattern.compile("@(GetMapping|PostMapping|PutMapping|DeleteMapping|PatchMapping|RequestMapping)\\s*\\(\\s*[\"']([^\"']*)[\"']");
    private static final Pattern PATH_VARIABLE =
        Pattern.compile("@PathVariable\\s+\\w+\\s+(\\w+)");
    private static final Pattern REQUEST_PARAM =
        Pattern.compile("@RequestParam\\s+(?:required\\s*=\\s*[^,]+\\s*,\\s*)?[\"']([^\"']+)[\"']");
    private static final Pattern RESPONSE_STATUS =
        Pattern.compile("@ResponseStatus\\s*\\(\\s*code\\s*=\\s*(\\w+)");
    private static final Pattern RESPONSE_BODY =
        Pattern.compile("@ResponseBody");

    public ApiDocsAnalysisResult analyze(Path backendRoot) {
        List<ApiEndpoint> endpoints = new ArrayList<>();
        List<String> controllers = new ArrayList<>();
        AtomicInteger totalEndpoints = new AtomicInteger(0);
        AtomicInteger getEndpoints = new AtomicInteger(0);
        AtomicInteger postEndpoints = new AtomicInteger(0);
        AtomicInteger putEndpoints = new AtomicInteger(0);
        AtomicInteger deleteEndpoints = new AtomicInteger(0);
        AtomicInteger patchEndpoints = new AtomicInteger(0);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        String content = Files.readString(file);
                        String filePath = file.toString();

                        // Detect controller class
                        Matcher controllerMatcher = CONTROLLER_PATTERN.matcher(content);
                        String controllerName = null;
                        String basePath = "";

                        if (controllerMatcher.find()) {
                            controllerName = controllerMatcher.group(2);
                            controllers.add(controllerName);

                            // Detect class-level @RequestMapping
                            Matcher classMappingMatcher = REQUEST_MAPPING_CLASS.matcher(content);
                            if (classMappingMatcher.find()) {
                                basePath = classMappingMatcher.group(1);
                            }
                        }

                        if (controllerName == null) return;

                        // Detect endpoints
                        Matcher endpointMatcher = ENDPOINT_PATTERN.matcher(content);
                        while (endpointMatcher.find()) {
                            String httpMethod = endpointMatcher.group(1);
                            String path = endpointMatcher.group(2);
                            String fullPath = basePath + path;

                            // Normalize HTTP method
                            String method = switch (httpMethod) {
                                case "GetMapping" -> "GET";
                                case "PostMapping" -> "POST";
                                case "PutMapping" -> "PUT";
                                case "DeleteMapping" -> "DELETE";
                                case "PatchMapping" -> "PATCH";
                                default -> "REQUEST";
                            };

                            totalEndpoints.incrementAndGet();
                            switch (method) {
                                case "GET" -> getEndpoints.incrementAndGet();
                                case "POST" -> postEndpoints.incrementAndGet();
                                case "PUT" -> putEndpoints.incrementAndGet();
                                case "DELETE" -> deleteEndpoints.incrementAndGet();
                                case "PATCH" -> patchEndpoints.incrementAndGet();
                            }

                            // Extract path variables
                            List<String> pathVariables = new ArrayList<>();
                            Matcher pvMatcher = PATH_VARIABLE.matcher(content);
                            while (pvMatcher.find()) {
                                pathVariables.add(pvMatcher.group(1));
                            }

                            // Extract request params
                            List<String> requestParams = new ArrayList<>();
                            Matcher rpMatcher = REQUEST_PARAM.matcher(content);
                            while (rpMatcher.find()) {
                                requestParams.add(rpMatcher.group(1));
                            }

                            // Detect response status
                            boolean hasResponseStatus = RESPONSE_STATUS.matcher(content).find();
                            boolean hasResponseBody = RESPONSE_BODY.matcher(content).find();

                            endpoints.add(new ApiEndpoint(
                                method,
                                fullPath,
                                controllerName,
                                filePath,
                                pathVariables,
                                requestParams,
                                hasResponseStatus,
                                hasResponseBody
                            ));
                        }

                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        return new ApiDocsAnalysisResult(
            endpoints,
            controllers,
            totalEndpoints.get(),
            getEndpoints.get(),
            postEndpoints.get(),
            putEndpoints.get(),
            deleteEndpoints.get(),
            patchEndpoints.get()
        );
    }

    public static class ApiEndpoint {
        private final String httpMethod;
        private final String path;
        private final String controller;
        private final String filePath;
        private final List<String> pathVariables;
        private final List<String> requestParams;
        private final boolean hasResponseStatus;
        private final boolean hasResponseBody;

        public ApiEndpoint(String httpMethod, String path, String controller, String filePath,
                           List<String> pathVariables, List<String> requestParams,
                           boolean hasResponseStatus, boolean hasResponseBody) {
            this.httpMethod = httpMethod;
            this.path = path;
            this.controller = controller;
            this.filePath = filePath;
            this.pathVariables = pathVariables;
            this.requestParams = requestParams;
            this.hasResponseStatus = hasResponseStatus;
            this.hasResponseBody = hasResponseBody;
        }

        public String httpMethod() { return httpMethod; }
        public String path() { return path; }
        public String controller() { return controller; }
        public String filePath() { return filePath; }
        public List<String> pathVariables() { return pathVariables; }
        public List<String> requestParams() { return requestParams; }
        public boolean hasResponseStatus() { return hasResponseStatus; }
        public boolean hasResponseBody() { return hasResponseBody; }
    }

    public static class ApiDocsAnalysisResult {
        private final List<ApiEndpoint> endpoints;
        private final List<String> controllers;
        private final int totalEndpoints;
        private final int getEndpoints;
        private final int postEndpoints;
        private final int putEndpoints;
        private final int deleteEndpoints;
        private final int patchEndpoints;
        private final String schemaVersion;

                public ApiDocsAnalysisResult(List<ApiEndpoint> endpoints, List<String> controllers,
                                     int totalEndpoints, int getEndpoints, int postEndpoints,
                                     int putEndpoints, int deleteEndpoints, int patchEndpoints) {
            this(endpoints, controllers, totalEndpoints, getEndpoints, postEndpoints, putEndpoints, deleteEndpoints, patchEndpoints, "2.0");
        }

        public ApiDocsAnalysisResult(List<ApiEndpoint> endpoints, List<String> controllers,
                                     int totalEndpoints, int getEndpoints, int postEndpoints,
                                     int putEndpoints, int deleteEndpoints, int patchEndpoints, String schemaVersion) {
            this.endpoints = endpoints;
            this.controllers = controllers;
            this.totalEndpoints = totalEndpoints;
            this.getEndpoints = getEndpoints;
            this.postEndpoints = postEndpoints;
            this.putEndpoints = putEndpoints;
            this.deleteEndpoints = deleteEndpoints;
            this.patchEndpoints = patchEndpoints;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<ApiEndpoint> endpoints() { return endpoints; }
        public List<String> controllers() { return controllers; }
        public int totalEndpoints() { return totalEndpoints; }
        public int getEndpoints() { return getEndpoints; }
        public int postEndpoints() { return postEndpoints; }
        public int putEndpoints() { return putEndpoints; }
        public int deleteEndpoints() { return deleteEndpoints; }
        public int patchEndpoints() { return patchEndpoints; }
        public int totalControllers() { return controllers.size(); }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== API Documentation Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Total controllers: ").append(totalControllers()).append("\n");
            sb.append("Total endpoints: ").append(totalEndpoints).append("\n");
            sb.append("  GET: ").append(getEndpoints).append("\n");
            sb.append("  POST: ").append(postEndpoints).append("\n");
            sb.append("  PUT: ").append(putEndpoints).append("\n");
            sb.append("  DELETE: ").append(deleteEndpoints).append("\n");
            sb.append("  PATCH: ").append(patchEndpoints).append("\n\n");
            for (String controller : controllers) {
                sb.append("Controller: ").append(controller).append("\n");
            }
            sb.append("\nEndpoints:\n");
            for (ApiEndpoint e : endpoints) {
                sb.append("  ").append(e.httpMethod()).append(" ")
                    .append(e.path()).append(" (").append(e.controller()).append(")\n");
                if (!e.pathVariables().isEmpty()) {
                    sb.append("    Path variables: ").append(String.join(", ", e.pathVariables())).append("\n");
                }
                if (!e.requestParams().isEmpty()) {
                    sb.append("    Request params: ").append(String.join(", ", e.requestParams())).append("\n");
                }
            }
            return sb.toString();
        }
    }
}
