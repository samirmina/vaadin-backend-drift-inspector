package com.backendmcp.vaadin;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.github.javaparser.ast.nodeTypes.NodeWithAnnotations;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.visitor.VoidVisitorAdapter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

public class NavigationAnalyzer {

    private final JavaParser parser;

    public NavigationAnalyzer() {
        this.parser = new JavaParser();
    }

    public NavigationReport analyze(Path vaadinRoot) {
        List<PageNavigationInfo> pages = new ArrayList<>();

        try {
            Files.walk(vaadinRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        analyzeFile(file, pages);
                    } catch (Exception e) {
                        // Skip file errors
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk Vaadin directory", e);
        }

        return new NavigationReport(pages);
    }

    private void analyzeFile(Path file, List<PageNavigationInfo> pages) {
        try {
            var parseResult = parser.parse(file);
            if (!parseResult.isSuccessful()) {
                return;
            }
            CompilationUnit cu = parseResult.getResult().get();
            
            List<ClassOrInterfaceDeclaration> classes = cu.findAll(ClassOrInterfaceDeclaration.class);
            for (ClassOrInterfaceDeclaration clazz : classes) {
                if (hasRouteAnnotation(clazz)) {
                    PageNavigationInfo info = analyzePageNavigation(clazz);
                    if (info != null) {
                        pages.add(info);
                    }
                }
            }
        } catch (Exception e) {
            // Skip parse errors
        }
    }

    private PageNavigationInfo analyzePageNavigation(ClassOrInterfaceDeclaration clazz) {
        String className = clazz.getFullyQualifiedName().orElse(clazz.getNameAsString());
        String routePath = getRoutePath(clazz).orElse("");

        PageNavigationInfo info = new PageNavigationInfo(className, routePath);

        // Check for navigation components in fields
        for (FieldDeclaration field : clazz.getFields()) {
            String type = field.getVariables().get(0).getType().toString();
            String name = field.getVariables().get(0).getNameAsString();

            if (type.contains("AppLayout") || type.contains("Drawer") || type.contains("Navigation") || 
                type.contains("MenuBar") || type.contains("Tabs") || type.contains("TabSheet")) {
                info.addNavigationComponent(name, type);
            }
        }

        // Check for buttons, links, anchors in the class
        for (MethodDeclaration method : clazz.getMethods()) {
            for (MethodCallExpr call : method.findAll(MethodCallExpr.class)) {
                String methodName = call.getNameAsString();
                if (methodName.matches("add|addComponent|addToNavbar|addToDrawer|setNavigationTarget")) {
                    info.addNavigationAction(methodName);
                }
            }
        }

        // Check for Anchor, Button, Link components in field declarations
        for (FieldDeclaration field : clazz.getFields()) {
            String type = field.getVariables().get(0).getType().toString();
            String name = field.getVariables().get(0).getNameAsString();
            
            if (type.contains("Anchor") || type.contains("RouterLink") || 
                (type.contains("Button") && !type.contains("ButtonGroup"))) {
                info.addInteractiveElement(name, type);
            }
        }

        // Check constructor for navigation setup
        for (ConstructorDeclaration ctor : clazz.getConstructors()) {
            BlockStmt body = ctor.getBody();
            if (body != null) {
                for (MethodCallExpr call : body.findAll(MethodCallExpr.class)) {
                    String methodName = call.getNameAsString();
                    if (methodName.matches("addToNavbar|addToDrawer|setDrawerOpened|setNavigationTarget|addToMenu")) {
                        info.addNavigationSetupCall(methodName);
                    }
                }
            }
        }

        // Analyze layout structure for professional layout indicators
        analyzeLayoutStructure(clazz, info);

        return info;
    }

    private void analyzeLayoutStructure(ClassOrInterfaceDeclaration clazz, PageNavigationInfo info) {
        // Check for AppLayout usage (professional layout)
        for (ClassOrInterfaceType extended : clazz.getExtendedTypes()) {
            String name = extended.getNameAsString();
            if (name.contains("AppLayout") || name.contains("MainLayout") || name.contains("Drawer")) {
                info.setHasProfessionalLayout(true);
                info.addLayoutComponent(name);
            }
        }

        // Check for DrawerToggle, Navbar, Footer in field declarations
        for (FieldDeclaration field : clazz.getFields()) {
            String type = field.getVariables().get(0).getType().toString();
            String name = field.getVariables().get(0).getNameAsString();
            
            if (type.contains("DrawerToggle") || type.contains("Navbar") || 
                type.contains("Footer") || type.contains("Header") ||
                type.contains("Sidebar") || type.contains("MenuBar")) {
                info.addLayoutComponent(name + " (" + type + ")");
                info.setHasProfessionalLayout(true);
            }
        }

        // Check for responsive layout components
        for (FieldDeclaration field : clazz.getFields()) {
            String type = field.getVariables().get(0).getType().toString();
            if (type.contains("Responsive") || type.contains("Breakpoint") || 
                type.contains("FlexLayout") || type.contains("HorizontalLayout") ||
                type.contains("VerticalLayout") || type.contains("OrderedLayout")) {
                info.setHasResponsiveLayout(true);
            }
        }

        // Check for theme/CSS imports indicating professional styling
        for (MethodDeclaration method : clazz.getMethods()) {
            String methodName = method.getNameAsString();
            if (methodName.matches("addTheme|addCss|setTheme|addStyle")) {
                info.setHasTheming(true);
            }
        }
    }

    private boolean hasRouteAnnotation(ClassOrInterfaceDeclaration clazz) {
        for (AnnotationExpr annotation : clazz.getAnnotations()) {
            String name = annotation.getNameAsString();
            // Match simple name "Route" or fully qualified "*.Route"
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
            // Handle SingleMemberAnnotationExpr (e.g., @Route("user/profile"))
            else if (annotation instanceof SingleMemberAnnotationExpr single) {
                String value = single.getMemberValue().toString().replace("\"", "");
                if (value.isEmpty() || value.equals("")) {
                    return Optional.of("/");
                }
                String v = value;
                if (!v.startsWith("/")) v = "/" + v;
                return Optional.of(v);
            }
            // Handle MarkerAnnotationExpr (e.g., @Route without parameters)
            else if (name.equals("Route") || name.endsWith(".Route")) {
                return Optional.of("/");
            }
        }
        return Optional.empty();
    }
}
