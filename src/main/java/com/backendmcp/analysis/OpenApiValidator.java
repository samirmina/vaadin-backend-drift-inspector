package com.backendmcp.analysis;

import com.backendmcp.model.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Validates OpenAPI specifications against a contract/expected spec.
 * Fails on breaking changes: removed endpoints, changed parameters, response types, security requirements.
 */
public class OpenApiValidator {

    private final ObjectMapper yamlMapper;
    private final ObjectMapper jsonMapper;
    private final OpenApiAnalyzer analyzer;

    public OpenApiValidator() {
        this.yamlMapper = new ObjectMapper(new YAMLFactory());
        this.jsonMapper = new ObjectMapper();
        this.analyzer = new OpenApiAnalyzer();
    }

    public ValidationResult validate(Path contractSpecPath, Path generatedSpecPath) {
        OpenApiSpec contractSpec = analyzer.analyze(contractSpecPath);
        OpenApiSpec generatedSpec = analyzer.analyze(generatedSpecPath);
        
        return validate(contractSpec, generatedSpec);
    }

    public ValidationResult validate(OpenApiSpec contractSpec, OpenApiSpec generatedSpec) {
        List<ValidationIssue> issues = new ArrayList<>();

        // Validate endpoints
        validateEndpoints(contractSpec, generatedSpec, issues);
        
        // Validate schemas
        validateSchemas(contractSpec, generatedSpec, issues);
        
        // Validate security
        validateSecurity(contractSpec, generatedSpec, issues);

        // Validate info version (breaking change if major version changes)
        validateVersion(contractSpec, generatedSpec, issues);

        boolean hasErrors = issues.stream().anyMatch(i -> i.severity() == ValidationIssue.Severity.ERROR);
        boolean hasWarnings = issues.stream().anyMatch(i -> i.severity() == ValidationIssue.Severity.WARNING);

        return new ValidationResult(issues, hasErrors, hasWarnings);
    }

    private void validateEndpoints(OpenApiSpec contract, OpenApiSpec generated, List<ValidationIssue> issues) {
        Map<String, OpenApiEndpoint> contractEndpoints = contract.endpoints().stream()
            .collect(Collectors.toMap(e -> endpointKey(e), e -> e, (a, b) -> a));
        
        Map<String, OpenApiEndpoint> generatedEndpoints = generated.endpoints().stream()
            .collect(Collectors.toMap(e -> endpointKey(e), e -> e, (a, b) -> a));

        // Check for removed endpoints (breaking)
        for (Map.Entry<String, OpenApiEndpoint> entry : contractEndpoints.entrySet()) {
            String key = entry.getKey();
            OpenApiEndpoint contractEndpoint = entry.getValue();
            
            if (!generatedEndpoints.containsKey(key)) {
                issues.add(new ValidationIssue(
                    ValidationIssue.Severity.ERROR,
                    ValidationIssue.Type.ENDPOINT_REMOVED,
                    "Endpoint removed: " + contractEndpoint.httpMethod() + " " + contractEndpoint.path(),
                    contractEndpoint.path(),
                    contractEndpoint.httpMethod()
                ));
                continue;
            }

            OpenApiEndpoint generatedEndpoint = generatedEndpoints.get(key);
            
            // Validate parameters
            validateParameters(contractEndpoint, generatedEndpoint, issues);
            
            // Validate responses
            validateResponses(contractEndpoint, generatedEndpoint, issues);
            
            // Validate security requirements
            validateEndpointSecurity(contractEndpoint, generatedEndpoint, issues);
            
            // Validate deprecated flag (warning if newly deprecated)
            if (!contractEndpoint.deprecated() && generatedEndpoint.deprecated()) {
                issues.add(new ValidationIssue(
                    ValidationIssue.Severity.WARNING,
                    ValidationIssue.Type.ENDPOINT_DEPRECATED,
                    "Endpoint newly deprecated: " + generatedEndpoint.httpMethod() + " " + generatedEndpoint.path(),
                    generatedEndpoint.path(),
                    generatedEndpoint.httpMethod()
                ));
            }
        }

        // Check for new endpoints (warning only)
        for (String key : generatedEndpoints.keySet()) {
            if (!contractEndpoints.containsKey(key)) {
                OpenApiEndpoint newEndpoint = generatedEndpoints.get(key);
                issues.add(new ValidationIssue(
                    ValidationIssue.Severity.WARNING,
                    ValidationIssue.Type.ENDPOINT_ADDED,
                    "New endpoint added: " + newEndpoint.httpMethod() + " " + newEndpoint.path(),
                    newEndpoint.path(),
                    newEndpoint.httpMethod()
                ));
            }
        }
    }

    private void validateParameters(OpenApiEndpoint contract, OpenApiEndpoint generated, List<ValidationIssue> issues) {
        Map<String, OpenApiParameter> contractParams = contract.parameters().stream()
            .collect(Collectors.toMap(p -> p.name() + ":" + p.in(), p -> p));
        
        Map<String, OpenApiParameter> generatedParams = generated.parameters().stream()
            .collect(Collectors.toMap(p -> p.name() + ":" + p.in(), p -> p));

        // Check for removed required parameters (breaking)
        for (Map.Entry<String, OpenApiParameter> entry : contractParams.entrySet()) {
            String key = entry.getKey();
            OpenApiParameter contractParam = entry.getValue();
            
            if (!generatedParams.containsKey(key)) {
                if (contractParam.required()) {
                    issues.add(new ValidationIssue(
                        ValidationIssue.Severity.ERROR,
                        ValidationIssue.Type.PARAMETER_REMOVED,
                        "Required parameter removed: " + contractParam.name() + " (" + contractParam.in() + ")",
                        contract.path(),
                        contract.httpMethod()
                    ));
                } else {
                    issues.add(new ValidationIssue(
                        ValidationIssue.Severity.WARNING,
                        ValidationIssue.Type.PARAMETER_REMOVED,
                        "Optional parameter removed: " + contractParam.name() + " (" + contractParam.in() + ")",
                        contract.path(),
                        contract.httpMethod()
                    ));
                }
                continue;
            }

            OpenApiParameter generatedParam = generatedParams.get(key);
            
            // Check required changed to required (breaking)
            if (!contractParam.required() && generatedParam.required()) {
                issues.add(new ValidationIssue(
                    ValidationIssue.Severity.ERROR,
                    ValidationIssue.Type.PARAMETER_CHANGED,
                    "Parameter changed from optional to required: " + contractParam.name(),
                    contract.path(),
                    contract.httpMethod()
                ));
            }
            
            // Check type changed (breaking)
            if (!contractParam.schemaType().equals(generatedParam.schemaType())) {
                issues.add(new ValidationIssue(
                    ValidationIssue.Severity.ERROR,
                    ValidationIssue.Type.PARAMETER_CHANGED,
                    "Parameter type changed: " + contractParam.name() + " (" + contractParam.schemaType() + " -> " + generatedParam.schemaType() + ")",
                    contract.path(),
                    contract.httpMethod()
                ));
            }
        }
    }

    private void validateResponses(OpenApiEndpoint contract, OpenApiEndpoint generated, List<ValidationIssue> issues) {
        // Check success response
        OpenApiResponse contractSuccess = contract.successResponse();
        OpenApiResponse generatedSuccess = generated.successResponse();
        
        if (contractSuccess != null && generatedSuccess != null) {
            // Check content type
            if (!contractSuccess.contentType().equals(generatedSuccess.contentType())) {
                issues.add(new ValidationIssue(
                    ValidationIssue.Severity.ERROR,
                    ValidationIssue.Type.RESPONSE_CHANGED,
                    "Response content type changed: " + contractSuccess.contentType() + " -> " + generatedSuccess.contentType(),
                    contract.path(),
                    contract.httpMethod()
                ));
            }
            
            // Check schema reference changed
            String contractSchemaRef = contractSuccess.schemaRef();
            String generatedSchemaRef = generatedSuccess.schemaRef();
            if (contractSchemaRef != null && !contractSchemaRef.isEmpty() 
                && generatedSchemaRef != null && !generatedSchemaRef.isEmpty()
                && !contractSchemaRef.equals(generatedSchemaRef)) {
                issues.add(new ValidationIssue(
                    ValidationIssue.Severity.ERROR,
                    ValidationIssue.Type.RESPONSE_CHANGED,
                    "Response schema changed: " + contractSchemaRef + " -> " + generatedSchemaRef,
                    contract.path(),
                    contract.httpMethod()
                ));
            }
        }

        // Check error responses
        for (Map.Entry<Integer, OpenApiResponse> entry : contract.errorResponses().entrySet()) {
            Integer code = entry.getKey();
            if (!generated.errorResponses().containsKey(code)) {
                issues.add(new ValidationIssue(
                    ValidationIssue.Severity.WARNING,
                    ValidationIssue.Type.RESPONSE_CHANGED,
                    "Error response removed: " + code,
                    contract.path(),
                    contract.httpMethod()
                ));
            }
        }
    }

    private void validateEndpointSecurity(OpenApiEndpoint contract, OpenApiEndpoint generated, List<ValidationIssue> issues) {
        Set<String> contractSecurity = new HashSet<>(contract.securityRequirements());
        Set<String> generatedSecurity = new HashSet<>(generated.securityRequirements());
        
        // Security removed (breaking)
        if (!contractSecurity.isEmpty() && generatedSecurity.isEmpty()) {
            issues.add(new ValidationIssue(
                ValidationIssue.Severity.ERROR,
                ValidationIssue.Type.SECURITY_CHANGED,
                "Security requirements removed from endpoint",
                contract.path(),
                contract.httpMethod()
            ));
        }
        
        // Security added (warning)
        if (contractSecurity.isEmpty() && !generatedSecurity.isEmpty()) {
            issues.add(new ValidationIssue(
                ValidationIssue.Severity.WARNING,
                ValidationIssue.Type.SECURITY_CHANGED,
                "Security requirements added to endpoint",
                contract.path(),
                contract.httpMethod()
            ));
        }
    }

    private void validateSchemas(OpenApiSpec contract, OpenApiSpec generated, List<ValidationIssue> issues) {
        // Check for removed schemas used in contract endpoints
        Set<String> referencedSchemas = collectReferencedSchemas(contract);
        
        for (String schemaName : referencedSchemas) {
            if (!generated.schemas().containsKey(schemaName)) {
                issues.add(new ValidationIssue(
                    ValidationIssue.Severity.ERROR,
                    ValidationIssue.Type.SCHEMA_REMOVED,
                    "Referenced schema removed: " + schemaName,
                    "",
                    ""
                ));
            }
        }
    }

    private void validateSecurity(OpenApiSpec contract, OpenApiSpec generated, List<ValidationIssue> issues) {
        // Check global security
        Set<String> contractGlobal = new HashSet<>(contract.globalSecurityRequirements());
        Set<String> generatedGlobal = new HashSet<>(generated.globalSecurityRequirements());
        
        for (String sec : contractGlobal) {
            if (!generatedGlobal.contains(sec)) {
                issues.add(new ValidationIssue(
                    ValidationIssue.Severity.ERROR,
                    ValidationIssue.Type.SECURITY_CHANGED,
                    "Global security requirement removed: " + sec,
                    "",
                    ""
                ));
            }
        }
    }

    private void validateVersion(OpenApiSpec contract, OpenApiSpec generated, List<ValidationIssue> issues) {
        String contractVersion = contract.infoVersion();
        String generatedVersion = generated.infoVersion();
        
        if (!contractVersion.equals(generatedVersion)) {
            try {
                String[] contractParts = contractVersion.split("\\.");
                String[] generatedParts = generatedVersion.split("\\.");
                
                int contractMajor = Integer.parseInt(contractParts[0]);
                int generatedMajor = Integer.parseInt(generatedParts[0]);
                
                if (generatedMajor > contractMajor) {
                    issues.add(new ValidationIssue(
                        ValidationIssue.Severity.ERROR,
                        ValidationIssue.Type.VERSION_CHANGED,
                        "Major version increased (breaking): " + contractVersion + " -> " + generatedVersion,
                        "",
                        ""
                    ));
                } else if (generatedMajor < contractMajor) {
                    issues.add(new ValidationIssue(
                        ValidationIssue.Severity.ERROR,
                        ValidationIssue.Type.VERSION_CHANGED,
                        "Major version decreased (breaking): " + contractVersion + " -> " + generatedVersion,
                        "",
                        ""
                    ));
                }
            } catch (NumberFormatException ignored) {
                issues.add(new ValidationIssue(
                    ValidationIssue.Severity.WARNING,
                    ValidationIssue.Type.VERSION_CHANGED,
                    "Version changed: " + contractVersion + " -> " + generatedVersion,
                    "",
                    ""
                ));
            }
        }
    }

    private String endpointKey(OpenApiEndpoint endpoint) {
        return endpoint.httpMethod() + ":" + endpoint.path();
    }

    private Set<String> collectReferencedSchemas(OpenApiSpec spec) {
        Set<String> schemas = new HashSet<>();
        
        for (OpenApiEndpoint endpoint : spec.endpoints()) {
            OpenApiResponse success = endpoint.successResponse();
            String successRef = success != null ? success.schemaRef() : null;
            if (successRef != null && !successRef.isEmpty()) {
                schemas.add(successRef.replace("#/components/schemas/", ""));
            }
            
            for (OpenApiResponse error : endpoint.errorResponses().values()) {
                String errorRef = error.schemaRef();
                if (errorRef != null && !errorRef.isEmpty()) {
                    schemas.add(errorRef.replace("#/components/schemas/", ""));
                }
            }
            
            for (OpenApiParameter param : endpoint.parameters()) {
                String paramRef = param.schemaRef();
                if (paramRef != null && !paramRef.isEmpty()) {
                    schemas.add(paramRef.replace("#/components/schemas/", ""));
                }
            }
        }
        
        return schemas;
    }

    /**
     * Generates an OpenAPI spec from a Spring Boot project using springdoc.
     * This requires the project to be built and running.
     */
    public Path generateSpecFromSpringBoot(Path projectRoot, Path outputDir) throws IOException, InterruptedException {
        // Use springdoc-openapi-maven-plugin or run the app to generate spec
        // For now, we look for existing generated spec
        Path targetDir = projectRoot.resolve("target");
        List<Path> specFiles = findSpecFiles(targetDir);
        
        if (!specFiles.isEmpty()) {
            Path source = specFiles.get(0);
            Path dest = outputDir.resolve("generated-openapi.yaml");
            Files.copy(source, dest, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            return dest;
        }
        
        // Try to run springdoc:generate goal
        ProcessBuilder pb = new ProcessBuilder("./mvnw", "springdoc:generate", "-Dspringdoc.outputDir=" + outputDir.toAbsolutePath());
        pb.directory(projectRoot.toFile());
        Process process = pb.start();
        int exitCode = process.waitFor();
        
        if (exitCode == 0) {
            specFiles = findSpecFiles(outputDir);
            if (!specFiles.isEmpty()) {
                return specFiles.get(0);
            }
        }
        
        throw new RuntimeException("Failed to generate OpenAPI spec from Spring Boot project");
    }

    private List<Path> findSpecFiles(Path root) {
        List<Path> files = new ArrayList<>();
        try {
            Files.walk(root)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".yaml") || p.toString().endsWith(".yml") || p.toString().endsWith(".json"))
                .filter(p -> p.getFileName().toString().matches("(?i)(openapi|swagger|api-docs).*\\.(yaml|yml|json)"))
                .forEach(files::add);
        } catch (IOException ignored) {
        }
        return files;
    }

    public static class ValidationResult {
        private final List<ValidationIssue> issues;
        private final boolean hasErrors;
        private final boolean hasWarnings;
        private final String schemaVersion;

                public ValidationResult(List<ValidationIssue> issues, boolean hasErrors, boolean hasWarnings) {
            this(issues, hasErrors, hasWarnings, "2.0");
        }

        public ValidationResult(List<ValidationIssue> issues, boolean hasErrors, boolean hasWarnings, String schemaVersion) {
            this.issues = issues;
            this.hasErrors = hasErrors;
            this.hasWarnings = hasWarnings;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<ValidationIssue> issues() { return issues; }
        public boolean hasErrors() { return hasErrors; }
        public boolean hasWarnings() { return hasWarnings; }
        public int errorCount() { return (int) issues.stream().filter(i -> i.severity() == ValidationIssue.Severity.ERROR).count(); }
        public int warningCount() { return (int) issues.stream().filter(i -> i.severity() == ValidationIssue.Severity.WARNING).count(); }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== OpenAPI Validation Result ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("Errors: ").append(errorCount()).append("\n");
            sb.append("Warnings: ").append(warningCount()).append("\n\n");
            
            if (!issues.isEmpty()) {
                sb.append("Issues:\n");
                for (ValidationIssue issue : issues) {
                    sb.append("  [").append(issue.severity()).append("] ")
                      .append(issue.type()).append(": ")
                      .append(issue.message());
                    if (!issue.path().isEmpty()) {
                        sb.append(" (").append(issue.path()).append(")");
                    }
                    sb.append("\n");
                }
            }
            return sb.toString();
        }
    }

    public static class ValidationIssue {
        private final Severity severity;
        private final Type type;
        private final String message;
        private final String path;
        private final String method;

        public ValidationIssue(Severity severity, Type type, String message, String path, String method) {
            this.severity = severity;
            this.type = type;
            this.message = message;
            this.path = path;
            this.method = method;
        }

        public Severity severity() { return severity; }
        public Type type() { return type; }
        public String message() { return message; }
        public String path() { return path; }
        public String method() { return method; }

        public enum Severity { ERROR, WARNING }
        public enum Type {
            ENDPOINT_REMOVED,
            ENDPOINT_ADDED,
            ENDPOINT_DEPRECATED,
            PARAMETER_REMOVED,
            PARAMETER_CHANGED,
            RESPONSE_CHANGED,
            SECURITY_CHANGED,
            SCHEMA_REMOVED,
            VERSION_CHANGED
        }
    }
}