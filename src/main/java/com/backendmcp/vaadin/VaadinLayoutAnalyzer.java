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
 * Analyzes Vaadin views for layout and positioning issues.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing alignment settings on layouts (VerticalLayout, HorizontalLayout, etc.)</li>
 *   <li>Hardcoded widths/heights (setWidth, setHeight with pixel values)</li>
 *   <li>Missing RTL/LTR language direction support</li>
 *   <li>Navigation bar placement issues</li>
 *   <li>Icon placement without proper alignment</li>
 *   <li>Missing spacing/padding on layouts</li>
 * </ul>
 */
public class VaadinLayoutAnalyzer {

    private final JavaParser parser;

    public VaadinLayoutAnalyzer() {
        this.parser = new JavaParser();
    }

    public VaadinLayoutReport analyze(Path vaadinRoot) {
        return analyze(vaadinRoot, null);
    }

    public VaadinLayoutReport analyze(Path vaadinRoot, com.backendmcp.config.DriftInspectorConfig config) {
        List<VaadinLayoutIssue> allIssues = new ArrayList<>();
        AtomicInteger totalViews = new AtomicInteger(0);

        try {
            Files.walk(vaadinRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<VaadinLayoutIssue> fileIssues = analyzeFile(file);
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

        List<VaadinLayoutIssue> filtered = com.backendmcp.model.FindingFilter.filter(
                allIssues,
                VaadinLayoutIssue::severity,
                VaadinLayoutIssue::confidence,
                VaadinLayoutIssue::ruleId,
                config);
        int critical = (int) filtered.stream().filter(i -> "Critical".equalsIgnoreCase(i.severity())).count();
        int high = (int) filtered.stream().filter(i -> "High".equalsIgnoreCase(i.severity())).count();
        int medium = (int) filtered.stream().filter(i -> "Medium".equalsIgnoreCase(i.severity())).count();
        int low = (int) filtered.stream().filter(i -> "Low".equalsIgnoreCase(i.severity())).count();

        return new VaadinLayoutReport(filtered, totalViews.get(), filtered.size(), critical, high, medium, low);
    }

    private List<VaadinLayoutIssue> analyzeFile(Path file) {
        List<VaadinLayoutIssue> issues = new ArrayList<>();

        try {
            CompilationUnit cu = parser.parse(file).getResult().orElseThrow();

            cu.findAll(ClassOrInterfaceDeclaration.class).forEach(clazz -> {
                String className = clazz.getFullyQualifiedName().orElse(clazz.getNameAsString());
                String routePath = getRoutePath(clazz).orElse("");

                if (!hasRouteAnnotation(clazz)) {
                    return;
                }

                // Analyze the view for layout issues
                analyzeViewLayout(clazz, className, routePath, issues);
            });
        } catch (Exception e) {
            // Skip parse errors
        }

        return issues;
    }

    private void analyzeViewLayout(ClassOrInterfaceDeclaration clazz, String className,
                                   String routePath, List<VaadinLayoutIssue> issues) {

        // Check the constructor and methods for layout method calls
        clazz.getMethods().forEach(method -> {
            analyzeMethodBody(method, className, routePath, issues);
        });

        // Check constructors for layout method calls
        clazz.getConstructors().forEach(ctor ->
            analyzeConstructorBody(ctor, className, routePath, issues));

        // Also check initializer blocks
        clazz.findAll(InitializerDeclaration.class).forEach(init -> {
            init.getChildNodes().forEach(child -> {
                if (child instanceof com.github.javaparser.ast.stmt.Statement stmt) {
                    analyzeStatement(stmt, className, routePath, issues, "initializer");
                }
            });
        });

        // Check field declarations for direct component instantiation with layout issues
        clazz.getFields().forEach(field -> {
            field.getVariables().forEach(var -> {
                var.getInitializer().ifPresent(init -> {
                    analyzeExpression(init, className, routePath, issues, var.getNameAsString());
                });
            });
        });
    }

    private void analyzeMethodBody(MethodDeclaration method, String className,
                                   String routePath, List<VaadinLayoutIssue> issues) {
        method.getChildNodes().forEach(child -> {
            if (child instanceof com.github.javaparser.ast.stmt.Statement stmt) {
                analyzeStatement(stmt, className, routePath, issues, method.getNameAsString());
            }
        });
    }

    private void analyzeConstructorBody(ConstructorDeclaration ctor, String className,
                                        String routePath, List<VaadinLayoutIssue> issues) {
        // Constructor body statements are child nodes of the constructor
        ctor.getChildNodes().forEach(child -> {
            if (child instanceof com.github.javaparser.ast.stmt.Statement stmt) {
                analyzeStatement(stmt, className, routePath, issues, ctor.getNameAsString());
            }
        });
    }

    private void analyzeBlockStmt(BlockStmt block, String className,
                                  String routePath, List<VaadinLayoutIssue> issues, String context) {
        block.getStatements().forEach(stmt -> analyzeStatement(stmt, className, routePath, issues, context));
    }

    private void analyzeStatement(com.github.javaparser.ast.stmt.Statement stmt,
                                  String className, String routePath,
                                  List<VaadinLayoutIssue> issues, String context) {

        // Check method calls for layout issues
        stmt.findAll(MethodCallExpr.class).forEach(call -> {
            analyzeMethodCall(call, className, routePath, issues);
        });

        // Check for object creation expressions (e.g., new Button(), new VerticalLayout())
        stmt.findAll(ObjectCreationExpr.class).forEach(creation -> {
            analyzeObjectCreation(creation, className, routePath, issues);
        });

        // Recurse into nested blocks
        stmt.findAll(BlockStmt.class).forEach(block ->
            analyzeBlockStmt(block, className, routePath, issues, context));
    }

    private void analyzeMethodCall(MethodCallExpr call, String className,
                                   String routePath, List<VaadinLayoutIssue> issues) {
        String methodName = call.getNameAsString();
        String scope = call.getScope()
            .map(s -> s.toString())
            .orElse("");

        // Check for setWidth/setHeight with hardcoded pixel values
        if ((methodName.equals("setWidth") || methodName.equals("setHeight")) &&
            !call.getArguments().isEmpty()) {
            Expression arg = call.getArguments().get(0);
            String argStr = arg.toString();
            if (argStr.contains("px") || argStr.matches("\\d+")) {
                issues.add(new VaadinLayoutIssue(
                    className, routePath,
                    "HardcodedSize", "Medium",
                    "Hardcoded size value '" + argStr + "' used on " + methodName + "() - use relative units or theme variables instead",
                    scope + "." + methodName + "(" + argStr + ")",
                    "Use setWidthFull(), setHeightFull(), or theme-based sizing instead of hardcoded pixels",
                    "HIGH", "VAADIN_LAYOUT_HARDCODED_SIZE",
                    java.util.List.of("view=" + className, "element=" + scope + "." + methodName, "value=" + argStr),
                    java.util.Map.of("viewClass", className, "routePath", routePath, "element", scope)
                ));
            }
        }

        // Check for missing alignment on layout containers
        if (isLayoutContainer(scope)) {
            issues.add(new VaadinLayoutIssue(
                className, routePath,
                "MissingAlignment", "Medium",
                "Layout container '" + scope + "' has no explicit alignment set - content may not align as expected",
                scope,
                "Add setAlignItems(Alignment.CENTER) or appropriate alignment to " + scope,
                "MEDIUM", "VAADIN_LAYOUT_MISSING_ALIGNMENT",
                java.util.List.of("view=" + className, "element=" + scope),
                java.util.Map.of("viewClass", className, "routePath", routePath, "element", scope)
            ));
        }

        // Check for missing RTL/LTR direction
        if (!methodName.equals("setDirection") && isLayoutContainer(scope)) {
            issues.add(new VaadinLayoutIssue(
                className, routePath,
                "MissingDirection", "Low",
                "Layout container '" + scope + "' has no explicit text direction set - may not support RTL languages properly",
                scope,
                "Add setDirection(Direction.LTR) or setDirection(Direction.RTL) based on target language",
                "LOW", "VAADIN_LAYOUT_MISSING_DIRECTION",
                java.util.List.of("view=" + className, "element=" + scope),
                java.util.Map.of("viewClass", className, "routePath", routePath, "element", scope)
            ));
        }

        // Check for icon placement without alignment
        if (methodName.equals("add") && !call.getArguments().isEmpty()) {
            Expression firstArg = call.getArguments().get(0);
            if (firstArg.toString().contains("Icon") || firstArg.toString().contains("icon")) {
                issues.add(new VaadinLayoutIssue(
                    className, routePath,
                    "IconAlignment", "Low",
                    "Icon added to '" + scope + "' without explicit alignment - may appear misaligned",
                    scope + ".add(icon)",
                    "Wrap icon in a layout with setAlignItems() or use setAlignSelf() on the icon",
                    "LOW", "VAADIN_LAYOUT_ICON_ALIGNMENT",
                    java.util.List.of("view=" + className, "element=" + scope + ".add(icon)"),
                    java.util.Map.of("viewClass", className, "routePath", routePath, "element", scope)
                ));
            }
        }
    }

    private void analyzeObjectCreation(ObjectCreationExpr creation, String className,
                                       String routePath, List<VaadinLayoutIssue> issues) {
        String typeName = creation.getType().toString();

        // Check for navigation components not wrapped in proper layout
        if (typeName.contains("Tabs") || typeName.contains("TabBar") || typeName.contains("AppBar")) {
            issues.add(new VaadinLayoutIssue(
                className, routePath,
                "NavigationPlacement", "High",
                "Navigation component '" + typeName + "' created without explicit layout wrapper - may not render correctly on all screen sizes",
                typeName,
                "Wrap navigation component in HorizontalLayout or VerticalLayout with explicit alignment and width",
                "HIGH", "VAADIN_LAYOUT_NAVIGATION_PLACEMENT",
                java.util.List.of("view=" + className, "element=" + typeName),
                java.util.Map.of("viewClass", className, "routePath", routePath, "element", typeName)
            ));
        }

        // Check for layouts without size set
        if (typeName.contains("VerticalLayout") || typeName.contains("HorizontalLayout") ||
            typeName.contains("FormLayout") || typeName.contains("Div")) {
            issues.add(new VaadinLayoutIssue(
                className, routePath,
                "LayoutSizing", "Low",
                "Layout '" + typeName + "' created without explicit size - may not expand to fill available space",
                typeName,
                "Add setWidthFull() or setHeightFull() to ensure proper layout expansion",
                "LOW", "VAADIN_LAYOUT_LAYOUT_SIZING",
                java.util.List.of("view=" + className, "element=" + typeName),
                java.util.Map.of("viewClass", className, "routePath", routePath, "element", typeName)
            ));
        }
    }

    private void analyzeExpression(Expression expr, String className,
                                   String routePath, List<VaadinLayoutIssue> issues, String fieldName) {
        // Check for layout-related expressions in field initializers
        expr.findAll(MethodCallExpr.class).forEach(call ->
            analyzeMethodCall(call, className, routePath, issues));
        expr.findAll(ObjectCreationExpr.class).forEach(creation ->
            analyzeObjectCreation(creation, className, routePath, issues));
    }

    private boolean isLayoutContainer(String scope) {
        return scope.contains("VerticalLayout") ||
               scope.contains("HorizontalLayout") ||
               scope.contains("FormLayout") ||
               scope.contains("Div") ||
               scope.contains("FlexLayout") ||
               scope.contains("AppBarLayout");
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
