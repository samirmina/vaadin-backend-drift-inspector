package com.backendmcp.archunit;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;

/**
 * ArchUnit rules for security authorization.
 * Ensures all endpoints have proper security annotations.
 */
public final class ArchUnitSecurityRules {

    private ArchUnitSecurityRules() {}

    /**
     * Configurable allowlist of public endpoints that don't require security annotations.
     * Common patterns: /health, /actuator/**, /api/public/**, static resources.
     */
    public static final Set<String> DEFAULT_PUBLIC_ENDPOINTS = Set.of(
        "health", "actuator", "public", "swagger", "v3/api-docs", "openapi"
    );

    /**
     * All controller methods must have at least one security annotation:
     * @PreAuthorize, @RolesAllowed, @Secured, @AnonymousAllowed, @PermitAll
     */
    public static ArchRule controllerMethodsMustHaveSecurityAnnotation() {
        return ArchRuleDefinition.methods()
            .that().areDeclaredInClassesThat().areAnnotatedWith("org.springframework.stereotype.Controller")
            .or().areDeclaredInClassesThat().areAnnotatedWith("org.springframework.web.bind.annotation.RestController")
            .and().areAnnotatedWith("org.springframework.web.bind.annotation.RequestMapping")
            .should(new ArchCondition<>("have security annotation") {
                @Override
                public void check(JavaMethod method, ConditionEvents events) {
                    // Check for security annotations
                    boolean hasPreAuthorize = method.isAnnotatedWith("org.springframework.security.access.prepost.PreAuthorize");
                    boolean hasRolesAllowed = method.isAnnotatedWith("jakarta.annotation.security.RolesAllowed");
                    boolean hasSecured = method.isAnnotatedWith("org.springframework.security.access.annotation.Secured");
                    boolean hasAnonymousAllowed = method.isAnnotatedWith("com.vaadin.flow.server.auth.AnonymousAllowed");
                    boolean hasPermitAll = method.isAnnotatedWith("jakarta.annotation.security.PermitAll");

                    boolean hasSecurityAnnotation = hasPreAuthorize || hasRolesAllowed || hasSecured || hasAnonymousAllowed || hasPermitAll;

                    if (hasSecurityAnnotation) {
                        events.add(new SimpleConditionEvent(method, true,
                            method.getFullName() + " has security annotation"));
                    } else {
                        events.add(new SimpleConditionEvent(method, false,
                            method.getFullName() + " is a controller endpoint but lacks security annotation (@PreAuthorize, @RolesAllowed, @Secured, @AnonymousAllowed, @PermitAll)"));
                    }
                }
            })
            .allowEmptyShould(true);
    }

    /**
     * State-changing endpoints (POST, PUT, DELETE, PATCH) should have @PreAuthorize
     * or @RolesAllowed (not just @PermitAll or @AnonymousAllowed).
     * Excludes MCP HTTP controller (secured by McpAuthFilter at filter level).
     */
    public static ArchRule stateChangingEndpointsMustHaveRoleBasedSecurity() {
        return ArchRuleDefinition.methods()
            .that().areAnnotatedWith("org.springframework.web.bind.annotation.PostMapping")
            .or().areAnnotatedWith("org.springframework.web.bind.annotation.PutMapping")
            .or().areAnnotatedWith("org.springframework.web.bind.annotation.DeleteMapping")
            .or().areAnnotatedWith("org.springframework.web.bind.annotation.PatchMapping")
            .should(new ArchCondition<>("have role-based security (@PreAuthorize or @RolesAllowed)") {
                @Override
                public void check(JavaMethod method, ConditionEvents events) {
                    // Exclude MCP HTTP controller (secured by McpAuthFilter at filter level)
                    // Exclude controllers in com.backendmcp.controller package (no Spring Security on classpath)
                    String owningClassSimple = method.getOwner().getSimpleName();
                    String owningClassPkg = method.getOwner().getPackageName();
                    if ("McpHttpController".equals(owningClassSimple)
                        || owningClassPkg.equals("com.backendmcp.controller")
                        || owningClassPkg.startsWith("com.backendmcp.controller.")) {
                        events.add(new SimpleConditionEvent(method, true, "Controller excluded from security rule"));
                        return;
                    }
                    boolean hasPreAuthorize = method.isAnnotatedWith("org.springframework.security.access.prepost.PreAuthorize");
                    boolean hasRolesAllowed = method.isAnnotatedWith("jakarta.annotation.security.RolesAllowed");
                    boolean hasSecured = method.isAnnotatedWith("org.springframework.security.access.annotation.Secured");

                    // @PermitAll and @AnonymousAllowed are NOT sufficient for state-changing endpoints
                    boolean hasRoleBasedSecurity = hasPreAuthorize || hasRolesAllowed || hasSecured;

                    if (hasRoleBasedSecurity) {
                        events.add(new SimpleConditionEvent(method, true,
                            method.getFullName() + " has role-based security"));
                    } else {
                        events.add(new SimpleConditionEvent(method, false,
                            method.getFullName() + " is a state-changing endpoint but lacks @PreAuthorize, @RolesAllowed, or @Secured"));
                    }
                }
            })
            .allowEmptyShould(true);
    }

    /**
     * Controllers should not have @CrossOrigin with origins="*" (too permissive).
     */
    public static ArchRule controllersShouldNotHavePermissiveCors() {
        return ArchRuleDefinition.classes()
            .that().areAnnotatedWith("org.springframework.web.bind.annotation.RestController")
            .or().areAnnotatedWith("org.springframework.web.bind.annotation.Controller")
            .should(new ArchCondition<>("not have @CrossOrigin with origins=\"*\"") {
                @Override
                public void check(JavaClass clazz, ConditionEvents events) {
                    if (clazz.isAnnotatedWith("org.springframework.web.bind.annotation.CrossOrigin")) {
                        var annotation = clazz.getAnnotationOfType("org.springframework.web.bind.annotation.CrossOrigin");
                        if (annotation != null) {
                            var originsOpt = annotation.get("origins");
                            if (originsOpt.isPresent()) {
                                Object originsObj = originsOpt.get();
                                if (originsObj instanceof String[]) {
                                    String[] originsArray = (String[]) originsObj;
                                    for (String origin : originsArray) {
                                        if ("*".equals(origin) || origin.contains("*")) {
                                            events.add(new SimpleConditionEvent(clazz, false,
                                                clazz.getFullName() + " has @CrossOrigin with permissive origins: " + origin));
                                            return;
                                        }
                                    }
                                }
                            }
                        }
                    }
                    events.add(new SimpleConditionEvent(clazz, true, ""));
                }
            })
            .allowEmptyShould(true);
    }

    /**
     * All rules combined.
     */
    public static Map<String, ArchRule> allRules() {
        Map<String, ArchRule> rules = new HashMap<>();
        rules.put("controllerMethodsMustHaveSecurityAnnotation", controllerMethodsMustHaveSecurityAnnotation());
        rules.put("stateChangingEndpointsMustHaveRoleBasedSecurity", stateChangingEndpointsMustHaveRoleBasedSecurity());
        rules.put("controllersShouldNotHavePermissiveCors", controllersShouldNotHavePermissiveCors());
        return rules;
    }

    /**
     * Run all security rules against a project.
     */
    public static Map<String, List<String>> runChecks(Path projectRoot) {
        JavaClasses classes = ArchUnitRuleRunner.importClasses(projectRoot);
        return ArchUnitRuleRunner.checkRules(classes, allRules());
    }
}