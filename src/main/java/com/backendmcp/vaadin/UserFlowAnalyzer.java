package com.backendmcp.vaadin;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.github.javaparser.ast.nodeTypes.NodeWithAnnotations;
import com.github.javaparser.ast.stmt.BlockStmt;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

public class UserFlowAnalyzer {

    private final JavaParser parser;

    public UserFlowAnalyzer() {
        this.parser = new JavaParser();
    }

    public UserFlowReport analyze(Path vaadinRoot) {
        Map<String, UserFlowNode> nodes = new LinkedHashMap<>();
        List<UserFlowEdge> edges = new ArrayList<>();
        Map<String, String> classToRoute = new HashMap<>(); // FQCN -> route path
        Map<String, String> simpleNameToFqcn = new HashMap<>(); // Simple name -> FQCN (global)

        try {
            // First pass: collect all routes and imports
            Files.walk(vaadinRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        collectRoutesAndImports(file, classToRoute, simpleNameToFqcn);
                    } catch (Exception e) {
                        // Skip file errors
                    }
                });

            // Second pass: build navigation graph
            Files.walk(vaadinRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        analyzeFile(file, nodes, edges, classToRoute, simpleNameToFqcn);
                    } catch (Exception e) {
                        // Skip file errors
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk Vaadin directory", e);
        }

        // Deduplicate edges
        List<UserFlowEdge> uniqueEdges = edges.stream()
            .collect(Collectors.toMap(
                e -> e.from() + "->" + e.to() + ":" + e.label(),
                e -> e,
                (e1, e2) -> e1
            ))
            .values()
            .stream()
            .toList();

        return new UserFlowReport(nodes.values().stream().toList(), uniqueEdges);
    }

    private void collectRoutesAndImports(Path file, Map<String, String> classToRoute, 
                                         Map<String, String> simpleNameToFqcn) {
        try {
            var parseResult = parser.parse(file);
            if (!parseResult.isSuccessful()) return;
            CompilationUnit cu = parseResult.getResult().get();
            
            // Collect imports
            for (ImportDeclaration imp : cu.getImports()) {
                if (!imp.isAsterisk()) {
                    String fqcn = imp.getNameAsString();
                    String simpleName = fqcn.substring(fqcn.lastIndexOf('.') + 1);
                    simpleNameToFqcn.put(simpleName, fqcn);
                }
            }
            
            List<ClassOrInterfaceDeclaration> classes = cu.findAll(ClassOrInterfaceDeclaration.class);
            for (ClassOrInterfaceDeclaration clazz : classes) {
                if (hasRouteAnnotation(clazz)) {
                    String className = clazz.getFullyQualifiedName().orElse(clazz.getNameAsString());
                    String routePath = getRoutePath(clazz).orElse("");
                    if (!routePath.isEmpty()) {
                        classToRoute.put(className, routePath);
                    }
                }
            }
        } catch (Exception e) {
            // Skip parse errors
        }
    }

    private void analyzeFile(Path file, Map<String, UserFlowNode> nodes, 
                             List<UserFlowEdge> edges, Map<String, String> classToRoute,
                             Map<String, String> globalSimpleNameToFqcn) {
        try {
            var parseResult = parser.parse(file);
            if (!parseResult.isSuccessful()) return;
            CompilationUnit cu = parseResult.getResult().get();
            
            // Get package name for same-package resolution
            String packageName = cu.getPackageDeclaration().map(p -> p.getNameAsString()).orElse("");
            
            // Collect imports for this file
            Map<String, String> fileImports = new HashMap<>();
            for (ImportDeclaration imp : cu.getImports()) {
                if (!imp.isAsterisk()) {
                    String fqcn = imp.getNameAsString();
                    String simpleName = fqcn.substring(fqcn.lastIndexOf('.') + 1);
                    fileImports.put(simpleName, fqcn);
                }
            }
            
            List<ClassOrInterfaceDeclaration> classes = cu.findAll(ClassOrInterfaceDeclaration.class);
            for (ClassOrInterfaceDeclaration clazz : classes) {
                if (hasRouteAnnotation(clazz)) {
                    analyzeViewNavigation(clazz, nodes, edges, classToRoute, fileImports, packageName);
                }
            }
        } catch (Exception e) {
            // Skip parse errors
        }
    }

    private void analyzeViewNavigation(ClassOrInterfaceDeclaration clazz, 
                                       Map<String, UserFlowNode> nodes, 
                                       List<UserFlowEdge> edges,
                                       Map<String, String> classToRoute,
                                       Map<String, String> fileImports,
                                       String packageName) {
        String className = clazz.getFullyQualifiedName().orElse(clazz.getNameAsString());
        String routePath = getRoutePath(clazz).orElse("");
        
        UserFlowNode node = nodes.computeIfAbsent(routePath.isEmpty() ? className : routePath, 
            k -> new UserFlowNode(routePath.isEmpty() ? className : routePath, className, routePath));
        
        node.setHasProfessionalLayout(hasProfessionalLayout(clazz));
        
        extractRouterLinkEdges(clazz, node, edges, classToRoute, fileImports, packageName);
        extractAnchorEdges(clazz, node, edges);
        extractNavbarDrawerEdges(clazz, node, edges);
        extractButtonNavigationEdges(clazz, node, edges);
        extractMenuTabEdges(clazz, node, edges);
        extractNavigationTargetEdges(clazz, node, edges);
    }

    private void extractRouterLinkEdges(ClassOrInterfaceDeclaration clazz, 
                                        UserFlowNode node, 
                                        List<UserFlowEdge> edges,
                                        Map<String, String> classToRoute,
                                        Map<String, String> fileImports,
                                        String packageName) {
        for (FieldDeclaration field : clazz.getFields()) {
            String type = field.getVariables().get(0).getType().toString();
            String name = field.getVariables().get(0).getNameAsString();
            
            if (type.contains("RouterLink")) {
                String targetRoute = extractRouterLinkTarget(field, clazz, classToRoute, fileImports, packageName);
                if (!targetRoute.isEmpty()) {
                    edges.add(new UserFlowEdge(
                        node.getId(), 
                        normalizeRoute(targetRoute), 
                        "RouterLink: " + name,
                        "static"
                    ));
                } else {
                    node.addNavigationComponent(name, "RouterLink");
                }
            }
        }
    }

    private String extractRouterLinkTarget(FieldDeclaration field, ClassOrInterfaceDeclaration clazz,
                                           Map<String, String> classToRoute,
                                           Map<String, String> fileImports,
                                           String packageName) {
        String fieldName = field.getVariables().get(0).getNameAsString();
        
        // Check field initialization
        for (VariableDeclarator var : field.getVariables()) {
            if (var.getInitializer().isPresent()) {
                String target = extractRouteFromExpression(var.getInitializer().get(), classToRoute, fileImports, packageName);
                if (!target.isEmpty()) return target;
            }
        }
        
        // Check constructor
        for (ConstructorDeclaration ctor : clazz.getConstructors()) {
            BlockStmt body = ctor.getBody();
            if (body != null) {
                for (MethodCallExpr call : body.findAll(MethodCallExpr.class)) {
                    if (call.getScope().map(s -> s.toString()).orElse("").equals(fieldName)) {
                        if (call.getNameAsString().equals("setRoute") || 
                            call.getNameAsString().equals("add")) {
                            if (!call.getArguments().isEmpty()) {
                                String target = extractRouteFromExpression(call.getArguments().get(0), classToRoute, fileImports, packageName);
                                if (!target.isEmpty()) return target;
                            }
                        }
                    }
                }
            }
        }
        return "";
    }

    private String extractRouteFromExpression(Expression expr, Map<String, String> classToRoute,
                                              Map<String, String> fileImports,
                                              String packageName) {
        if (expr instanceof ClassExpr classExpr) {
            ClassOrInterfaceType type = (ClassOrInterfaceType) classExpr.getType();
            String simpleName = type.getNameAsString();
            
            // Try to resolve FQCN: 1) explicit imports, 2) global simple name map, 3) same package
            String fqcn = fileImports.get(simpleName);
            if (fqcn == null) {
                fqcn = simpleNameToFqcn(simpleName, fileImports, packageName);
            }
            
            if (fqcn != null) {
                String route = classToRoute.get(fqcn);
                if (route != null) return route;
            }
            return "CLASS:" + simpleName;
        }
        if (expr instanceof StringLiteralExpr str) {
            return normalizeRoute(str.asString());
        }
        if (expr instanceof MethodCallExpr call) {
            if (call.getNameAsString().equals("class")) {
                if (call.getScope().isPresent()) {
                    String scope = call.getScope().get().toString();
                    String fqcn = fileImports.get(scope);
                    if (fqcn == null) {
                        fqcn = simpleNameToFqcn(scope, fileImports, packageName);
                    }
                    if (fqcn != null) {
                        String route = classToRoute.get(fqcn);
                        if (route != null) return route;
                    }
                    return "CLASS:" + scope;
                }
            }
        }
        if (expr instanceof ObjectCreationExpr obj) {
            if (!obj.getArguments().isEmpty()) {
                if (obj.getArguments().size() >= 2) {
                    return extractRouteFromExpression(obj.getArguments().get(1), classToRoute, fileImports, packageName);
                }
            }
        }
        return "";
    }

    private String simpleNameToFqcn(String simpleName, Map<String, String> fileImports, String packageName) {
        // 1. Check explicit imports in this file
        String fqcn = fileImports.get(simpleName);
        if (fqcn != null) return fqcn;
        
        // 2. Check if it's in the same package
        if (!packageName.isEmpty()) {
            return packageName + "." + simpleName;
        }
        
        return null;
    }

    private void extractAnchorEdges(ClassOrInterfaceDeclaration clazz, 
                                    UserFlowNode node, 
                                    List<UserFlowEdge> edges) {
        for (FieldDeclaration field : clazz.getFields()) {
            String type = field.getVariables().get(0).getType().toString();
            String name = field.getVariables().get(0).getNameAsString();
            
            if (type.contains("Anchor")) {
                String targetRoute = extractAnchorTarget(field, clazz);
                if (!targetRoute.isEmpty()) {
                    edges.add(new UserFlowEdge(
                        node.getId(), 
                        normalizeRoute(targetRoute), 
                        "Anchor: " + name,
                        "static"
                    ));
                } else {
                    node.addNavigationComponent(name, "Anchor");
                }
            }
        }
    }

    private String extractAnchorTarget(FieldDeclaration field, ClassOrInterfaceDeclaration clazz) {
        String fieldName = field.getVariables().get(0).getNameAsString();
        
        for (ConstructorDeclaration ctor : clazz.getConstructors()) {
            BlockStmt body = ctor.getBody();
            if (body != null) {
                for (MethodCallExpr call : body.findAll(MethodCallExpr.class)) {
                    if (call.getScope().map(s -> s.toString()).orElse("").equals(fieldName)) {
                        if (call.getNameAsString().equals("setHref") || 
                            call.getNameAsString().equals("setRoute")) {
                            if (!call.getArguments().isEmpty()) {
                                Expression arg = call.getArguments().get(0);
                                if (arg instanceof StringLiteralExpr str) {
                                    return normalizeRoute(str.asString());
                                }
                            }
                        }
                    }
                }
            }
        }
        return "";
    }

    private void extractNavbarDrawerEdges(ClassOrInterfaceDeclaration clazz, 
                                          UserFlowNode node, 
                                          List<UserFlowEdge> edges) {
        for (ConstructorDeclaration ctor : clazz.getConstructors()) {
            BlockStmt body = ctor.getBody();
            if (body != null) {
                for (MethodCallExpr call : body.findAll(MethodCallExpr.class)) {
                    String methodName = call.getNameAsString();
                    if (methodName.equals("addToNavbar") || methodName.equals("addToDrawer")) {
                        if (!call.getArguments().isEmpty()) {
                            Expression arg = call.getArguments().get(0);
                            String targetRoute = extractComponentRoute(arg, clazz);
                            if (!targetRoute.isEmpty()) {
                                edges.add(new UserFlowEdge(
                                    node.getId(), 
                                    normalizeRoute(targetRoute), 
                                    methodName,
                                    "layout"
                                ));
                            }
                        }
                    }
                }
            }
        }
    }

    private void extractButtonNavigationEdges(ClassOrInterfaceDeclaration clazz, 
                                              UserFlowNode node, 
                                              List<UserFlowEdge> edges) {
        for (MethodDeclaration method : clazz.getMethods()) {
            for (MethodCallExpr call : method.findAll(MethodCallExpr.class)) {
                String methodName = call.getNameAsString();
                if (methodName.equals("addClickListener") || methodName.equals("addClickListener")) {
                    if (!call.getArguments().isEmpty()) {
                        Expression arg = call.getArguments().get(0);
                        if (arg instanceof LambdaExpr lambda) {
                            String targetRoute = extractNavigationFromLambda(lambda);
                            if (!targetRoute.isEmpty()) {
                                edges.add(new UserFlowEdge(
                                    node.getId(), 
                                    normalizeRoute(targetRoute), 
                                    "Button click: " + method.getNameAsString(),
                                    "dynamic"
                                ));
                            }
                        }
                    }
                }
            }
        }
        
        for (FieldDeclaration field : clazz.getFields()) {
            String type = field.getVariables().get(0).getType().toString();
            String name = field.getVariables().get(0).getNameAsString();
            
            if (type.contains("Button") && !type.contains("ButtonGroup")) {
                String targetRoute = extractButtonNavigationTarget(field, clazz);
                if (!targetRoute.isEmpty()) {
                    edges.add(new UserFlowEdge(
                        node.getId(), 
                        normalizeRoute(targetRoute), 
                        "Button: " + name,
                        "dynamic"
                    ));
                }
            }
        }
    }

    private String extractButtonNavigationTarget(FieldDeclaration field, ClassOrInterfaceDeclaration clazz) {
        String fieldName = field.getVariables().get(0).getNameAsString();
        
        for (ConstructorDeclaration ctor : clazz.getConstructors()) {
            BlockStmt body = ctor.getBody();
            if (body != null) {
                for (MethodCallExpr call : body.findAll(MethodCallExpr.class)) {
                    if (call.getScope().map(s -> s.toString()).orElse("").equals(fieldName)) {
                        if (call.getNameAsString().equals("addClickListener")) {
                            if (!call.getArguments().isEmpty()) {
                                Expression arg = call.getArguments().get(0);
                                if (arg instanceof LambdaExpr lambda) {
                                    return extractNavigationFromLambda(lambda);
                                }
                            }
                        }
                    }
                }
            }
        }
        return "";
    }

    private String extractNavigationFromLambda(LambdaExpr lambda) {
        for (MethodCallExpr call : lambda.findAll(MethodCallExpr.class)) {
            String methodName = call.getNameAsString();
            if (methodName.matches("navigate|navigateTo")) {
                if (!call.getArguments().isEmpty()) {
                    Expression arg = call.getArguments().get(0);
                    if (arg instanceof StringLiteralExpr str) {
                        return normalizeRoute(str.asString());
                    }
                }
            }
        }
        return "";
    }

    private void extractMenuTabEdges(ClassOrInterfaceDeclaration clazz, 
                                     UserFlowNode node, 
                                     List<UserFlowEdge> edges) {
        for (FieldDeclaration field : clazz.getFields()) {
            String type = field.getVariables().get(0).getType().toString();
            String name = field.getVariables().get(0).getNameAsString();
            
            if (type.contains("MenuBar") || type.contains("Tabs") || type.contains("TabSheet")) {
                String targetRoute = extractMenuTabTarget(field, clazz);
                if (!targetRoute.isEmpty()) {
                    edges.add(new UserFlowEdge(
                        node.getId(), 
                        normalizeRoute(targetRoute), 
                        type.contains("MenuBar") ? "MenuBar: " + name : "Tabs: " + name,
                        "static"
                    ));
                }
            }
        }
    }

    private String extractMenuTabTarget(FieldDeclaration field, ClassOrInterfaceDeclaration clazz) {
        String fieldName = field.getVariables().get(0).getNameAsString();
        
        for (ConstructorDeclaration ctor : clazz.getConstructors()) {
            BlockStmt body = ctor.getBody();
            if (body != null) {
                for (MethodCallExpr call : body.findAll(MethodCallExpr.class)) {
                    if (call.getScope().map(s -> s.toString()).orElse("").equals(fieldName)) {
                        if (call.getNameAsString().matches("addItem|addTab|setSelectedTab")) {
                            if (!call.getArguments().isEmpty()) {
                                Expression arg = call.getArguments().get(0);
                                if (arg instanceof StringLiteralExpr str) {
                                    return normalizeRoute(str.asString());
                                }
                            }
                        }
                    }
                }
            }
        }
        return "";
    }

    private void extractNavigationTargetEdges(ClassOrInterfaceDeclaration clazz, 
                                              UserFlowNode node, 
                                              List<UserFlowEdge> edges) {
        for (ConstructorDeclaration ctor : clazz.getConstructors()) {
            BlockStmt body = ctor.getBody();
            if (body != null) {
                for (MethodCallExpr call : body.findAll(MethodCallExpr.class)) {
                    if (call.getNameAsString().equals("setNavigationTarget")) {
                        if (!call.getArguments().isEmpty()) {
                            Expression arg = call.getArguments().get(0);
                            String targetRoute = extractComponentRoute(arg, clazz);
                            if (!targetRoute.isEmpty()) {
                                edges.add(new UserFlowEdge(
                                    node.getId(), 
                                    normalizeRoute(targetRoute), 
                                    "setNavigationTarget",
                                    "static"
                                ));
                            }
                        }
                    }
                }
            }
        }
    }

    private String extractComponentRoute(Expression arg, ClassOrInterfaceDeclaration clazz) {
        if (arg instanceof StringLiteralExpr str) {
            return normalizeRoute(str.asString());
        }
        if (arg instanceof ClassExpr classExpr) {
            return "CLASS:" + ((ClassOrInterfaceType) classExpr.getType()).getNameAsString();
        }
        if (arg instanceof MethodCallExpr call) {
            if (call.getNameAsString().equals("class")) {
                if (call.getScope().isPresent()) {
                    return "CLASS:" + call.getScope().get().toString();
                }
            }
        }
        if (arg instanceof ObjectCreationExpr obj) {
            if (!obj.getArguments().isEmpty()) {
                if (obj.getArguments().size() >= 2) {
                    return extractRouteFromExpression(obj.getArguments().get(1), Collections.emptyMap(), Collections.emptyMap(), "");
                }
            }
        }
        return "";
    }

    private boolean hasProfessionalLayout(ClassOrInterfaceDeclaration clazz) {
        for (ClassOrInterfaceType extended : clazz.getExtendedTypes()) {
            String name = extended.getNameAsString();
            if (name.contains("AppLayout") || name.contains("MainLayout") || name.contains("Drawer")) {
                return true;
            }
        }
        for (FieldDeclaration field : clazz.getFields()) {
            String type = field.getVariables().get(0).getType().toString();
            if (type.contains("DrawerToggle") || type.contains("Navbar") || 
                type.contains("Footer") || type.contains("Header") ||
                type.contains("Sidebar") || type.contains("MenuBar")) {
                return true;
            }
        }
        return false;
    }

    private boolean hasRouteAnnotation(ClassOrInterfaceDeclaration clazz) {
        for (AnnotationExpr annotation : clazz.getAnnotations()) {
            String name = annotation.getNameAsString();
            if (name.equals("Route") || name.endsWith(".Route")) {
                return true;
            }
        }
        return false;
    }

    private Optional<String> getRoutePath(ClassOrInterfaceDeclaration clazz) {
        for (AnnotationExpr annotation : clazz.getAnnotations()) {
            String name = annotation.getNameAsString();
            if (!name.equals("Route") && !name.endsWith(".Route")) continue;
            
            if (annotation instanceof NormalAnnotationExpr) {
                NormalAnnotationExpr normal = (NormalAnnotationExpr) annotation;
                for (com.github.javaparser.ast.expr.MemberValuePair pair : normal.getPairs()) {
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
            }
            else if (annotation instanceof SingleMemberAnnotationExpr single) {
                String value = single.getMemberValue().toString().replace("\"", "");
                if (value.isEmpty() || value.equals("")) {
                    return Optional.of("/");
                }
                String v = value;
                if (!v.startsWith("/")) v = "/" + v;
                return Optional.of(v);
            }
            else if (name.equals("Route") || name.endsWith(".Route")) {
                return Optional.of("/");
            }
        }
        return Optional.empty();
    }

    private String normalizeRoute(String route) {
        if (route == null || route.isEmpty()) return "";
        String r = route.trim();
        if (!r.startsWith("/")) r = "/" + r;
        return r;
    }
}
