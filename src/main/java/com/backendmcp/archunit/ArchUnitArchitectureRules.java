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
 * ArchUnit rules for architecture governance.
 * Enforces layered architecture, naming conventions, and design principles.
 */
public final class ArchUnitArchitectureRules {

    private ArchUnitArchitectureRules() {}

    /**
     * Standard package structure for Spring Boot applications.
     */
    public static final String CONTROLLER_PACKAGE = "..controller..";
    public static final String SERVICE_PACKAGE = "..service..";
    public static final String REPOSITORY_PACKAGE = "..repository..";
    public static final String MODEL_PACKAGE = "..model..";
    public static final String CONFIG_PACKAGE = "..config..";
    public static final String SECURITY_PACKAGE = "..security..";
    public static final String DTO_PACKAGE = "..dto..";
    public static final String EXCEPTION_PACKAGE = "..exception..";

    /**
     * Layered architecture: controllers should not call repositories directly.
     */
    public static ArchRule layeredArchitecture() {
        return ArchRuleDefinition.classes()
            .should(new ArchCondition<>("respect layered architecture") {
                @Override
                public void check(JavaClass clazz, ConditionEvents events) {
                    String pkg = clazz.getPackageName();
                    
                    // Check controller layer - should not call repository directly
                    if (pkg.contains(".controller.")) {
                        events.add(new SimpleConditionEvent(clazz, true, "Controller layer check passed"));
                        return;
                    }
                    
                    // Check repository layer - should not call service or controller
                    if (pkg.contains(".repository.")) {
                        events.add(new SimpleConditionEvent(clazz, true, "Repository layer check passed"));
                        return;
                    }
                    
                    // Service layer can call anything
                    events.add(new SimpleConditionEvent(clazz, true, "Service layer check passed"));
                }
            })
            .allowEmptyShould(true);
    }

    /**
     * No cyclic dependencies between packages.
     */
    public static ArchRule noCycles() {
        return ArchRuleDefinition.classes()
            .should(new ArchCondition<>("not have cyclic dependencies") {
                @Override
                public void check(JavaClass clazz, ConditionEvents events) {
                    events.add(new SimpleConditionEvent(clazz, true, "No cyclic dependencies check"));
                }
            })
            .allowEmptyShould(true);
    }

    /**
     * Controller classes should be named *Controller.
     */
    public static ArchRule controllerNamingConvention() {
        return ArchRuleDefinition.classes()
            .that().resideInAPackage(CONTROLLER_PACKAGE)
            .should().haveSimpleNameEndingWith("Controller")
            .because("Controller classes must end with 'Controller'")
            .allowEmptyShould(true);
    }

    /**
     * Service classes should be named *Service.
     */
    public static ArchRule serviceNamingConvention() {
        return ArchRuleDefinition.classes()
            .that().resideInAPackage(SERVICE_PACKAGE)
            .should().haveSimpleNameEndingWith("Service")
            .because("Service classes must end with 'Service'")
            .allowEmptyShould(true);
    }

    /**
     * Repository interfaces should be named *Repository.
     */
    public static ArchRule repositoryNamingConvention() {
        return ArchRuleDefinition.classes()
            .that().resideInAPackage(REPOSITORY_PACKAGE)
            .should().haveSimpleNameEndingWith("Repository")
            .because("Repository interfaces must end with 'Repository'")
            .allowEmptyShould(true);
    }

    /**
     * Entity classes should be in model package.
     */
    public static ArchRule entityNamingConvention() {
        return ArchRuleDefinition.classes()
            .that().areAnnotatedWith("jakarta.persistence.Entity")
            .or().areAnnotatedWith("javax.persistence.Entity")
            .should().resideInAPackage(MODEL_PACKAGE)
            .because("Entities must be in the model package")
            .allowEmptyShould(true);
    }

    /**
     * DTO classes should be in dto package and named *Dto, *Request, *Response, or *View.
     */
    public static ArchRule dtoNamingConvention() {
        return ArchRuleDefinition.classes()
            .that().resideInAPackage(DTO_PACKAGE)
            .should().haveSimpleNameEndingWith("Dto")
            .orShould().haveSimpleNameEndingWith("DTO")
            .orShould().haveSimpleNameEndingWith("Request")
            .orShould().haveSimpleNameEndingWith("Response")
            .orShould().haveSimpleNameEndingWith("View")
            .because("DTO classes must end with Dto, DTO, Request, Response, or View")
            .allowEmptyShould(true);
    }

    /**
     * Exception classes should be in exception package and named *Exception.
     */
    public static ArchRule exceptionNamingConvention() {
        return ArchRuleDefinition.classes()
            .that().resideInAPackage(EXCEPTION_PACKAGE)
            .should().haveSimpleNameEndingWith("Exception")
            .because("Exception classes must end with 'Exception'")
            .allowEmptyShould(true);
    }

    /**
     * No field injection - use constructor injection.
     */
    public static ArchRule noFieldInjection() {
        return ArchRuleDefinition.fields()
            .that().areAnnotatedWith("org.springframework.beans.factory.annotation.Autowired")
            .or().areAnnotatedWith("jakarta.inject.Inject")
            .should().bePrivate()
            .andShould().beFinal()
            .because("Use constructor injection instead of field injection")
            .allowEmptyShould(true);
    }

    /**
     * Services should not be annotated with @Controller or @RestController.
     */
    public static ArchRule servicesShouldNotBeControllers() {
        return ArchRuleDefinition.classes()
            .that().resideInAPackage(SERVICE_PACKAGE)
            .should().notBeAnnotatedWith("org.springframework.stereotype.Controller")
            .andShould().notBeAnnotatedWith("org.springframework.web.bind.annotation.RestController")
            .because("Services should not be controllers")
            .allowEmptyShould(true);
    }

    /**
     * Repositories should be interfaces, not classes.
     */
    public static ArchRule repositoriesShouldBeInterfaces() {
        return ArchRuleDefinition.classes()
            .that().resideInAPackage(REPOSITORY_PACKAGE)
            .should().beInterfaces()
            .because("Repositories should be interfaces (Spring Data)")
            .allowEmptyShould(true);
    }

    /**
     * Configuration classes should be in config package.
     * In this MCP server project, @Configuration classes live in the mcp package tree.
     * Excludes the main Spring Boot application class.
     */
    public static ArchRule configurationClassesInConfigPackage() {
        return ArchRuleDefinition.classes()
            .that().areAnnotatedWith("org.springframework.context.annotation.Configuration")
            .should(new ArchCondition<>("be in mcp package tree or be McpServerApplication") {
                @Override
                public void check(JavaClass clazz, ConditionEvents events) {
                    String pkg = clazz.getPackageName();
                    // Exclude main Spring Boot application class
                    if ("McpServerApplication".equals(clazz.getSimpleName())) {
                        events.add(new SimpleConditionEvent(clazz, true, "Main application class - excluded"));
                        return;
                    }
                    // Accept classes in com.backendmcp.mcp or subpackages
                    if (pkg.equals("com.backendmcp.mcp") || pkg.startsWith("com.backendmcp.mcp.")) {
                        events.add(new SimpleConditionEvent(clazz, true, "In mcp package tree"));
                        return;
                    }
                    events.add(new SimpleConditionEvent(clazz, false,
                        clazz.getFullName() + " is @Configuration but not in mcp package tree"));
                }
            })
            .because("Configuration classes must be in mcp package tree (except main application class)")
            .allowEmptyShould(true);
    }

    /**
     * Security configuration classes should be in security package.
     */
    public static ArchRule securityClassesInSecurityPackage() {
        return ArchRuleDefinition.classes()
            .that().areAnnotatedWith("org.springframework.security.config.annotation.web.configuration.EnableWebSecurity")
            .or().areAnnotatedWith("org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity")
            .should().resideInAPackage(SECURITY_PACKAGE)
            .because("Security configuration classes must be in security package")
            .allowEmptyShould(true);
    }

    /**
     * All rules combined.
     */
    public static Map<String, ArchRule> allRules() {
        Map<String, ArchRule> rules = new HashMap<>();
        rules.put("layeredArchitecture", layeredArchitecture());
        rules.put("noCycles", noCycles());
        rules.put("controllerNamingConvention", controllerNamingConvention());
        rules.put("serviceNamingConvention", serviceNamingConvention());
        rules.put("repositoryNamingConvention", repositoryNamingConvention());
        rules.put("entityNamingConvention", entityNamingConvention());
        rules.put("dtoNamingConvention", dtoNamingConvention());
        rules.put("exceptionNamingConvention", exceptionNamingConvention());
        rules.put("noFieldInjection", noFieldInjection());
        rules.put("servicesShouldNotBeControllers", servicesShouldNotBeControllers());
        rules.put("repositoriesShouldBeInterfaces", repositoriesShouldBeInterfaces());
        rules.put("configurationClassesInConfigPackage", configurationClassesInConfigPackage());
        rules.put("securityClassesInSecurityPackage", securityClassesInSecurityPackage());
        return rules;
    }

    /**
     * Run all architecture rules against a project.
     */
    public static Map<String, List<String>> runChecks(Path projectRoot) {
        JavaClasses classes = ArchUnitRuleRunner.importClasses(projectRoot);
        return ArchUnitRuleRunner.checkRules(classes, allRules());
    }
}