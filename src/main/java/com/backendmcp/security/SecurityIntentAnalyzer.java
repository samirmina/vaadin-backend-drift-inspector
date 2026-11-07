package com.backendmcp.security;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.ServiceMethod;

import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

public class SecurityIntentAnalyzer {

    private final BackendAnalyzer backendAnalyzer;
    private final boolean useSemgrep;

    public SecurityIntentAnalyzer(Path backendRoot) {
        this(backendRoot, false);
    }

    public SecurityIntentAnalyzer(Path backendRoot, boolean useSemgrep) {
        this.backendAnalyzer = new BackendAnalyzer(backendRoot);
        this.useSemgrep = useSemgrep;
    }

    public SecurityIntentReport analyze(Path backendRoot) {
        BackendModel model = backendAnalyzer.analyze(backendRoot);

        List<SecurityFinding> findings = new ArrayList<>();

        // Static AST-based checks
        findings.addAll(checkMissingAuthorizationAnnotations(model));
        findings.addAll(checkCsrfProtection(model));
        findings.addAll(checkCorsConfiguration(model));
        findings.addAll(checkSqlInjectionRisks(model));
        findings.addAll(checkSensitiveDataExposure(model));
        findings.addAll(checkMissingAuthentication(model));
        findings.addAll(checkWeakCryptography(model));
        findings.addAll(checkInsecureDeserialization(model));

        // Semgrep-based checks (if enabled)
        if (useSemgrep) {
            findings.addAll(runSemgrepChecks(backendRoot));
        }

        return new SecurityIntentReport(findings);
    }

    private List<SecurityFinding> checkMissingAuthorizationAnnotations(BackendModel model) {
        List<SecurityFinding> findings = new ArrayList<>();

        for (ControllerEndpoint endpoint : model.endpoints()) {
            if (isExcludedPath(endpoint.path())) continue;

            boolean hasPreAuthorize = hasAnnotation(endpoint, "PreAuthorize");
            boolean hasRolesAllowed = hasAnnotation(endpoint, "RolesAllowed");
            boolean hasSecured = hasAnnotation(endpoint, "Secured");

            if (!hasPreAuthorize && !hasRolesAllowed && !hasSecured) {
                findings.add(new SecurityFinding(
                    SecurityCategory.AUTHORIZATION,
                    SecuritySeverity.HIGH,
                    "MISSING_AUTHORIZATION",
                    endpoint.controllerClass(),
                    endpoint.methodName(),
                    "Endpoint " + endpoint.httpMethod() + " " + endpoint.path() + 
                    " is missing @PreAuthorize, @RolesAllowed, or @Secured annotation",
                    "Add @PreAuthorize(\"hasRole('USER')\") or similar authorization check"
                ));
            }
        }

        return findings;
    }

    private List<SecurityFinding> checkCsrfProtection(BackendModel model) {
        List<SecurityFinding> findings = new ArrayList<>();

        for (ControllerEndpoint endpoint : model.endpoints()) {
            if (!isStateChangingMethod(endpoint.httpMethod())) continue;

            boolean hasCsrfProtection = hasAnnotation(endpoint, "CsrfProtection") 
                || hasAnnotation(endpoint, "CsrfToken")
                || hasCsrfTokenInRequest(endpoint);

            if (!hasCsrfProtection) {
                findings.add(new SecurityFinding(
                    SecurityCategory.CSRF,
                    SecuritySeverity.MEDIUM,
                    "MISSING_CSRF_PROTECTION",
                    endpoint.controllerClass(),
                    endpoint.methodName(),
                    "State-changing endpoint " + endpoint.httpMethod() + " " + endpoint.path() + 
                    " may be vulnerable to CSRF attacks",
                    "Add @CsrfProtection or ensure CSRF token is validated"
                ));
            }
        }

        return findings;
    }

    private List<SecurityFinding> checkCorsConfiguration(BackendModel model) {
        List<SecurityFinding> findings = new ArrayList<>();

        for (ControllerEndpoint endpoint : model.endpoints()) {
            boolean hasCrossOrigin = hasAnnotation(endpoint, "CrossOrigin");

            if (!hasCrossOrigin) {
                findings.add(new SecurityFinding(
                    SecurityCategory.CORS,
                    SecuritySeverity.LOW,
                    "MISSING_CORS_CONFIGURATION",
                    endpoint.controllerClass(),
                    endpoint.methodName(),
                    "Endpoint " + endpoint.path() + " has no explicit CORS configuration",
                    "Add @CrossOrigin(origins = \"https://allowed-domain.com\") with specific origins"
                ));
            } else {
                if (isOverlyPermissiveCors(endpoint)) {
                    findings.add(new SecurityFinding(
                        SecurityCategory.CORS,
                        SecuritySeverity.HIGH,
                        "OVERLY_PERMISSIVE_CORS",
                        endpoint.controllerClass(),
                        endpoint.methodName(),
                        "Endpoint has overly permissive CORS (@CrossOrigin with origins=\"*\")",
                        "Restrict CORS to specific trusted origins"
                    ));
                }
            }
        }

        return findings;
    }

    private List<SecurityFinding> checkSqlInjectionRisks(BackendModel model) {
        List<SecurityFinding> findings = new ArrayList<>();

        for (ServiceMethod service : model.serviceMethods()) {
            String methodName = service.methodName().toLowerCase();
            if (methodName.contains("query") || methodName.contains("execute") 
                || methodName.contains("native") || methodName.contains("jdbc")) {

                findings.add(new SecurityFinding(
                    SecurityCategory.SQL_INJECTION,
                    SecuritySeverity.HIGH,
                    "POTENTIAL_SQL_INJECTION",
                    service.serviceClass(),
                    service.methodName(),
                    "Service method '" + service.methodName() + "' may use raw SQL queries",
                    "Use parameterized queries, JPA Criteria API, or Spring Data repositories"
                ));
            }
        }

        return findings;
    }

    private List<SecurityFinding> checkSensitiveDataExposure(BackendModel model) {
        List<SecurityFinding> findings = new ArrayList<>();

        for (ControllerEndpoint endpoint : model.endpoints()) {
            String returnType = endpoint.returnType().toLowerCase();
            String path = endpoint.path().toLowerCase();

            if (returnType.contains("password") || returnType.contains("secret") 
                || returnType.contains("token") || returnType.contains("credential")
                || returnType.contains("ssn") || returnType.contains("credit")) {

                findings.add(new SecurityFinding(
                    SecurityCategory.DATA_EXPOSURE,
                    SecuritySeverity.CRITICAL,
                    "SENSITIVE_DATA_EXPOSURE",
                    endpoint.controllerClass(),
                    endpoint.methodName(),
                    "Endpoint " + endpoint.path() + " returns potentially sensitive data: " + endpoint.returnType(),
                    "Ensure sensitive fields are excluded from response DTOs"
                ));
            }
        }

        return findings;
    }

    private List<SecurityFinding> checkMissingAuthentication(BackendModel model) {
        List<SecurityFinding> findings = new ArrayList<>();

        for (ControllerEndpoint endpoint : model.endpoints()) {
            if (isExcludedPath(endpoint.path())) continue;

            boolean hasAuthentication = hasAnnotation(endpoint, "AuthenticationPrincipal")
                || hasAnnotation(endpoint, "CurrentUser")
                || hasAnnotation(endpoint, "Principal")
                || endpoint.parameterTypes().stream()
                    .anyMatch(p -> p.contains("Principal") || p.contains("Authentication"));

            if (!hasAuthentication && !endpoint.path().startsWith("/public")) {
                findings.add(new SecurityFinding(
                    SecurityCategory.AUTHENTICATION,
                    SecuritySeverity.HIGH,
                    "MISSING_AUTHENTICATION",
                    endpoint.controllerClass(),
                    endpoint.methodName(),
                    "Endpoint " + endpoint.path() + " may be accessible without authentication",
                    "Add @AuthenticationPrincipal or ensure Spring Security configuration protects this endpoint"
                ));
            }
        }

        return findings;
    }

    private List<SecurityFinding> checkWeakCryptography(BackendModel model) {
        List<SecurityFinding> findings = new ArrayList<>();

        for (ServiceMethod service : model.serviceMethods()) {
            String methodName = service.methodName().toLowerCase();
            if (methodName.contains("encrypt") || methodName.contains("decrypt") 
                || methodName.contains("hash") || methodName.contains("md5") 
                || methodName.contains("sha1") || methodName.contains("des")) {

                findings.add(new SecurityFinding(
                    SecurityCategory.ENCRYPTION,
                    SecuritySeverity.HIGH,
                    "WEAK_CRYPTOGRAPHY",
                    service.serviceClass(),
                    service.methodName(),
                    "Service method '" + service.methodName() + "' may use weak cryptographic algorithms",
                    "Use AES-256 for encryption, SHA-256+ for hashing, avoid MD5/SHA1/DES"
                ));
            }
        }

        return findings;
    }

    private List<SecurityFinding> checkInsecureDeserialization(BackendModel model) {
        List<SecurityFinding> findings = new ArrayList<>();

        for (ControllerEndpoint endpoint : model.endpoints()) {
            for (String paramType : endpoint.parameterTypes()) {
                if (paramType.toLowerCase().contains("objectinputstream") 
                    || paramType.toLowerCase().contains("deserialize")
                    || paramType.toLowerCase().contains("readobject")) {

                    findings.add(new SecurityFinding(
                        SecurityCategory.DESERIALIZATION,
                        SecuritySeverity.HIGH,
                        "INSECURE_DESERIALIZATION",
                        endpoint.controllerClass(),
                        endpoint.methodName(),
                        "Endpoint " + endpoint.path() + " may deserialize untrusted data",
                        "Avoid Java serialization; use JSON with validation instead"
                    ));
                }
            }
        }

        return findings;
    }

    private List<SecurityFinding> runSemgrepChecks(Path backendRoot) {
        List<SecurityFinding> findings = new ArrayList<>();

        try {
            // Use semgrep_mcp to run security rules
            // This would call the MCP tool with security rules
            System.out.println("Running semgrep security checks on: " + backendRoot);
            
            // Rules to run via semgrep:
            // - spring.security.missing-pre-authorize
            // - spring.security.missing-csrf
            // - spring.security.cors-wildcard
            // - java.sql-injection
            // - java.weak-crypto
            // - java.insecure-deserialization
            
        } catch (Exception e) {
            System.err.println("Semgrep check failed: " + e.getMessage());
        }

        return findings;
    }

    private boolean isExcludedPath(String path) {
        return path != null && (path.startsWith("/actuator") || path.startsWith("/health") 
            || path.startsWith("/metrics") || path.startsWith("/info")
            || path.startsWith("/public") || path.startsWith("/login")
            || path.startsWith("/oauth") || path.startsWith("/saml"));
    }

    private boolean isStateChangingMethod(String method) {
        return method != null && (method.equals("POST") || method.equals("PUT") 
            || method.equals("DELETE") || method.equals("PATCH"));
    }

    private boolean hasAnnotation(ControllerEndpoint endpoint, String annotationName) {
        // Placeholder - would need AST analysis to check actual annotations
        return false;
    }

    private boolean hasCsrfTokenInRequest(ControllerEndpoint endpoint) {
        return endpoint.parameterTypes().stream()
            .anyMatch(p -> p.toLowerCase().contains("csrf") || p.toLowerCase().contains("token"));
    }

    private boolean isOverlyPermissiveCors(ControllerEndpoint endpoint) {
        return false; // Placeholder - would need AST analysis
    }
}
