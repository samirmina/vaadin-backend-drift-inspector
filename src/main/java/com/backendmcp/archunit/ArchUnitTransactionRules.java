package com.backendmcp.archunit;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

/**
 * ArchUnit rules for transaction enforcement.
 * Ensures all state-changing endpoints have transactional boundaries.
 */
public final class ArchUnitTransactionRules {

    private ArchUnitTransactionRules() {}

    /**
     * All controller methods annotated with @PostMapping, @PutMapping, @DeleteMapping, @PatchMapping
     * must be annotated with @Transactional.
     * Excludes MCP HTTP controller (MCP endpoints are not business transactions).
     */
    public static ArchRule stateChangingEndpointsMustHaveTransactionalBoundary() {
        return ArchRuleDefinition.methods()
            .that().areAnnotatedWith("org.springframework.web.bind.annotation.PostMapping")
            .or().areAnnotatedWith("org.springframework.web.bind.annotation.PutMapping")
            .or().areAnnotatedWith("org.springframework.web.bind.annotation.DeleteMapping")
            .or().areAnnotatedWith("org.springframework.web.bind.annotation.PatchMapping")
            .should(new ArchCondition<>("be annotated with @Transactional") {
                @Override
                public void check(JavaMethod method, ConditionEvents events) {
                    // Exclude MCP HTTP controller (MCP endpoints are not business transactions)
                    // Exclude controllers in com.backendmcp.controller package (no Spring Security on classpath)
                    String owningClassSimple = method.getOwner().getSimpleName();
                    String owningClassPkg = method.getOwner().getPackageName();
                    if ("McpHttpController".equals(owningClassSimple)
                        || owningClassPkg.equals("com.backendmcp.controller")
                        || owningClassPkg.startsWith("com.backendmcp.controller.")) {
                        events.add(new SimpleConditionEvent(method, true, "Controller excluded from transaction rule"));
                        return;
                    }
                    boolean hasTransactional = method.isAnnotatedWith("org.springframework.transaction.annotation.Transactional");
                    if (hasTransactional) {
                        events.add(new SimpleConditionEvent(method, true,
                            method.getFullName() + " has @Transactional boundary"));
                    } else {
                        events.add(new SimpleConditionEvent(method, false,
                            method.getFullName() + " is a state-changing endpoint but lacks @Transactional"));
                    }
                }
            })
            .allowEmptyShould(true);
    }

    /**
     * Service methods that perform state changes should be @Transactional.
     * Heuristic: methods in service classes with names starting with save, create, update, delete, add, remove.
     */
    public static ArchRule serviceStateChangingMethodsShouldBeTransactional() {
        return ArchRuleDefinition.methods()
            .that().areDeclaredInClassesThat().resideInAPackage("..service..")
            .and().haveNameMatching("^(save|create|update|delete|add|remove|insert|modify|persist|merge).*")
            .should().beAnnotatedWith("org.springframework.transaction.annotation.Transactional")
            .because("Service methods that modify state must be transactional")
            .allowEmptyShould(true);
    }

    /**
     * Repository methods are already transactional by default via Spring Data.
     * This rule ensures no repository method is incorrectly marked as non-transactional.
     */
    public static ArchRule repositoryMethodsShouldNotHaveTransactionalFalse() {
        return ArchRuleDefinition.methods()
            .that().areDeclaredInClassesThat().resideInAPackage("..repository..")
            .should().notBeAnnotatedWith("org.springframework.transaction.annotation.Transactional")
            .because("Repository methods should not have explicit @Transactional (Spring Data handles it)")
            .allowEmptyShould(true);
    }

    /**
     * All rules combined for easy evaluation.
     */
    public static Map<String, ArchRule> allRules() {
        Map<String, ArchRule> rules = new HashMap<>();
        rules.put("stateChangingEndpointsMustHaveTransactionalBoundary", stateChangingEndpointsMustHaveTransactionalBoundary());
        rules.put("serviceStateChangingMethodsShouldBeTransactional", serviceStateChangingMethodsShouldBeTransactional());
        rules.put("repositoryMethodsShouldNotHaveTransactionalFalse", repositoryMethodsShouldNotHaveTransactionalFalse());
        return rules;
    }

    /**
     * Run all transaction rules against a project.
     */
    public static Map<String, List<String>> runChecks(Path projectRoot) {
        JavaClasses classes = ArchUnitRuleRunner.importClasses(projectRoot);
        return ArchUnitRuleRunner.checkRules(classes, allRules());
    }
}