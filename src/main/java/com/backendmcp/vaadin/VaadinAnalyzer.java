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

public class VaadinAnalyzer {

    private final JavaParser parser;

    public VaadinAnalyzer() {
        this.parser = new JavaParser();
    }

    public VaadinModel analyze(Path vaadinRoot) {
        return analyze(vaadinRoot, null);
    }

    public VaadinModel analyze(Path vaadinRoot, com.backendmcp.config.DriftInspectorConfig config) {
        List<VaadinView> views = new ArrayList<>();
        List<VaadinComponent> components = new ArrayList<>();
        List<BinderUsage> binders = new ArrayList<>();
        List<GridUsage> grids = new ArrayList<>();
        List<NavigationItem> navigation = new ArrayList<>();
        Map<String, String> viewToRouteMap = new HashMap<>();

        try {
            Files.walk(vaadinRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> analyzeFile(file, views, components, binders, grids, navigation, viewToRouteMap));
        } catch (IOException e) {
            handleAnalyzeIOException(e);
        }

        return new VaadinModel(views, components, binders, grids, navigation, viewToRouteMap);
    }

    void handleAnalyzeIOException(IOException e) {
        throw new RuntimeException("Failed to walk Vaadin directory", e);
    }

    private void analyzeFile(Path file, List<VaadinView> views, List<VaadinComponent> components,
                             List<BinderUsage> binders, List<GridUsage> grids,
                             List<NavigationItem> navigation, Map<String, String> viewToRouteMap) {
        try {
            CompilationUnit cu = parser.parse(file).getResult().orElseThrow();
            
            cu.findAll(ClassOrInterfaceDeclaration.class).forEach(clazz -> {
                String className = clazz.getFullyQualifiedName().orElse(clazz.getNameAsString());
                
                if (hasRouteAnnotation(clazz)) {
                    extractView(clazz, className, views, binders, grids, viewToRouteMap, navigation);
                } else if (isVaadinComponent(clazz)) {
                    extractComponent(clazz, className, components);
                }
                
                extractNavigation(clazz, className, navigation);
            });
        } catch (Exception e) {
            handleAnalyzeFileException(file, e);
        }
    }

    void handleAnalyzeFileException(Path file, Exception e) {
        // Skip parse errors
    }

    private void extractView(ClassOrInterfaceDeclaration clazz, String className,
                             List<VaadinView> views, List<BinderUsage> binders,
                             List<GridUsage> grids, Map<String, String> viewToRouteMap,
                             List<NavigationItem> navigation) {
        String routePath = getRoutePath(clazz).orElse("");
        viewToRouteMap.put(className, routePath);
        
        List<String> injectedServices = new ArrayList<>();
        
        for (FieldDeclaration field : clazz.getFields()) {
            if (hasAutowiredAnnotation(field) || hasInjectAnnotation(field)) {
                for (VariableDeclarator var : field.getVariables()) {
                    injectedServices.add(var.getType().toString());
                }
            }
        }
        
        for (ConstructorDeclaration ctor : clazz.getConstructors()) {
            boolean ctorHasAutowired = hasAutowiredAnnotation(ctor) || hasInjectAnnotation(ctor);
            for (Parameter param : ctor.getParameters()) {
                if (ctorHasAutowired || hasAutowiredAnnotationParameter(param) || hasInjectAnnotationParameter(param)) {
                    injectedServices.add(param.getType().toString());
                }
            }
        }

        List<String> binderFields = new ArrayList<>();
        List<String> gridFields = new ArrayList<>();
        List<String> componentFields = new ArrayList<>();

        for (FieldDeclaration field : clazz.getFields()) {
            String type = field.getVariables().get(0).getType().toString();
            String name = field.getVariables().get(0).getNameAsString();
            if (type.contains("Binder")) {
                binderFields.add(name);
                extractBinder(field, className, name, binders);
            } else if (type.contains("Grid")) {
                gridFields.add(name);
                extractGrid(field, className, name, grids);
            } else if (isVaadinComponentType(type)) {
                componentFields.add(name);
            }
        }

        // Extract Vaadin security annotations
        List<String> securityAnnotations = new ArrayList<>();
        List<String> rolesAllowed = new ArrayList<>();
        boolean anonymousAllowed = false;
        boolean permitAll = false;

        for (AnnotationExpr annotation : clazz.getAnnotations()) {
            String annotationName = annotation.getNameAsString();
            if (annotationName.equals("AnonymousAllowed")) {
                anonymousAllowed = true;
                securityAnnotations.add("AnonymousAllowed");
            } else if (annotationName.equals("PermitAll")) {
                permitAll = true;
                securityAnnotations.add("PermitAll");
            } else if (annotationName.equals("RolesAllowed")) {
                securityAnnotations.add("RolesAllowed");
                extractRolesAllowed(annotation, rolesAllowed);
            }
        }

        views.add(new VaadinView(className, routePath, injectedServices, binderFields, gridFields, componentFields,
                                 securityAnnotations, rolesAllowed, anonymousAllowed, permitAll));
        navigation.add(new NavigationItem(routePath, className, ""));
    }

    private void extractRolesAllowed(AnnotationExpr annotation, List<String> rolesAllowed) {
        if (annotation instanceof NormalAnnotationExpr normal) {
            normal.getPairs().stream()
                .filter(p -> p.getNameAsString().equals("value"))
                .findFirst()
                .ifPresent(p -> {
                    String value = p.getValue().toString().replace("\"", "");
                    if (value.startsWith("{") && value.endsWith("}")) {
                        value = value.substring(1, value.length() - 1);
                    }
                    for (String role : value.split(",")) {
                        rolesAllowed.add(role.trim());
                    }
                });
        } else if (annotation instanceof SingleMemberAnnotationExpr single) {
            String value = single.getMemberValue().toString().replace("\"", "");
            if (value.startsWith("{") && value.endsWith("}")) {
                value = value.substring(1, value.length() - 1);
            }
            for (String role : value.split(",")) {
                rolesAllowed.add(role.trim());
            }
        }
    }

    private void extractBinder(FieldDeclaration field, String viewClass, String binderFieldName,
                               List<BinderUsage> binders) {
        List<BinderBinding> bindings = new ArrayList<>();
        
        field.getParentNode().ifPresent(parent -> {
            parent.findAll(MethodCallExpr.class).stream()
                .filter(call -> call.getScope().map(s -> s.toString().equals(binderFieldName)).orElse(false))
                .filter(call -> call.getNameAsString().equals("bind"))
                .forEach(call -> {
                    String beanType = field.getVariables().get(0).getType().toString();
                    if (beanType.contains("<")) {
                        beanType = beanType.substring(beanType.indexOf("<") + 1, beanType.indexOf(">"));
                    }
                    call.getArguments().stream()
                        .map(arg -> extractBinderBinding(arg))
                        .filter(Objects::nonNull)
                        .forEach(bindings::add);
                });
        });
        
        String beanType = field.getVariables().get(0).getType().toString();
        if (beanType.contains("<")) {
            beanType = beanType.substring(beanType.indexOf("<") + 1, beanType.indexOf(">"));
        }
        binders.add(new BinderUsage(viewClass, binderFieldName, beanType, bindings));
    }

    private BinderBinding extractBinderBinding(Expression arg) {
        if (arg instanceof MethodCallExpr) {
            MethodCallExpr call = (MethodCallExpr) arg;
            if (call.getNameAsString().equals("withConverter")) {
                return new BinderBinding("", "", "converter");
            }
        }
        if (arg instanceof StringLiteralExpr) {
            StringLiteralExpr str = (StringLiteralExpr) arg;
            return new BinderBinding(str.asString(), str.asString(), "field");
        }
        if (arg instanceof LambdaExpr) {
            return new BinderBinding("lambda", "lambda", "valueProvider");
        }
        if (arg instanceof MethodReferenceExpr) {
            MethodReferenceExpr ref = (MethodReferenceExpr) arg;
            return new BinderBinding(ref.getIdentifier(), ref.getIdentifier(), "methodReference");
        }
        return new BinderBinding("", "", "unknown");
    }

    private void extractGrid(FieldDeclaration field, String viewClass, String gridFieldName,
                             List<GridUsage> grids) {
        String itemType = field.getVariables().get(0).getType().toString();
        if (itemType.contains("<")) {
            itemType = itemType.substring(itemType.indexOf("<") + 1, itemType.indexOf(">"));
        }
        
        List<GridColumn> columns = new ArrayList<>();
        field.getParentNode().ifPresent(parent -> {
            parent.findAll(MethodCallExpr.class).stream()
                .filter(call -> call.getScope().map(s -> s.toString().equals(gridFieldName)).orElse(false))
                .filter(call -> call.getNameAsString().matches("addColumn|addComponentColumn"))
                .forEach(call -> {
                    String property = "";
                    String header = "";
                    String valueProvider = "";
                    
                    if (!call.getArguments().isEmpty()) {
                        Expression firstArg = call.getArguments().get(0);
                        if (firstArg instanceof MethodReferenceExpr) {
                            MethodReferenceExpr ref = (MethodReferenceExpr) firstArg;
                            property = ref.getIdentifier();
                            valueProvider = ref.toString();
                        } else if (firstArg instanceof LambdaExpr) {
                            valueProvider = "lambda";
                        } else if (firstArg instanceof StringLiteralExpr) {
                            StringLiteralExpr str = (StringLiteralExpr) firstArg;
                            header = str.asString();
                        }
                    }
                    if (call.getArguments().size() > 1) {
                        Expression secondArg = call.getArguments().get(1);
                        if (secondArg instanceof StringLiteralExpr) {
                            StringLiteralExpr str = (StringLiteralExpr) secondArg;
                            header = str.asString();
                        }
                    }
                    columns.add(new GridColumn(property, header, valueProvider));
                });
        });
        grids.add(new GridUsage(viewClass, gridFieldName, itemType, columns));
    }

    private void extractComponent(ClassOrInterfaceDeclaration clazz, String className,
                                  List<VaadinComponent> components) {
        List<String> injectedServices = new ArrayList<>();
        
        for (FieldDeclaration field : clazz.getFields()) {
            if (hasAutowiredAnnotation(field) || hasInjectAnnotation(field)) {
                for (VariableDeclarator var : field.getVariables()) {
                    injectedServices.add(var.getType().toString());
                }
            }
        }
        
        for (ConstructorDeclaration ctor : clazz.getConstructors()) {
            boolean ctorHasAutowired = hasAutowiredAnnotation(ctor) || hasInjectAnnotation(ctor);
            for (Parameter param : ctor.getParameters()) {
                if (ctorHasAutowired || hasAutowiredAnnotationParameter(param) || hasInjectAnnotationParameter(param)) {
                    injectedServices.add(param.getType().toString());
                }
            }
        }

        List<String> eventHandlers = new ArrayList<>();
        for (MethodDeclaration method : clazz.getMethods()) {
            for (Parameter param : method.getParameters()) {
                String paramType = param.getType().toString();
                if (paramType.contains("Event") || paramType.contains("Click")) {
                    eventHandlers.add(method.getNameAsString());
                    break;
                }
            }
        }

        String componentType = clazz.getNameAsString();
        if (!clazz.getExtendedTypes().isEmpty()) {
            componentType = clazz.getExtendedTypes().get(0).getNameAsString();
        }

        components.add(new VaadinComponent(className, componentType, injectedServices, eventHandlers));
    }

    private void extractNavigation(ClassOrInterfaceDeclaration clazz, String className,
                                   List<NavigationItem> navigation) {
        getRoutePath(clazz).ifPresent(route -> {
            Optional<String> parentLayout = Optional.empty();
            
            for (AnnotationExpr annotation : clazz.getAnnotations()) {
                if (!annotation.getNameAsString().equals("Route")) continue;
                
                if (annotation instanceof NormalAnnotationExpr) {
                    NormalAnnotationExpr normal = (NormalAnnotationExpr) annotation;
                    Optional<com.github.javaparser.ast.expr.MemberValuePair> layoutPair = normal.getPairs().stream()
                        .filter(p -> p.getNameAsString().equals("layout"))
                        .findFirst();
                    
                    if (layoutPair.isPresent()) {
                        parentLayout = Optional.of(layoutPair.get().getValue().toString().replace("\"", ""));
                        break;
                    }
                }
            }
            
            navigation.add(new NavigationItem(route, className, parentLayout.orElse("")));
        });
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
            else if (annotation.getNameAsString().equals("Route")) {
                return Optional.of("/");
            }
        }
        return Optional.empty();
    }

    private boolean hasRouteAnnotation(ClassOrInterfaceDeclaration clazz) {
        return clazz.getAnnotations().stream()
            .anyMatch(a -> a.getNameAsString().equals("Route"));
    }

    private boolean isVaadinComponent(ClassOrInterfaceDeclaration clazz) {
        return clazz.getExtendedTypes().stream()
            .anyMatch(t -> t.getNameAsString().matches("Component|Composite|Layout|Div|VerticalLayout|HorizontalLayout|FormLayout"));
    }

    private boolean isVaadinComponentType(String type) {
        return type.matches(".*(Button|TextField|ComboBox|Grid|DatePicker|CheckBox|RadioButtonGroup|Upload|Tabs|Accordion|Dialog|Notification|TextArea|PasswordField|EmailField|NumberField|DatePicker|TimePicker|Checkbox|RadioButtonGroup|Select|ComboBox|ListBox|TreeGrid|Grid|Tree|TabSheet|Accordion|SplitLayout|Tabs|MenuBar|ContextMenu|Tooltip|Dialog|Notification|MessageInput|Chat|Board|GridLayout|VerticalLayout|HorizontalLayout|FormLayout|Div|Span|Label|Anchor|Image|Icon|Avatar|ProgressBar|Slider|RangeSlider|Upload|FileUpload|DatePicker|TimePicker|ComboBox|Select|ListBox|TreeGrid|Grid|Tree|TabSheet|Accordion).*");
    }

    private boolean hasAutowiredAnnotation(BodyDeclaration<?> decl) {
        for (AnnotationExpr annotation : decl.getAnnotations()) {
            if (annotation.getNameAsString().equals("Autowired")) {
                return true;
            }
        }
        return false;
    }

    private boolean hasInjectAnnotation(BodyDeclaration<?> decl) {
        for (AnnotationExpr annotation : decl.getAnnotations()) {
            if (annotation.getNameAsString().equals("Inject")) {
                return true;
            }
        }
        return false;
    }

    private boolean hasAutowiredAnnotationParameter(com.github.javaparser.ast.body.Parameter param) {
        for (AnnotationExpr annotation : param.getAnnotations()) {
            if (annotation.getNameAsString().equals("Autowired")) {
                return true;
            }
        }
        return false;
    }

    private boolean hasInjectAnnotationParameter(com.github.javaparser.ast.body.Parameter param) {
        for (AnnotationExpr annotation : param.getAnnotations()) {
            if (annotation.getNameAsString().equals("Inject")) {
                return true;
            }
        }
        return false;
    }
}