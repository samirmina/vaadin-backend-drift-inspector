package com.backendmcp.security;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.dataflow.SpelExpression;
import com.backendmcp.dataflow.SpelResolver;
import com.backendmcp.dataflow.SpelResolverImpl;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;

import java.util.*;
import java.util.stream.Collectors;

public class SecurityAuthzDriftAnalyzer {

    private final SpelResolver spelResolver;

    public SecurityAuthzDriftAnalyzer() {
        this.spelResolver = new SpelResolverImpl();
    }

    public SecurityAuthzDriftAnalyzer(SpelResolver spelResolver) {
        this.spelResolver = spelResolver;
    }

    public List<SecurityAuthzDrift> analyze(BackendModel backendModel, VaadinModel vaadinModel) {
        return analyze(backendModel, vaadinModel, null);
    }

    public List<SecurityAuthzDrift> analyze(BackendModel backendModel, VaadinModel vaadinModel,
                                            com.backendmcp.config.DriftInspectorConfig config) {
        List<SecurityAuthzDrift> drifts = new ArrayList<>();

        drifts.addAll(checkVaadinViewsWithoutSpringSecurity(backendModel, vaadinModel));
        drifts.addAll(checkSpringEndpointsWithoutVaadinSecurity(backendModel, vaadinModel));
        drifts.addAll(checkRoleMismatch(backendModel, vaadinModel));
        drifts.addAll(checkSpelResolvability(backendModel));
        drifts.addAll(checkAnonymousAllowedMismatch(backendModel, vaadinModel));
        drifts.addAll(checkPermitAllMismatch(backendModel, vaadinModel));
        drifts.addAll(checkSecuredVsRolesAllowedMismatch(backendModel, vaadinModel));

        return com.backendmcp.model.FindingFilter.filter(
                drifts,
                SecurityAuthzDrift::severity,
                SecurityAuthzDrift::confidence,
                SecurityAuthzDrift::ruleId,
                config);
    }

    private List<SecurityAuthzDrift> checkVaadinViewsWithoutSpringSecurity(BackendModel backendModel, VaadinModel vaadinModel) {
        List<SecurityAuthzDrift> drifts = new ArrayList<>();

        for (VaadinView view : vaadinModel.views()) {
            if (view.anonymousAllowed() || view.permitAll()) {
                continue;
            }

            if (!view.rolesAllowed().isEmpty()) {
                Optional<ControllerEndpoint> matchingEndpoint = findMatchingEndpoint(backendModel, view.routePath());
                
                if (matchingEndpoint.isPresent()) {
                    ControllerEndpoint endpoint = matchingEndpoint.get();
                    boolean hasSpringSecurity = hasSpringSecurityAnnotation(endpoint);
                    
                    if (!hasSpringSecurity) {
                        drifts.add(new SecurityAuthzDrift(
                            SecurityAuthzDrift.DriftType.PRE_AUTHORIZE_WITHOUT_VAADIN_COUNTERPART.name(),
                            SecurityAuthzDrift.Severity.HIGH.name(),
                            view.viewClass() + " (" + view.routePath() + ")",
                            "Vaadin view has @RolesAllowed but matching Spring endpoint lacks @PreAuthorize/@PostAuthorize/@Secured/@RolesAllowed",
                            "Add @PreAuthorize(\"hasRole('" + String.join("') or hasRole('", view.rolesAllowed()) + "')\") to the Spring controller endpoint",
                            null,
                            "RolesAllowed: " + String.join(", ", view.rolesAllowed()),
                            Map.of("vaadinRoles", String.join(",", view.rolesAllowed()), "springPath", endpoint.path()),
                            "HIGH",
                            SecurityAuthzDrift.DriftType.PRE_AUTHORIZE_WITHOUT_VAADIN_COUNTERPART.name(),
                            List.of("view=" + view.viewClass(), "route=" + view.routePath(), "spring=" + endpoint.path())
                        ));
                    }
                }
            }
        }

        return drifts;
    }

    private List<SecurityAuthzDrift> checkSpringEndpointsWithoutVaadinSecurity(BackendModel backendModel, VaadinModel vaadinModel) {
        List<SecurityAuthzDrift> drifts = new ArrayList<>();

        for (ControllerEndpoint endpoint : backendModel.endpoints()) {
            if (isExcludedPath(endpoint.path())) continue;
            
            boolean hasSpringSecurity = hasSpringSecurityAnnotation(endpoint);
            if (!hasSpringSecurity) continue;

            Optional<VaadinView> matchingView = findMatchingView(vaadinModel, endpoint.path());
            
            if (matchingView.isEmpty()) {
                String springSecDetails = getSpringSecurityDetails(endpoint);
                drifts.add(new SecurityAuthzDrift(
                    SecurityAuthzDrift.DriftType.MISSING_VAADIN_SECURITY.name(),
                    SecurityAuthzDrift.Severity.MEDIUM.name(),
                    endpoint.controllerClass() + "." + endpoint.methodName() + " (" + endpoint.path() + ")",
                    "Spring endpoint has security annotations but no matching Vaadin view with security",
                    "Add @RolesAllowed, @AnonymousAllowed, or @PermitAll to the corresponding Vaadin view",
                    springSecDetails,
                    null,
                    Map.of("springPath", endpoint.path(), "springSecurity", springSecDetails),
                    "MEDIUM",
                    SecurityAuthzDrift.DriftType.MISSING_VAADIN_SECURITY.name(),
                    List.of("spring=" + endpoint.controllerClass() + "." + endpoint.methodName(), "path=" + endpoint.path())
                ));
            } else {
                VaadinView view = matchingView.get();
                if (view.securityAnnotations().isEmpty() && !view.anonymousAllowed() && !view.permitAll()) {
                    String springSecDetails = getSpringSecurityDetails(endpoint);
                    drifts.add(new SecurityAuthzDrift(
                        SecurityAuthzDrift.DriftType.MISSING_VAADIN_SECURITY.name(),
                        SecurityAuthzDrift.Severity.LOW.name(),
                        view.viewClass() + " (" + view.routePath() + ")",
                        "Spring endpoint has security but matching Vaadin view has no security annotations",
                        "Add appropriate Vaadin security annotations (@RolesAllowed, @AnonymousAllowed, @PermitAll)",
                        springSecDetails,
                        "None",
                        Map.of("vaadinPath", view.routePath(), "springSecurity", springSecDetails),
                        "MEDIUM",
                        SecurityAuthzDrift.DriftType.MISSING_VAADIN_SECURITY.name(),
                        List.of("view=" + view.viewClass(), "route=" + view.routePath(), "spring=" + endpoint.path())
                    ));
                }
            }
        }

        return drifts;
    }

    private List<SecurityAuthzDrift> checkRoleMismatch(BackendModel backendModel, VaadinModel vaadinModel) {
        List<SecurityAuthzDrift> drifts = new ArrayList<>();

        for (ControllerEndpoint endpoint : backendModel.endpoints()) {
            if (isExcludedPath(endpoint.path())) continue;

            Optional<VaadinView> matchingView = findMatchingView(vaadinModel, endpoint.path());
            if (matchingView.isEmpty()) continue;

            VaadinView view = matchingView.get();
            
            Set<String> springRoles = new HashSet<>();
            springRoles.addAll(endpoint.securedRoles());
            springRoles.addAll(endpoint.rolesAllowed());
            
            if (endpoint.preAuthorizeExpression() != null) {
                springRoles.addAll(extractRolesFromSpel(endpoint.preAuthorizeExpression()));
            }
            if (endpoint.postAuthorizeExpression() != null) {
                springRoles.addAll(extractRolesFromSpel(endpoint.postAuthorizeExpression()));
            }

            Set<String> vaadinRoles = new HashSet<>(view.rolesAllowed());

            if (!springRoles.isEmpty() && !vaadinRoles.isEmpty()) {
                Set<String> missingInVaadin = new HashSet<>(springRoles);
                missingInVaadin.removeAll(vaadinRoles);
                
                Set<String> missingInSpring = new HashSet<>(vaadinRoles);
                missingInSpring.removeAll(springRoles);

                if (!missingInVaadin.isEmpty() || !missingInSpring.isEmpty()) {
                    StringBuilder desc = new StringBuilder();
                    if (!missingInVaadin.isEmpty()) {
                        desc.append("Roles in Spring but not in Vaadin: ").append(String.join(", ", missingInVaadin)).append(". ");
                    }
                    if (!missingInSpring.isEmpty()) {
                        desc.append("Roles in Vaadin but not in Spring: ").append(String.join(", ", missingInSpring)).append(". ");
                    }

                    drifts.add(new SecurityAuthzDrift(
                        SecurityAuthzDrift.DriftType.ROLE_MISMATCH.name(),
                        SecurityAuthzDrift.Severity.HIGH.name(),
                        view.viewClass() + " / " + endpoint.controllerClass() + "." + endpoint.methodName(),
                        desc.toString(),
                        "Align @RolesAllowed roles between Spring Security and Vaadin view",
                        endpoint.preAuthorizeExpression() != null ? endpoint.preAuthorizeExpression() : 
                            (endpoint.postAuthorizeExpression() != null ? endpoint.postAuthorizeExpression() : "Secured: " + String.join(",", endpoint.securedRoles())),
                        "RolesAllowed: " + String.join(", ", view.rolesAllowed()),
                        Map.of(
                            "springRoles", String.join(",", springRoles),
                            "vaadinRoles", String.join(",", vaadinRoles),
                            "missingInVaadin", String.join(",", missingInVaadin),
                            "missingInSpring", String.join(",", missingInSpring)
                        ),
                        "HIGH",
                        SecurityAuthzDrift.DriftType.ROLE_MISMATCH.name(),
                        List.of("view=" + view.viewClass(), "spring=" + endpoint.controllerClass() + "." + endpoint.methodName())
                    ));
                }
            }
        }

        return drifts;
    }

    private List<SecurityAuthzDrift> checkSpelResolvability(BackendModel backendModel) {
        List<SecurityAuthzDrift> drifts = new ArrayList<>();

        for (ControllerEndpoint endpoint : backendModel.endpoints()) {
            if (endpoint.preAuthorizeExpression() != null) {
                SpelExpression expr = new SpelExpression(
                    endpoint.preAuthorizeExpression(),
                    "PreAuthorize",
                    endpoint.controllerClass() + "." + endpoint.methodName(),
SpelExpression.SpelType.SECURITY_EXPRESSION,
                List.of(),
                Map.of(),
                false,
                ""
            );
            
            // List<SpelExpression> resolved = spelResolver.resolveInAnnotations(backendModel);
            // SpelExpression.SpelReference rootRef = spelResolver.resolveReference("#root", Map.of());
            
            List<SpelExpression.SpelReference> extractedRefs = extractSpelReferences(endpoint.preAuthorizeExpression(), endpoint);
                
                if (!extractedRefs.isEmpty() && !extractedRefs.stream().allMatch(SpelExpression.SpelReference::isResolvable)) {
                    String unresolvable = extractedRefs.stream()
                        .filter(r -> !r.isResolvable())
                        .map(r -> r.reference() + " (" + r.kind() + ")")
                        .collect(Collectors.joining(", "));
                    
                    drifts.add(new SecurityAuthzDrift(
                        SecurityAuthzDrift.DriftType.SPEL_UNRESOLVABLE.name(),
                        SecurityAuthzDrift.Severity.MEDIUM.name(),
                        endpoint.controllerClass() + "." + endpoint.methodName(),
                        "@PreAuthorize expression contains unresolvable references: " + unresolvable,
                        "Ensure all bean references (@bean), type references (T(Type)), and parameter references (#param) are valid",
                        endpoint.preAuthorizeExpression(),
                        null,
                        Map.of("unresolvable", unresolvable, "expression", endpoint.preAuthorizeExpression()),
                        "MEDIUM",
                        SecurityAuthzDrift.DriftType.SPEL_UNRESOLVABLE.name(),
                        List.of("spring=" + endpoint.controllerClass() + "." + endpoint.methodName(), "unresolvable=" + unresolvable)
                    ));
                }
            }

            if (endpoint.postAuthorizeExpression() != null) {
                List<SpelExpression.SpelReference> extractedRefs = extractSpelReferences(endpoint.postAuthorizeExpression(), endpoint);
                
                if (!extractedRefs.isEmpty() && !extractedRefs.stream().allMatch(SpelExpression.SpelReference::isResolvable)) {
                    String unresolvable = extractedRefs.stream()
                        .filter(r -> !r.isResolvable())
                        .map(r -> r.reference() + " (" + r.kind() + ")")
                        .collect(Collectors.joining(", "));
                    
                    drifts.add(new SecurityAuthzDrift(
                        SecurityAuthzDrift.DriftType.SPEL_UNRESOLVABLE.name(),
                        SecurityAuthzDrift.Severity.MEDIUM.name(),
                        endpoint.controllerClass() + "." + endpoint.methodName(),
                        "@PostAuthorize expression contains unresolvable references: " + unresolvable,
                        "Ensure all bean references (@bean), type references (T(Type)), and parameter references (#param) are valid",
                        endpoint.postAuthorizeExpression(),
                        null,
                        Map.of("unresolvable", unresolvable, "expression", endpoint.postAuthorizeExpression()),
                        "MEDIUM",
                        SecurityAuthzDrift.DriftType.SPEL_UNRESOLVABLE.name(),
                        List.of("spring=" + endpoint.controllerClass() + "." + endpoint.methodName(), "unresolvable=" + unresolvable)
                    ));
                }
            }
        }

        return drifts;
    }

    private List<SecurityAuthzDrift> checkAnonymousAllowedMismatch(BackendModel backendModel, VaadinModel vaadinModel) {
        List<SecurityAuthzDrift> drifts = new ArrayList<>();

        for (VaadinView view : vaadinModel.views()) {
            if (!view.anonymousAllowed()) continue;

            Optional<ControllerEndpoint> matchingEndpoint = findMatchingEndpoint(backendModel, view.routePath());
            if (matchingEndpoint.isPresent()) {
                ControllerEndpoint endpoint = matchingEndpoint.get();
                boolean hasSpringSecurity = hasSpringSecurityAnnotation(endpoint);
                
                if (hasSpringSecurity) {
                    String springSecDetails = getSpringSecurityDetails(endpoint);
                    drifts.add(new SecurityAuthzDrift(
                        SecurityAuthzDrift.DriftType.ANONYMOUS_ALLOWED_MISMATCH.name(),
                        SecurityAuthzDrift.Severity.HIGH.name(),
                        view.viewClass() + " (" + view.routePath() + ")",
                        "Vaadin view has @AnonymousAllowed but matching Spring endpoint has security annotations: " + springSecDetails,
                        "Remove @AnonymousAllowed from Vaadin view or remove security annotations from Spring endpoint",
                        springSecDetails,
                        "AnonymousAllowed",
                        Map.of("vaadinPath", view.routePath(), "springSecurity", springSecDetails),
                        "HIGH",
                        SecurityAuthzDrift.DriftType.ANONYMOUS_ALLOWED_MISMATCH.name(),
                        List.of("view=" + view.viewClass(), "route=" + view.routePath(), "spring=" + endpoint.path())
                    ));
                }
            }
        }

        return drifts;
    }

    private List<SecurityAuthzDrift> checkPermitAllMismatch(BackendModel backendModel, VaadinModel vaadinModel) {
        List<SecurityAuthzDrift> drifts = new ArrayList<>();

        for (VaadinView view : vaadinModel.views()) {
            if (!view.permitAll()) continue;

            Optional<ControllerEndpoint> matchingEndpoint = findMatchingEndpoint(backendModel, view.routePath());
            if (matchingEndpoint.isPresent()) {
                ControllerEndpoint endpoint = matchingEndpoint.get();
                boolean hasSpringSecurity = hasSpringSecurityAnnotation(endpoint);
                
                if (hasSpringSecurity) {
                    String springSecDetails = getSpringSecurityDetails(endpoint);
                    drifts.add(new SecurityAuthzDrift(
                        SecurityAuthzDrift.DriftType.PERMIT_ALL_MISMATCH.name(),
                        SecurityAuthzDrift.Severity.MEDIUM.name(),
                        view.viewClass() + " (" + view.routePath() + ")",
                        "Vaadin view has @PermitAll but matching Spring endpoint has security annotations: " + springSecDetails,
                        "Consider removing @PermitAll from Vaadin view or aligning Spring security",
                        springSecDetails,
                        "PermitAll",
                        Map.of("vaadinPath", view.routePath(), "springSecurity", springSecDetails),
                        "MEDIUM",
                        SecurityAuthzDrift.DriftType.PERMIT_ALL_MISMATCH.name(),
                        List.of("view=" + view.viewClass(), "route=" + view.routePath(), "spring=" + endpoint.path())
                    ));
                }
            }
        }

        return drifts;
    }

    private List<SecurityAuthzDrift> checkSecuredVsRolesAllowedMismatch(BackendModel backendModel, VaadinModel vaadinModel) {
        List<SecurityAuthzDrift> drifts = new ArrayList<>();

        for (ControllerEndpoint endpoint : backendModel.endpoints()) {
            if (isExcludedPath(endpoint.path())) continue;
            
            if (!endpoint.securedRoles().isEmpty()) {
                Optional<VaadinView> matchingView = findMatchingView(vaadinModel, endpoint.path());
                if (matchingView.isPresent()) {
                    VaadinView view = matchingView.get();
                    Set<String> securedRoles = new HashSet<>(endpoint.securedRoles());
                    Set<String> vaadinRoles = new HashSet<>(view.rolesAllowed());
                    
                    if (!vaadinRoles.containsAll(securedRoles)) {
                        Set<String> missing = new HashSet<>(securedRoles);
                        missing.removeAll(vaadinRoles);
                        
                        drifts.add(new SecurityAuthzDrift(
                            SecurityAuthzDrift.DriftType.SECURED_VS_ROLES_ALLOWED_MISMATCH.name(),
                            SecurityAuthzDrift.Severity.MEDIUM.name(),
                            view.viewClass() + " / " + endpoint.controllerClass() + "." + endpoint.methodName(),
                            "@Secured roles not fully reflected in Vaadin @RolesAllowed. Missing: " + String.join(", ", missing),
                            "Add missing roles to Vaadin @RolesAllowed annotation",
                            "Secured: " + String.join(", ", endpoint.securedRoles()),
                            "RolesAllowed: " + String.join(", ", view.rolesAllowed()),
                            Map.of("securedRoles", String.join(",", endpoint.securedRoles()), "vaadinRoles", String.join(",", view.rolesAllowed())),
                            "HIGH",
                            SecurityAuthzDrift.DriftType.SECURED_VS_ROLES_ALLOWED_MISMATCH.name(),
                            List.of("view=" + view.viewClass(), "spring=" + endpoint.controllerClass() + "." + endpoint.methodName(), "missing=" + String.join(",", missing))
                        ));
                    }
                }
            }
        }

        return drifts;
    }

    private Optional<ControllerEndpoint> findMatchingEndpoint(BackendModel model, String vaadinPath) {
        return model.endpoints().stream()
            .filter(e -> pathsMatch(e.path(), vaadinPath))
            .findFirst();
    }

    private Optional<VaadinView> findMatchingView(VaadinModel model, String springPath) {
        return model.views().stream()
            .filter(v -> pathsMatch(springPath, v.routePath()))
            .findFirst();
    }

    private boolean pathsMatch(String springPath, String vaadinPath) {
        if (springPath == null || vaadinPath == null) return false;
        
        String normalizedSpring = normalizePath(springPath);
        String normalizedVaadin = normalizePath(vaadinPath);
        
        if (normalizedSpring.equals(normalizedVaadin)) {
            return true;
        }
        
        // Check if spring path (without path variables) is a prefix of vaadin path
        // e.g., /api/users matches /api/users/123
        if (normalizedVaadin.startsWith(normalizedSpring) && 
            (normalizedVaadin.length() == normalizedSpring.length() || 
             normalizedVaadin.charAt(normalizedSpring.length()) == '/')) {
            return true;
        }
        
        // Check if vaadin path is a prefix of spring path
        if (normalizedSpring.startsWith(normalizedVaadin) && 
            (normalizedSpring.length() == normalizedVaadin.length() || 
             normalizedSpring.charAt(normalizedVaadin.length()) == '/')) {
            return true;
        }
        
        return false;
    }

    private String normalizePath(String path) {
        if (path == null) return "";
        String normalized = path.replaceAll("\\{[^}]+\\}", "");
        if (!normalized.startsWith("/")) normalized = "/" + normalized;
        if (normalized.endsWith("/") && normalized.length() > 1) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    private boolean isExcludedPath(String path) {
        if (path == null) return false;
        return path.startsWith("/actuator") || path.startsWith("/health") 
            || path.startsWith("/metrics") || path.startsWith("/info")
            || path.startsWith("/public");
    }

    private boolean hasSpringSecurityAnnotation(ControllerEndpoint endpoint) {
        return endpoint.preAuthorizeExpression() != null 
            || endpoint.postAuthorizeExpression() != null
            || !endpoint.securedRoles().isEmpty()
            || !endpoint.rolesAllowed().isEmpty()
            || endpoint.methodAnnotations().stream().anyMatch(a -> 
                a.equals("PreAuthorize") || a.equals("PostAuthorize") || a.equals("Secured") || a.equals("RolesAllowed"))
            || endpoint.classAnnotations().stream().anyMatch(a -> 
                a.equals("PreAuthorize") || a.equals("PostAuthorize") || a.equals("Secured") || a.equals("RolesAllowed"));
    }

    private String getSpringSecurityDetails(ControllerEndpoint endpoint) {
        List<String> details = new ArrayList<>();
        if (endpoint.preAuthorizeExpression() != null) details.add("@PreAuthorize: " + endpoint.preAuthorizeExpression());
        if (endpoint.postAuthorizeExpression() != null) details.add("@PostAuthorize: " + endpoint.postAuthorizeExpression());
        if (!endpoint.securedRoles().isEmpty()) details.add("@Secured: " + String.join(", ", endpoint.securedRoles()));
        if (!endpoint.rolesAllowed().isEmpty()) details.add("@RolesAllowed: " + String.join(", ", endpoint.rolesAllowed()));
        return String.join("; ", details);
    }

    private Set<String> extractRolesFromSpel(String spel) {
        Set<String> roles = new HashSet<>();
        if (spel == null) return roles;
        
        // Match hasRole('ROLE_NAME') - single role
        java.util.regex.Pattern rolePattern = java.util.regex.Pattern.compile("hasRole\\(['\"]([^'\"]+)['\"]\\)");
        java.util.regex.Matcher matcher = rolePattern.matcher(spel);
        while (matcher.find()) {
            String rolesStr = matcher.group(1);
            for (String role : rolesStr.split(",")) {
                roles.add(role.trim());
            }
        }
        
        // Match hasAnyRole('ROLE1', 'ROLE2', ...) - multiple roles
        java.util.regex.Pattern anyRolePattern = java.util.regex.Pattern.compile("hasAnyRole\\(([^)]+)\\)");
        matcher = anyRolePattern.matcher(spel);
        while (matcher.find()) {
            String args = matcher.group(1);
            // Extract all quoted strings
            java.util.regex.Pattern quotedPattern = java.util.regex.Pattern.compile("['\"]([^'\"]+)['\"]");
            java.util.regex.Matcher quotedMatcher = quotedPattern.matcher(args);
            while (quotedMatcher.find()) {
                roles.add(quotedMatcher.group(1).trim());
            }
        }
        
        // Match hasAuthority('AUTHORITY')
        java.util.regex.Pattern authPattern = java.util.regex.Pattern.compile("hasAuthority\\(['\"]([^'\"]+)['\"]\\)");
        matcher = authPattern.matcher(spel);
        while (matcher.find()) {
            roles.add(matcher.group(1));
        }
        
        return roles;
    }

    private List<SpelExpression.SpelReference> extractSpelReferences(String spel, ControllerEndpoint endpoint) {
        List<SpelExpression.SpelReference> references = new ArrayList<>();
        if (spel == null) return references;

        Map<String, String> paramContext = new HashMap<>();
        if (endpoint.parameterNames() != null && endpoint.parameterTypes() != null) {
            for (int i = 0; i < Math.min(endpoint.parameterNames().size(), endpoint.parameterTypes().size()); i++) {
                paramContext.put(endpoint.parameterNames().get(i), endpoint.parameterTypes().get(i));
            }
        }

        // Extract bean references @beanName
        java.util.regex.Pattern beanPattern = java.util.regex.Pattern.compile("@([a-zA-Z_][a-zA-Z0-9_]*)");
        java.util.regex.Matcher matcher = beanPattern.matcher(spel);
        while (matcher.find()) {
            references.add(spelResolver.resolveReference("@" + matcher.group(1), paramContext));
        }

        // Extract type references T(Type)
        java.util.regex.Pattern typePattern = java.util.regex.Pattern.compile("T\\(([^)]+)\\)");
        matcher = typePattern.matcher(spel);
        while (matcher.find()) {
            references.add(spelResolver.resolveReference("T(" + matcher.group(1) + ")", paramContext));
        }

        // Extract parameter references #paramName
        java.util.regex.Pattern paramPattern = java.util.regex.Pattern.compile("#([a-zA-Z_][a-zA-Z0-9_]*)");
        matcher = paramPattern.matcher(spel);
        while (matcher.find()) {
            references.add(spelResolver.resolveReference("#" + matcher.group(1), paramContext));
        }

        return references;
    }
}