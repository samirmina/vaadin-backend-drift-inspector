package com.backendmcp.testgen;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.Callable;

/**
 * CLI for generating tests from templates.
 */
@Command(name = "generate-test", mixinStandardHelpOptions = true, version = "1.0.0",
    description = "Generate test files from templates for Controllers, Services, Repositories, Vaadin Views, DTOs, and Entities")
public class TestGeneratorCLI implements Callable<Integer> {

    @Parameters(index = "0", description = "Template type: controller, service, repository, vaadin-view, dto, entity")
    public String templateType;

    @Option(names = {"-c", "--class"}, description = "Class name (e.g., UserController)", required = true)
    public String className;

    @Option(names = {"-p", "--package"}, description = "Package name (e.g., com.example.controller)", required = true)
    public String packageName;

    @Option(names = {"-o", "--output"}, description = "Output root directory", defaultValue = ".")
    public Path outputRoot;

    @Option(names = {"--base-path"}, description = "Controller base path (e.g., /api/users)")
    public String basePath;

    @Option(names = {"--dto"}, description = "DTO class name")
    public String dtoClass;

    @Option(names = {"--entity"}, description = "Entity class name")
    public String entityClass;

    @Option(names = {"--service"}, description = "Service class name")
    public String serviceClass;

    @Option(names = {"--repository"}, description = "Repository class name")
    public String repositoryClass;

    @Option(names = {"--id-type"}, description = "ID field type (Long, UUID, String)", defaultValue = "Long")
    public String idType;

    @Option(names = {"--id-field"}, description = "ID field name", defaultValue = "id")
    public String idField;

    @Option(names = {"--fields"}, description = "Comma-separated field names for test data")
    public String fields;

    @Option(names = {"--constructors"}, description = "Constructor declarations")
    public String constructors;

    @Option(names = {"--getters-setters"}, description = "Getter/setter method declarations")
    public String gettersSetters;

    @Option(names = {"--route"}, description = "Vaadin view route path")
    public String routePath;

    @Option(names = {"--presenter"}, description = "Presenter/ViewModel class name")
    public String presenterClass;

    @Option(names = {"--binder-fields"}, description = "Comma-separated binder field names")
    public String binderFields;

    @Option(names = {"--grid-columns"}, description = "Comma-separated grid column names")
    public String gridColumns;

    @Option(names = {"--table"}, description = "Database table name")
    public String tableName;

    @Option(names = {"--relationships"}, description = "Relationship field declarations")
    public String relationships;

    @Option(names = {"--custom-methods"}, description = "Custom query method signatures (one per line)")
    public String customMethods;

    @Option(names = {"--list"}, description = "List available template types")
    public boolean listTemplates;

    @Option(names = {"--dry-run"}, description = "Show generated content without writing")
    public boolean dryRun;

    private final TestTemplateEngine engine = new TestTemplateEngine();

    @Override
    public Integer call() throws Exception {
        if (listTemplates) {
            listAvailableTemplates();
            return 0;
        }

        if (templateType == null || templateType.isBlank()) {
            System.err.println("ERROR: Template type is required");
            System.err.println("Available types: " + String.join(", ", engine.listTemplates()));
            return 1;
        }

        Template template = engine.getTemplate(templateType);
        if (template == null) {
            System.err.println("ERROR: Unknown template type: " + templateType);
            System.err.println("Available types: " + String.join(", ", engine.listTemplates()));
            return 1;
        }

        // Build values map
        Map<String, String> values = buildValuesMap();

        // Validate required fields
        validateRequiredFields(template, values);

        // Generate
        if (dryRun) {
            String rendered = template.render(values);
            System.out.println("=== DRY RUN - Generated Test ===");
            System.out.println(rendered);
        } else {
            try {
                Path outputPath = engine.generateTest(templateType, values, outputRoot);
                System.out.println("Generated test: " + outputPath.toAbsolutePath());
            } catch (IllegalArgumentException e) {
                System.err.println("ERROR: " + e.getMessage());
                return 1;
            }
        }

        return 0;
    }

    private Map<String, String> buildValuesMap() {
        Map<String, String> values = new HashMap<>();
        values.put("className", className);
        values.put("packageName", packageName);
        values.put("packagePath", packageName.replace(".", "/"));

        if (basePath != null) values.put("basePath", basePath);
        if (dtoClass != null) values.put("dtoClass", dtoClass);
        if (entityClass != null) values.put("entityClass", entityClass);
        if (serviceClass != null) values.put("serviceClass", serviceClass);
        if (repositoryClass != null) values.put("repositoryClass", repositoryClass);
        if (idType != null) values.put("idType", idType);
        if (idField != null) values.put("idField", idField);
        if (fields != null) values.put("fields", fields);
        if (constructors != null) values.put("constructors", constructors);
        if (gettersSetters != null) values.put("gettersSetters", gettersSetters);
        if (routePath != null) values.put("routePath", routePath);
        if (presenterClass != null) values.put("presenterClass", presenterClass);
        if (binderFields != null) values.put("binderFields", binderFields);
        if (gridColumns != null) values.put("gridColumns", gridColumns);
        if (tableName != null) values.put("tableName", tableName);
        if (relationships != null) values.put("relationships", relationships);
        if (customMethods != null) values.put("customMethods", customMethods);

        // Add computed defaults
        values.putIfAbsent("dtoClass", className.replace("Controller", "Dto").replace("Service", "Dto").replace("Repository", "Dto"));
        values.putIfAbsent("entityClass", className.replace("Controller", "").replace("Service", "").replace("Repository", "").replace("View", ""));
        values.putIfAbsent("serviceClass", className.replace("Controller", "Service").replace("Repository", "Service"));
        values.putIfAbsent("repositoryClass", className.replace("Controller", "Repository").replace("Service", "Repository"));
        values.putIfAbsent("presenterClass", className.replace("View", "Presenter"));
        values.putIfAbsent("routePath", className.replace("View", "").toLowerCase());
        values.putIfAbsent("tableName", className.replace("Entity", "").toLowerCase() + "s");
        values.putIfAbsent("binderFields", "");
        values.putIfAbsent("gridColumns", "");
        values.putIfAbsent("relationships", "");
        values.putIfAbsent("customMethods", "");
        values.putIfAbsent("constructors", "");
        values.putIfAbsent("gettersSetters", "");

        // Add testId based on idType
        String idTypeValue = values.getOrDefault("idType", "Long");
        values.put("testId", getTestIdValue(idTypeValue));

        return values;
    }

    private String getTestIdValue(String idType) {
        return switch (idType.toLowerCase()) {
            case "long" -> "1L";
            case "uuid" -> "java.util.UUID.randomUUID()";
            case "string" -> "\"test-id\"";
            case "integer", "int" -> "1";
            default -> "1L";
        };
    }

    private void validateRequiredFields(Template template, Map<String, String> values) {
        for (String placeholder : template.placeholders().keySet()) {
            if (!values.containsKey(placeholder) || values.get(placeholder).isBlank()) {
                System.err.println("WARNING: Missing value for '" + placeholder + "' - " + template.placeholders().get(placeholder));
            }
        }
    }

    private void listAvailableTemplates() {
        System.out.println("Available template types:");
        for (String type : engine.listTemplates()) {
            Template t = engine.getTemplate(type);
            System.out.println("  " + type + " - " + t.name());
            System.out.println("    Placeholders:");
            for (Map.Entry<String, String> entry : t.placeholders().entrySet()) {
                System.out.println("    - " + entry.getKey() + ": " + entry.getValue());
            }
            System.out.println();
        }
    }

    public static void main(String[] args) {
        int exitCode = new CommandLine(new TestGeneratorCLI()).execute(args);
        System.exit(exitCode);
    }
}