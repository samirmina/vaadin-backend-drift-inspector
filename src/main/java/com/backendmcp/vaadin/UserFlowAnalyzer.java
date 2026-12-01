package com.backendmcp.vaadin;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.type.ClassOrInterfaceType;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public class UserFlowAnalyzer {

    private final JavaParser parser;

    public UserFlowAnalyzer() {
        this.parser = new JavaParser();
    }

public UserFlowReport analyze(Path vaadinRoot) {
        return analyze(vaadinRoot, null);
    }

    public UserFlowReport analyze(Path vaadinRoot, com.backendmcp.config.DriftInspectorConfig config) {
        List<UserFlowNode> nodes = new ArrayList<>();
        List<UserFlowEdge> edges = new ArrayList<>();
        Map<String, String> classToRoute = new HashMap<>(); // className -> routePath

        try {
            // First pass: collect all routes
            Files.walk(vaadinRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    processFileForRoutes(file, classToRoute, nodes);
                });


            // Second pass: analyze navigation
            Files.walk(vaadinRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    processFileForNavigation(file, classToRoute, edges);
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk Vaadin directory", e);
        }

        return new UserFlowReport(nodes, edges);
    }

    protected void processFileForRoutes(Path file, Map<String, String> classToRoute, List<UserFlowNode> nodes) {
        try {
            CompilationUnit cu = parser.parse(file).getResult().orElse(null);
            if (cu == null) return;
            cu.findAll(ClassOrInterfaceDeclaration.class).forEach(clazz -> {
                if (hasRouteAnnotation(clazz)) {
                    String routePath = getRoutePath(clazz).orElse("");
                    String className = clazz.getFullyQualifiedName().orElse(clazz.getNameAsString());
                    classToRoute.put(className, routePath);
                    // Also index by simple name for ClassExpr lookup
                    String simpleName = clazz.getNameAsString();
                    classToRoute.put(simpleName, routePath);
                    String nodeId = routePath.isEmpty() ? "/" : routePath;
                    if (nodes.stream().noneMatch(n -> n.getId().equals(nodeId))) {
                        nodes.add(new UserFlowNode(nodeId, clazz.getNameAsString()));
                    }
                }
            });
        } catch (Exception e) {
            handleParseError(file, e);
        }
    }

    protected void processFileForNavigation(Path file, Map<String, String> classToRoute, List<UserFlowEdge> edges) {
        try {
            CompilationUnit cu = parser.parse(file).getResult().orElse(null);
            if (cu == null) return;

            List<ClassOrInterfaceDeclaration> classes = cu.findAll(ClassOrInterfaceDeclaration.class);
            for (ClassOrInterfaceDeclaration clazz : classes) {
                if (hasRouteAnnotation(clazz)) {
                    String routePath = getRoutePath(clazz).orElse("");
                    String nodeId = routePath.isEmpty() ? "/" : routePath;

                    analyzeNavigation(clazz, nodeId, classToRoute, edges);
                }
            }
        } catch (Exception e) {
            handleParseError(file, e);
        }
    }

    protected void handleParseError(Path file, Exception e) {
        // Override in tests to verify error handling
    }

    private void analyzeNavigation(ClassOrInterfaceDeclaration clazz, String fromNode, Map<String, String> classToRoute, List<UserFlowEdge> edges) {
        
        // Check for RouterLink components in fields
        for (var field : clazz.getFields()) {
            String type = field.getVariables().get(0).getType().toString();
            if (type.contains("RouterLink")) {
                // Extract target from RouterLink constructor: new RouterLink("text", TargetView.class)
                var init = field.getVariables().get(0).getInitializer();
                if (init.isPresent() && init.get() instanceof com.github.javaparser.ast.expr.ObjectCreationExpr) {
                    var objCreation = (com.github.javaparser.ast.expr.ObjectCreationExpr) init.get();
                    if (!objCreation.getArguments().isEmpty()) {
                        // Second argument is typically the target class
                        if (objCreation.getArguments().size() >= 2) {
                            var targetArg = objCreation.getArguments().get(1);
                            if (targetArg instanceof com.github.javaparser.ast.expr.ClassExpr) {
                                var classExpr = (com.github.javaparser.ast.expr.ClassExpr) targetArg;
                                String targetClass = classExpr.getType().toString();
                                // Look up the route for this target class
                                String toNode = classToRoute.get(targetClass);
                                if (toNode != null) {
                                    if (toNode.isEmpty()) toNode = "/";
                                    else if (!toNode.startsWith("/")) toNode = "/" + toNode;
                                    addEdgeIfNotExists(edges, fromNode, toNode, false);
                                } else {
                                    // Fallback: derive from class name
                                    String fallback = "/" + targetClass.replace("View", "").replace("List", "").toLowerCase();
                                    edges.add(new UserFlowEdge(fromNode, fallback, false));
                                }
                            }
                        }
                    }
                }
            }
        }

        // Check for Anchor fields with href
        for (var field : clazz.getFields()) {
            String type = field.getVariables().get(0).getType().toString();
            if (type.contains("Anchor")) {
                var init = field.getVariables().get(0).getInitializer();
                if (init.isPresent() && init.get() instanceof com.github.javaparser.ast.expr.ObjectCreationExpr) {
                    var objCreation = (com.github.javaparser.ast.expr.ObjectCreationExpr) init.get();
                    if (!objCreation.getArguments().isEmpty()) {
                        var firstArg = objCreation.getArguments().get(0);
                        if (firstArg instanceof com.github.javaparser.ast.expr.StringLiteralExpr) {
                            String href = ((com.github.javaparser.ast.expr.StringLiteralExpr) firstArg).asString();
                            if (!href.isEmpty() && !href.startsWith("http")) {
                                String toNode = href.startsWith("/") ? href : "/" + href;
                                addEdgeIfNotExists(edges, fromNode, toNode, false);
                            }
                        }
                    }
                }
                // Also check for setHref calls in constructor/initializer
            }
        }

        // Check for navigation in constructors and instance initializers
        for (var member : clazz.getMembers()) {
            if (member instanceof com.github.javaparser.ast.body.ConstructorDeclaration) {
                var ctor = (com.github.javaparser.ast.body.ConstructorDeclaration) member;
                var body = ctor.getBody();
                if (body != null) {
                    analyzeMethodCallsForNavigation(body, fromNode, edges);
                }
            } else if (member instanceof com.github.javaparser.ast.body.InitializerDeclaration) {
                // Instance initializer block: { internalLink.setHref("/dashboard"); }
                var init = (com.github.javaparser.ast.body.InitializerDeclaration) member;
                analyzeMethodCallsForNavigation(init, fromNode, edges);
            }
        }

        // Check for navigation in methods
        for (var method : clazz.getMethods()) {
            for (MethodCallExpr call : method.findAll(MethodCallExpr.class)) {
                String methodName = call.getNameAsString();
                if (methodName.equals("navigate") && call.getScope().isPresent()) {
                    // UI.getCurrent().navigate("target")
                    if (!call.getArguments().isEmpty()) {
                        String arg = call.getArguments().get(0).toString().replace("\"", "");
                        if (!arg.isEmpty() && !arg.startsWith("http")) {
                            String toNode = arg.startsWith("/") ? arg : "/" + arg;
                            addEdgeIfNotExists(edges, fromNode, toNode, false);
                        }
                    }
                }
                // Check for Anchor.setHref
                if (methodName.equals("setHref") && !call.getArguments().isEmpty()) {
                    String arg = call.getArguments().get(0).toString().replace("\"", "");
                    if (!arg.isEmpty() && !arg.startsWith("http")) {
                        String toNode = arg.startsWith("/") ? arg : "/" + arg;
                        addEdgeIfNotExists(edges, fromNode, toNode, false);
                    }
                }
            }
        }

        // Check constructor for navigation setup (addToNavbar, addToDrawer with RouterLink)
        for (var ctor : clazz.getConstructors()) {
            var body = ctor.getBody();
            if (body != null) {
                for (MethodCallExpr call : body.findAll(MethodCallExpr.class)) {
                    String methodName = call.getNameAsString();
                    if (methodName.matches("addToNavbar|addToDrawer") && !call.getArguments().isEmpty()) {
                        var arg = call.getArguments().get(0);
                        if (arg instanceof com.github.javaparser.ast.expr.FieldAccessExpr) {
                            // addToNavbar(homeLink) - need to resolve the field
                            var fieldAccess = (com.github.javaparser.ast.expr.FieldAccessExpr) arg;
                            String fieldName = fieldAccess.getNameAsString();
                            // Find the RouterLink field
                            for (var field : clazz.getFields()) {
                                if (field.getVariables().get(0).getNameAsString().equals(fieldName)) {
                                    String type = field.getVariables().get(0).getType().toString();
                                    if (type.contains("RouterLink")) {
                                        var init = field.getVariables().get(0).getInitializer();
                                        if (init.isPresent() && init.get() instanceof com.github.javaparser.ast.expr.ObjectCreationExpr) {
                                            var objCreation = (com.github.javaparser.ast.expr.ObjectCreationExpr) init.get();
                                            if (objCreation.getArguments().size() >= 2) {
                                                var targetArg = objCreation.getArguments().get(1);
                                                if (targetArg instanceof com.github.javaparser.ast.expr.ClassExpr) {
                                                    var classExpr = (com.github.javaparser.ast.expr.ClassExpr) targetArg;
                                                    String targetClass = classExpr.getType().toString();
                                                    String toNode = classToRoute.get(targetClass);
                                                    if (toNode != null) {
                                                        if (toNode.isEmpty()) toNode = "/";
                                                        else if (!toNode.startsWith("/")) toNode = "/" + toNode;
                                                        addEdgeIfNotExists(edges, fromNode, toNode, false);
                                                    } else {
                                                        String fallback = "/" + targetClass.replace("View", "").replace("List", "").toLowerCase();
addEdgeIfNotExists(edges, fromNode, fallback, false);
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private void analyzeMethodCallsForNavigation(com.github.javaparser.ast.Node node, String fromNode, List<UserFlowEdge> edges) {
        for (MethodCallExpr call : node.findAll(MethodCallExpr.class)) {
            String methodName = call.getNameAsString();
            if (methodName.equals("navigate") && call.getScope().isPresent()) {
                // UI.getCurrent().navigate("target")
                if (!call.getArguments().isEmpty()) {
                    String arg = call.getArguments().get(0).toString().replace("\"", "");
                    if (!arg.isEmpty() && !arg.startsWith("http")) {
                        String toNode = arg.startsWith("/") ? arg : "/" + arg;
                        addEdgeIfNotExists(edges, fromNode, toNode, false);
                    }
                }
            }
            // Check for Anchor.setHref
            if (methodName.equals("setHref") && !call.getArguments().isEmpty()) {
                String arg = call.getArguments().get(0).toString().replace("\"", "");
                if (!arg.isEmpty() && !arg.startsWith("http")) {
                    String toNode = arg.startsWith("/") ? arg : "/" + arg;
                    addEdgeIfNotExists(edges, fromNode, toNode, false);
                }
            }
        }
    }

    private void addEdgeIfNotExists(List<UserFlowEdge> edges, String fromNode, String toNode, boolean dynamic) {
        // Check for duplicate edges
        for (UserFlowEdge existing : edges) {
            if (existing.from().equals(fromNode) && existing.to().equals(toNode) && existing.isDynamic() == dynamic) {
                return; // Edge already exists
            }
        }
        edges.add(new UserFlowEdge(fromNode, toNode, dynamic));
    }

    private boolean hasRouteAnnotation(ClassOrInterfaceDeclaration clazz) {
        for (var annotation : clazz.getAnnotations()) {
            if (annotation.getNameAsString().equals("Route")) {
                return true;
            }
        }
        return false;
    }

    private Optional<String> getRoutePath(ClassOrInterfaceDeclaration clazz) {
        for (var annotation : clazz.getAnnotations()) {
            if (!annotation.getNameAsString().equals("Route")) continue;

            if (annotation instanceof com.github.javaparser.ast.expr.NormalAnnotationExpr) {
                var normal = (com.github.javaparser.ast.expr.NormalAnnotationExpr) annotation;
                for (var pair : normal.getPairs()) {
                    String pairName = pair.getNameAsString();
                    if (pairName.equals("value") || pairName.equals("path")) {
                        String value = pair.getValue().toString().replace("\"", "");
                        if (value.isEmpty() || value.equals("")) {
                            return Optional.of("/");
                        }
                        String v = value;
                        if (!v.startsWith("/")) v = "/" + v;
                        return Optional.of(v);
                    }
                }
            } else if (annotation instanceof com.github.javaparser.ast.expr.SingleMemberAnnotationExpr) {
                var single = (com.github.javaparser.ast.expr.SingleMemberAnnotationExpr) annotation;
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
}