package com.backendmcp.archunit;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaType;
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
 * ArchUnit rules for repository/query optimization.
 * Prevents N+1 queries, lazy loading issues, and ensures proper fetch strategies.
 */
public final class ArchUnitRepositoryRules {

    private ArchUnitRepositoryRules() {}

    /**
     * Repository methods should not return JPA entities directly.
     * They should return DTOs, projections, or interfaces to avoid lazy loading in upper layers.
     */
    public static ArchRule repositoryMethodsShouldNotReturnEntities() {
        return ArchRuleDefinition.methods()
            .that().areDeclaredInClassesThat().resideInAPackage("..repository..")
            .and().arePublic()
            .should(new ArchCondition<>("return DTOs, projections, or interfaces, not JPA entities") {
                @Override
                public void check(JavaMethod method, ConditionEvents events) {
                    var returnType = method.getReturnType();
                    if (returnType == null) {
                        events.add(new SimpleConditionEvent(method, true, ""));
                        return;
                    }

                    String typeName = returnType.getName();
                    
                    // Allow common non-entity return types
                    if (isAllowedReturnType(typeName)) {
                        events.add(new SimpleConditionEvent(method, true, ""));
                        return;
                    }

                    // Check if it's an entity (has @Entity annotation)
                    if (hasEntityAnnotation(returnType)) {
                        events.add(new SimpleConditionEvent(method, false,
                            method.getFullName() + " returns JPA entity " + typeName + " directly (use DTO/projection instead)"));
                    } else if (isCollectionOfEntities(returnType)) {
                        events.add(new SimpleConditionEvent(method, false,
                            method.getFullName() + " returns collection of JPA entities (use DTO/projection instead)"));
                    } else {
                        events.add(new SimpleConditionEvent(method, true, ""));
                    }
                }

                private boolean isAllowedReturnType(String typeName) {
                    return typeName.startsWith("java.util.") && !typeName.contains("List") && !typeName.contains("Set")
                        || typeName.equals("void")
                        || typeName.startsWith("org.springframework.data.domain.")
                        || typeName.startsWith("org.springframework.data.repository.")
                        || typeName.contains("Projection")
                        || typeName.contains("DTO")
                        || typeName.contains("Dto")
                        || typeName.endsWith("Response")
                        || typeName.endsWith("View");
                }

                private boolean hasEntityAnnotation(JavaType type) {
                    // JavaType doesn't have isAnnotatedWith in ArchUnit 1.2.1
                    // Use fallback: check by name pattern
                    String name = type.getName();
                    return name.contains("Entity") || name.endsWith("Model");
                }

                private boolean isCollectionOfEntities(JavaType returnType) {
                    // Simplified check - just check if it's a generic collection type
                    String typeName = returnType.getName();
                    return typeName.contains("List") || typeName.contains("Set") || typeName.contains("Collection");
                }
            })
            .allowEmptyShould(true);
    }

    /**
     * Repository query methods should use @EntityGraph or @Query with fetch joins
     * for associations that are commonly accessed together.
     */
    public static ArchRule findByMethodsShouldConsiderFetchJoins() {
        return ArchRuleDefinition.methods()
            .that().areDeclaredInClassesThat().resideInAPackage("..repository..")
            .and().haveNameMatching("^findBy.*")
            .should(new ArchCondition<>("consider @EntityGraph or fetch joins for associations") {
                @Override
                public void check(JavaMethod method, ConditionEvents events) {
                    boolean hasEntityGraph = method.isAnnotatedWith("org.springframework.data.jpa.repository.EntityGraph");
                    boolean hasQueryWithJoin = method.isAnnotatedWith("org.springframework.data.jpa.repository.Query") 
                        && method.getAnnotationOfType("org.springframework.data.jpa.repository.Query")
                            .get("value")
                            .map(v -> v.toString().toLowerCase().contains("join"))
                            .orElse(false);

                    if (hasEntityGraph || hasQueryWithJoin) {
                        events.add(new SimpleConditionEvent(method, true, ""));
                    } else {
                        // This is a warning, not a hard failure
                        events.add(new SimpleConditionEvent(method, true,
                            method.getFullName() + " consider adding @EntityGraph or JOIN FETCH for associations"));
                    }
                }
            })
            .allowEmptyShould(true);
    }

    /**
     * Ban findAll() without pagination for large datasets.
     * findAll() should return Page<T> or Slice<T>.
     */
    public static ArchRule findAllShouldReturnPagedResult() {
        return ArchRuleDefinition.methods()
            .that().areDeclaredInClassesThat().resideInAPackage("..repository..")
            .and().haveName("findAll")
            .should(new ArchCondition<>("return Page<T> or Slice<T> for pagination") {
                @Override
                public void check(JavaMethod method, ConditionEvents events) {
                    var returnType = method.getReturnType();
                    if (returnType == null) {
                        events.add(new SimpleConditionEvent(method, false,
                            method.getFullName() + " has no return type"));
                        return;
                    }

                    String typeName = returnType.getName();
                    boolean isPaged = typeName.contains("Page") || typeName.contains("Slice")
                        || typeName.contains("Stream");

                    if (isPaged) {
                        events.add(new SimpleConditionEvent(method, true, ""));
                    } else {
                        events.add(new SimpleConditionEvent(method, false,
                            method.getFullName() + " returns " + typeName + " (should return Page<T>, Slice<T>, or Stream<T> for large datasets)"));
                    }
                }
            })
            .allowEmptyShould(true);
    }

    /**
     * Custom query methods (@Query) should not use SELECT * (fetch all columns).
     * They should explicitly list columns or use projections.
     */
    public static ArchRule customQueriesShouldNotSelectAll() {
        return ArchRuleDefinition.methods()
            .that().areDeclaredInClassesThat().resideInAPackage("..repository..")
            .and().areAnnotatedWith("org.springframework.data.jpa.repository.Query")
            .should(new ArchCondition<>("not use SELECT * or SELECT e FROM Entity e") {
                @Override
                public void check(JavaMethod method, ConditionEvents events) {
                    var annotation = method.getAnnotationOfType("org.springframework.data.jpa.repository.Query");
                    if (annotation != null) {
                        var queryOpt = annotation.get("value");
                        if (queryOpt.isPresent()) {
                            String query = queryOpt.get().toString();
                            String lowerQuery = query.toLowerCase();
                            
                            // Check for SELECT * patterns
                            if (lowerQuery.matches("(?s)select\\s+\\*\\s+from") 
                                || lowerQuery.matches("(?s)select\\s+e\\s+from\\s+\\w+\\s+e")
                                || lowerQuery.matches("(?s)from\\s+\\w+\\s+e\\s*(where|order|$)")) {
                                events.add(new SimpleConditionEvent(method, false,
                                    method.getFullName() + " uses SELECT * or SELECT e FROM Entity (specify columns or use projection)"));
                                return;
                            }
                        }
                    }
                    events.add(new SimpleConditionEvent(method, true, ""));
                }
            })
            .allowEmptyShould(true);
    }

    /**
     * All rules combined.
     */
    public static Map<String, ArchRule> allRules() {
        Map<String, ArchRule> rules = new HashMap<>();
        rules.put("repositoryMethodsShouldNotReturnEntities", repositoryMethodsShouldNotReturnEntities());
        rules.put("findByMethodsShouldConsiderFetchJoins", findByMethodsShouldConsiderFetchJoins());
        rules.put("findAllShouldReturnPagedResult", findAllShouldReturnPagedResult());
        rules.put("customQueriesShouldNotSelectAll", customQueriesShouldNotSelectAll());
        return rules;
    }

    /**
     * Run all repository rules against a project.
     */
    public static Map<String, List<String>> runChecks(Path projectRoot) {
        JavaClasses classes = ArchUnitRuleRunner.importClasses(projectRoot);
        return ArchUnitRuleRunner.checkRules(classes, allRules());
    }
}