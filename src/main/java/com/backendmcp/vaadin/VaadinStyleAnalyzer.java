package com.backendmcp.vaadin;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.stmt.*;
import com.github.javaparser.ast.visitor.VoidVisitorAdapter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * Analyzes Vaadin views for styling consistency issues.
 * <p>
 * Detects:
 * <ul>
 *   <li>Hardcoded hex colors instead of theme variables</li>
 *   <li>Missing theme variants (e.g., Lumo.TEXT_PRIMARY, Lumo.TEXT_CONTRAST)</li>
 *   <li>Inconsistent border-radius values</li>
 *   <li>Inconsistent padding/margin values</li>
 *   <li>Hardcoded component sizes instead of theme-based sizing</li>
 *   <li>Components not using shared CSS classes</li>
 * </ul>
 */
public class VaadinStyleAnalyzer {

    private final JavaParser parser;

    // Common theme color variables that should be used instead of hex codes
    private static final Set<String> THEME_COLOR_VARIABLES = Set.of(
        "lumo-primary-color", "lumo-primary-text-color", "lumo-secondary-color",
        "lumo-secondary-text-color", "lumo-tertiary-color", "lumo-tertiary-text-color",
        "lumo-success-color", "lumo-success-text-color", "lumo-error-color",
        "lumo-error-text-color", "lumo-warning-color", "lumo-warning-text-color",
        "lumo-contrast", "lumo-contrast-90pct", "lumo-contrast-80pct", "lumo-contrast-70pct",
        "lumo-contrast-60pct", "lumo-contrast-50pct", "lumo-contrast-40pct", "lumo-contrast-30pct",
        "lumo-contrast-20pct", "lumo-contrast-10pct", "lumo-base-color", "lumo-base-text-color"
    );

    // Common theme size variables
    private static final Set<String> THEME_SIZE_VARIABLES = Set.of(
        "lumo-size-xs", "lumo-size-s", "lumo-size-m", "lumo-size-l", "lumo-size-xl",
        "lumo-border-radius", "lumo-border-radius-s", "lumo-border-radius-m", "lumo-border-radius-l"
    );

    public VaadinStyleAnalyzer() {
        this.parser = new JavaParser();
    }

    public VaadinStyleReport analyze(Path vaadinRoot) {
        return analyze(vaadinRoot, null);
    }

    public VaadinStyleReport analyze(Path vaadinRoot, com.backendmcp.config.DriftInspectorConfig config) {
        List<VaadinStyleIssue> allIssues = new ArrayList<>();
        AtomicInteger totalViews = new AtomicInteger(0);

        try {
            Files.walk(vaadinRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<VaadinStyleIssue> fileIssues = analyzeFile(file);
                        if (!fileIssues.isEmpty()) {
                            allIssues.addAll(fileIssues);
                            totalViews.incrementAndGet();
                        }
                    } catch (Exception e) {
                        // Skip parse errors
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk Vaadin directory: " + e.getMessage(), e);
        }

        List<VaadinStyleIssue> filtered = com.backendmcp.model.FindingFilter.filter(
                allIssues,
                VaadinStyleIssue::severity,
                VaadinStyleIssue::confidence,
                VaadinStyleIssue::ruleId,
                config);
        int critical = (int) filtered.stream().filter(i -> "Critical".equalsIgnoreCase(i.severity())).count();
        int high = (int) filtered.stream().filter(i -> "High".equalsIgnoreCase(i.severity())).count();
        int medium = (int) filtered.stream().filter(i -> "Medium".equalsIgnoreCase(i.severity())).count();
        int low = (int) filtered.stream().filter(i -> "Low".equalsIgnoreCase(i.severity())).count();

        return new VaadinStyleReport(filtered, totalViews.get(), filtered.size(), critical, high, medium, low);
    }

    private List<VaadinStyleIssue> analyzeFile(Path file) {
        List<VaadinStyleIssue> issues = new ArrayList<>();

        try {
            CompilationUnit cu = parser.parse(file).getResult().orElseThrow();

            cu.findAll(ClassOrInterfaceDeclaration.class).forEach(clazz -> {
                String className = clazz.getFullyQualifiedName().orElse(clazz.getNameAsString());
                String routePath = getRoutePath(clazz).orElse("");

                if (!hasRouteAnnotation(clazz)) {
                    return;
                }

                analyzeViewStyle(clazz, className, routePath, issues);
            });
        } catch (Exception e) {
            // Skip parse errors
        }

        return issues;
    }

    private void analyzeViewStyle(ClassOrInterfaceDeclaration clazz, String className,
                                   String routePath, List<VaadinStyleIssue> issues) {

        clazz.getMethods().forEach(method ->
            method.getBody().ifPresent(body ->
                analyzeBlock(body, className, routePath, issues, method.getNameAsString())));

        clazz.getConstructors().forEach(ctor ->
            ctor.getChildNodes().forEach(child -> {
                if (child instanceof com.github.javaparser.ast.stmt.Statement stmt) {
                    analyzeStatement(stmt, className, routePath, issues, ctor.getNameAsString());
                }
            }));

        clazz.findAll(InitializerDeclaration.class).forEach(init ->
            init.getChildNodes().forEach(child -> {
                if (child instanceof com.github.javaparser.ast.stmt.Statement stmt) {
                    analyzeStatement(stmt, className, routePath, issues, "initializer");
                }
            }));
    }

    private void analyzeBlock(BlockStmt block, String className,
                               String routePath, List<VaadinStyleIssue> issues, String context) {
        block.getStatements().forEach(stmt ->
            analyzeStatement(stmt, className, routePath, issues, context));
    }

    private void analyzeStatement(com.github.javaparser.ast.stmt.Statement stmt,
                                   String className, String routePath,
                                   List<VaadinStyleIssue> issues, String context) {

        stmt.findAll(MethodCallExpr.class).forEach(call ->
            analyzeMethodCall(call, className, routePath, issues));

        stmt.findAll(ObjectCreationExpr.class).forEach(creation ->
            analyzeObjectCreation(creation, className, routePath, issues));

        stmt.findAll(BlockStmt.class).forEach(block ->
            analyzeBlock(block, className, routePath, issues, context));
    }

    private void analyzeMethodCall(MethodCallExpr call, String className,
                                   String routePath, List<VaadinStyleIssue> issues) {
        String methodName = call.getNameAsString();
        String scope = call.getScope()
            .map(s -> s.toString())
            .orElse("");

        // Check for hardcoded hex colors
        checkHardcodedColor(call, methodName, scope, className, routePath, issues);

        // Check for missing theme variants on components
        checkMissingThemeVariant(call, methodName, scope, className, routePath, issues);

        // Check for hardcoded border-radius
        checkHardcodedBorderRadius(call, methodName, scope, className, routePath, issues);

        // Check for hardcoded padding/margin
        checkHardcodedSpacing(call, methodName, scope, className, routePath, issues);

        // Check for hardcoded component sizes
        checkHardcodedComponentSize(call, methodName, scope, className, routePath, issues);

        // Check for components without CSS classes
        checkMissingCssClass(call, methodName, scope, className, routePath, issues);
    }

    private void analyzeObjectCreation(ObjectCreationExpr creation, String className,
                                       String routePath, List<VaadinStyleIssue> issues) {
        String typeName = creation.getType().toString();

        // Check for components without CSS class assignment
        if (isComponentType(typeName)) {
            issues.add(new VaadinStyleIssue(
                className, routePath,
                "MissingCssClass", "Low",
                "Component '" + typeName + "' created without CSS class - styling may be inconsistent",
                typeName,
                "Add addClassName() with a shared CSS class name for consistent styling",
                "LOW", "VAADIN_STYLE_MISSING_CSS_CLASS",
                java.util.List.of("view=" + className, "element=" + typeName),
                java.util.Map.of("viewClass", className, "routePath", routePath, "element", typeName)
            ));
        }
    }

    private void checkHardcodedColor(MethodCallExpr call, String methodName, String scope,
                                     String className, String routePath,
                                     List<VaadinStyleIssue> issues) {
        // Check color-related methods
        Set<String> colorMethods = Set.of(
            "setColor", "setBackgroundColor", "setTextColor", "setBorderColor",
            "setFillColor", "setStrokeColor"
        );

        if (!colorMethods.contains(methodName) || call.getArguments().isEmpty()) {
            return;
        }

        Expression arg = call.getArguments().get(0);
        String argStr = arg.toString();

        // Check if it's a hex color literal
        if (argStr.matches("^#[0-9A-Fa-f]{3,8}$") ||
            argStr.matches("^\"#[0-9A-Fa-f]{3,8}\"$")) {
            issues.add(new VaadinStyleIssue(
                className, routePath,
                "HardcodedColor", "High",
                "Hardcoded color '" + argStr + "' used in " + methodName + "() - use theme color variable instead",
                scope + "." + methodName + "(" + argStr + ")",
                "Replace with theme variable like var(--lumo-primary-color) or Lumo color constant",
                "HIGH", "VAADIN_STYLE_HARDCODED_COLOR",
                java.util.List.of("view=" + className, "element=" + scope + "." + methodName, "value=" + argStr),
                java.util.Map.of("viewClass", className, "routePath", routePath, "element", scope)
            ));
        }
    }

    private void checkMissingThemeVariant(MethodCallExpr call, String methodName,
                                          String scope, String className,
                                          String routePath, List<VaadinStyleIssue> issues) {
        // Check for components that should use theme variants
        Set<String> componentMethods = Set.of(
            "addClassName", "setThemeName", "getStyle"
        );

        // Check TextField, Button, ComboBox etc. for missing theme variants
        if (call.getArguments().size() >= 1) {
            Expression firstArg = call.getArguments().get(0);
            String argStr = firstArg.toString();

            // Check for text input components without theme variant
            if (methodName.equals("add") && (argStr.contains("TextField") ||
                argStr.contains("TextArea") || argStr.contains("PasswordField") ||
                argStr.contains("EmailField") || argStr.contains("NumberField"))) {
                // Check if the component already has a theme variant applied elsewhere
                // This is a simplified check
                issues.add(new VaadinStyleIssue(
                    className, routePath,
                    "MissingThemeVariant", "Medium",
                    "Input component '" + argStr + "' created without explicit theme variant - may look inconsistent",
                    scope + ".add(" + argStr + ")",
                    "Add addClassName(Lumo.TEXT_FIELD) or similar theme variant class",
                    "MEDIUM", "VAADIN_STYLE_MISSING_THEME_VARIANT",
                    java.util.List.of("view=" + className, "element=" + argStr),
                    java.util.Map.of("viewClass", className, "routePath", routePath, "element", argStr)
                ));
            }
        }
    }

    private void checkHardcodedBorderRadius(MethodCallExpr call, String methodName,
                                            String scope, String className,
                                            String routePath, List<VaadinStyleIssue> issues) {
        Set<String> borderMethods = Set.of("setBorderRadius", "setBorder");

        if (!borderMethods.contains(methodName) || call.getArguments().isEmpty()) {
            return;
        }

        Expression arg = call.getArguments().get(0);
        String argStr = arg.toString();

        if (argStr.matches("^\\d+px$") || argStr.matches("^\"\\d+px\"$")) {
            issues.add(new VaadinStyleIssue(
                className, routePath,
                "HardcodedBorderRadius", "Medium",
                "Hardcoded border-radius '" + argStr + "' used in " + methodName + "() - use theme variable instead",
                scope + "." + methodName + "(" + argStr + ")",
                "Use var(--lumo-border-radius) or Lumo size constant instead",
                "MEDIUM", "VAADIN_STYLE_HARDCODED_BORDER_RADIUS",
                java.util.List.of("view=" + className, "element=" + scope + "." + methodName, "value=" + argStr),
                java.util.Map.of("viewClass", className, "routePath", routePath, "element", scope)
            ));
        }
    }

    private void checkHardcodedSpacing(MethodCallExpr call, String methodName,
                                       String scope, String className,
                                       String routePath, List<VaadinStyleIssue> issues) {
        Set<String> spacingMethods = Set.of(
            "setPadding", "setMargin", "setPaddingTop", "setPaddingBottom",
            "setPaddingLeft", "setPaddingRight", "setMarginTop", "setMarginBottom",
            "setMarginLeft", "setMarginRight"
        );

        if (!spacingMethods.contains(methodName) || call.getArguments().isEmpty()) {
            return;
        }

        Expression arg = call.getArguments().get(0);
        String argStr = arg.toString();

        if (argStr.matches("^\\d+px$") || argStr.matches("^\"\\d+px\"$")) {
            issues.add(new VaadinStyleIssue(
                className, routePath,
                "HardcodedSpacing", "Medium",
                "Hardcoded spacing value '" + argStr + "' used in " + methodName + "() - use theme variable instead",
                scope + "." + methodName + "(" + argStr + ")",
                "Use theme spacing variable or Lumo size constant instead",
                "MEDIUM", "VAADIN_STYLE_HARDCODED_SPACING",
                java.util.List.of("view=" + className, "element=" + scope + "." + methodName, "value=" + argStr),
                java.util.Map.of("viewClass", className, "routePath", routePath, "element", scope)
            ));
        }
    }

    private void checkHardcodedComponentSize(MethodCallExpr call, String methodName,
                                             String scope, String className,
                                             String routePath, List<VaadinStyleIssue> issues) {
        // Check component sizing (not layout containers)
        Set<String> sizeMethods = Set.of("setWidth", "setHeight");

        if (!sizeMethods.contains(methodName) || call.getArguments().isEmpty()) {
            return;
        }

        // Skip layout containers
        if (isLayoutContainer(scope)) {
            return;
        }

        Expression arg = call.getArguments().get(0);
        String argStr = arg.toString();

        if (argStr.matches("^\\d+px$") || argStr.matches("^\"\\d+px\"$")) {
            issues.add(new VaadinStyleIssue(
                className, routePath,
                "HardcodedComponentSize", "Medium",
                "Hardcoded component size '" + argStr + "' used in " + methodName + "() - use theme size variable instead",
                scope + "." + methodName + "(" + argStr + ")",
                "Use theme size variable (lumo-size-m, etc.) or relative sizing instead",
                "MEDIUM", "VAADIN_STYLE_HARDCODED_COMPONENT_SIZE",
                java.util.List.of("view=" + className, "element=" + scope + "." + methodName, "value=" + argStr),
                java.util.Map.of("viewClass", className, "routePath", routePath, "element", scope)
            ));
        }
    }

    private void checkMissingCssClass(MethodCallExpr call, String methodName,
                                      String scope, String className,
                                      String routePath, List<VaadinStyleIssue> issues) {
        // Check if component is created without CSS class
        // This is handled in analyzeObjectCreation
    }

    private boolean isLayoutContainer(String scope) {
        return scope.contains("VerticalLayout") ||
               scope.contains("HorizontalLayout") ||
               scope.contains("FormLayout") ||
               scope.contains("Div") ||
               scope.contains("FlexLayout") ||
               scope.contains("AppBarLayout") ||
               scope.contains("RouterLayout");
    }

    private boolean isComponentType(String typeName) {
        return typeName.contains("Button") ||
               typeName.contains("TextField") ||
               typeName.contains("ComboBox") ||
               typeName.contains("Button") ||
               typeName.contains("Grid") ||
               typeName.contains("DatePicker") ||
               typeName.contains("CheckBox") ||
               typeName.contains("RadioButtonGroup") ||
               typeName.contains("Upload") ||
               typeName.contains("Tabs") ||
               typeName.contains("Accordion") ||
               typeName.contains("Dialog") ||
               typeName.contains("Notification") ||
               typeName.contains("TextArea") ||
               typeName.contains("PasswordField") ||
               typeName.contains("EmailField") ||
               typeName.contains("NumberField") ||
               typeName.contains("TimePicker") ||
               typeName.contains("Checkbox") ||
               typeName.contains("Select") ||
               typeName.contains("ListBox") ||
               typeName.contains("TreeGrid") ||
               typeName.contains("Tree") ||
               typeName.contains("TabSheet") ||
               typeName.contains("SplitLayout") ||
               typeName.contains("MenuBar") ||
               typeName.contains("ContextMenu") ||
               typeName.contains("Tooltip") ||
               typeName.contains("MessageInput") ||
               typeName.contains("Chat") ||
               typeName.contains("Board") ||
               typeName.contains("Icon") ||
               typeName.contains("Avatar") ||
               typeName.contains("ProgressBar") ||
               typeName.contains("Slider") ||
               typeName.contains("RangeSlider");
    }

    private Optional<String> getRoutePath(ClassOrInterfaceDeclaration clazz) {
        for (AnnotationExpr annotation : clazz.getAnnotations()) {
            if (!annotation.getNameAsString().equals("Route")) continue;

            if (annotation instanceof NormalAnnotationExpr) {
                NormalAnnotationExpr normal = (NormalAnnotationExpr) annotation;
                Optional<com.github.javaparser.ast.expr.MemberValuePair> valuePair = normal.getPairs().stream()
                    .filter(p -> p.getNameAsString().equals("value") || p.getNameAsString().equals("path"))
                    .findFirst();

                if (valuePair.isPresent()) {
                    String value = valuePair.get().getValue().toString().replace("\"", "");
                    if (value.isEmpty() || value.equals("")) {
                        return Optional.of("/");
                    }
                    String v = value;
                    if (!v.startsWith("/")) v = "/" + v;
                    return Optional.of(v);
                }
            } else if (annotation instanceof SingleMemberAnnotationExpr single) {
                String value = single.getMemberValue().toString().replace("\"", "");
                if (value.isEmpty() || value.equals("")) {
                    return Optional.of("/");
                }
                String v = value;
                if (!v.startsWith("/")) v = "/" + v;
                return Optional.of(v);
            } else if (annotation.getNameAsString().equals("Route")) {
                return Optional.of("/");
            }
        }
        return Optional.empty();
    }

    private boolean hasRouteAnnotation(ClassOrInterfaceDeclaration clazz) {
        return clazz.getAnnotations().stream()
            .anyMatch(a -> a.getNameAsString().equals("Route"));
    }
}
