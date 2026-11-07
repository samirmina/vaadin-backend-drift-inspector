package com.backendmcp.backend;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.nodeTypes.NodeWithAnnotations;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.github.javaparser.ast.type.Type;
import com.github.javaparser.symbolsolver.JavaSymbolSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.CombinedTypeSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.JarTypeSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.ReflectionTypeSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.JavaParserTypeSolver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

public class BackendAnalyzer {

    private final JavaParser parser;
    private final CombinedTypeSolver typeSolver;

    public BackendAnalyzer(Path backendRoot) {
        this.parser = new JavaParser();
        this.typeSolver = buildTypeSolver(backendRoot);
        JavaSymbolSolver symbolSolver = new JavaSymbolSolver(typeSolver);
        parser.getParserConfiguration().setSymbolResolver(symbolSolver);
    }

    private CombinedTypeSolver buildTypeSolver(Path backendRoot) {
        CombinedTypeSolver combined = new CombinedTypeSolver();
        combined.add(new ReflectionTypeSolver());
        try {
            combined.add(new JavaParserTypeSolver(backendRoot));
            Files.walk(backendRoot)
                .filter(p -> p.toString().endsWith(".jar"))
                .forEach(p -> {
                    try { combined.add(new JarTypeSolver(p.toFile())); } catch (IOException ignored) {}
                });
        } catch (IOException ignored) {}
        return combined;
    }

    public BackendModel analyze(Path backendRoot) {
        List<ControllerEndpoint> endpoints = new ArrayList<>();
        List<ServiceMethod> serviceMethods = new ArrayList<>();
        List<EntityField> entityFields = new ArrayList<>();
        List<DtoDefinition> dtos = new ArrayList<>();
        List<EnumDefinition> enums = new ArrayList<>();
        Map<String, String> serviceToClassMap = new HashMap<>();

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> analyzeFile(file, endpoints, serviceMethods, entityFields, dtos, enums, serviceToClassMap));
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory", e);
        }

        return new BackendModel(endpoints, serviceMethods, entityFields, dtos, enums, serviceToClassMap);
    }

    private void analyzeFile(Path file, List<ControllerEndpoint> endpoints, List<ServiceMethod> serviceMethods,
                             List<EntityField> entityFields, List<DtoDefinition> dtos,
                             List<EnumDefinition> enums, Map<String, String> serviceToClassMap) {
        try {
            var parseResult = parser.parse(file);
            if (!parseResult.isSuccessful()) {
                return;
            }
            CompilationUnit cu = parseResult.getResult().get();
            
            // Process classes and interfaces
            cu.findAll(ClassOrInterfaceDeclaration.class).forEach(clazz -> {
                String className = clazz.getFullyQualifiedName().orElse(clazz.getNameAsString());
                
                if (hasAnnotation(clazz, "RestController") || hasAnnotation(clazz, "Controller")) {
                    extractControllerEndpoints(clazz, className, endpoints, serviceToClassMap);
                }
                if (hasAnnotation(clazz, "Service") || hasAnnotation(clazz, "Component") || hasAnnotation(clazz, "Repository")) {
                    extractServiceMethods(clazz, className, serviceMethods);
                    serviceToClassMap.put(className, className);
                }
                if (hasAnnotation(clazz, "Entity")) {
                    extractEntityFields(clazz, className, entityFields);
                }
                if (isDtoClass(clazz)) {
                    extractDto(clazz, className, dtos);
                }
            });
            
            // Process enums separately (EnumDeclaration is not a ClassOrInterfaceDeclaration)
            cu.findAll(EnumDeclaration.class).forEach(enumDecl -> {
                String className = enumDecl.getFullyQualifiedName().orElse(enumDecl.getNameAsString());
                extractEnum(enumDecl, className, enums);
            });
        } catch (Exception e) {
            // Skip parse errors
        }
    }

    private void extractControllerEndpoints(ClassOrInterfaceDeclaration clazz, String className,
                                            List<ControllerEndpoint> endpoints, Map<String, String> serviceToClassMap) {
        String classPath = getClassPath(clazz);
        
        clazz.getMethods().forEach(method -> {
            Optional<String> httpMethod = getHttpMethod(method);
            Optional<String> path = getRequestPath(method, clazz);
            if (httpMethod.isPresent() && path.isPresent()) {
                String returnType = resolveTypeWithFallback(method.getType(), clazz);
                List<String> paramTypes = method.getParameters().stream()
                    .map(p -> resolveTypeWithFallback(p.getType(), clazz))
                    .collect(Collectors.toList());
                String serviceCalled = findServiceCalled(method);
                
                String fullPath = classPath + path.get();
                if (fullPath.isEmpty() || fullPath.equals("/")) {
                    fullPath = "/";
                }
                
                endpoints.add(new ControllerEndpoint(
                    className, method.getNameAsString(), httpMethod.get(),
                    fullPath, returnType, paramTypes, serviceCalled
                ));
            }
        });
    }

    private String getClassPath(ClassOrInterfaceDeclaration clazz) {
        return getAnnotationMemberValueFromNode(clazz, "RequestMapping", "value")
            .or(() -> getAnnotationMemberValueFromNode(clazz, "RequestMapping", "path"))
            .orElse("");
    }

    private Optional<String> getHttpMethod(MethodDeclaration method) {
        return method.getAnnotations().stream()
            .filter(a -> a.getNameAsString().matches("GetMapping|PostMapping|PutMapping|DeleteMapping|PatchMapping|RequestMapping"))
            .map(a -> {
                String name = a.getNameAsString();
                if (name.equals("RequestMapping")) {
                    return getAnnotationMemberValue(a, "method")
                        .map(v -> v.replace("RequestMethod.", ""))
                        .orElse("GET");
                }
                return name.replace("Mapping", "").toUpperCase();
            })
            .findFirst();
    }

    private Optional<String> getRequestPath(MethodDeclaration method, ClassOrInterfaceDeclaration clazz) {
        // Handle annotations with value/path members
        Optional<String> path = getAnnotationMemberValueFromNode(method, "GetMapping", "value")
            .or(() -> getAnnotationMemberValueFromNode(method, "PostMapping", "value"))
            .or(() -> getAnnotationMemberValueFromNode(method, "PutMapping", "value"))
            .or(() -> getAnnotationMemberValueFromNode(method, "DeleteMapping", "value"))
            .or(() -> getAnnotationMemberValueFromNode(method, "PatchMapping", "value"))
            .or(() -> getAnnotationMemberValueFromNode(method, "RequestMapping", "value"))
            .or(() -> getAnnotationMemberValueFromNode(method, "RequestMapping", "path"));
        
        // If no explicit path, check for marker annotations (e.g., @GetMapping, @PostMapping without value)
        if (path.isEmpty()) {
            for (AnnotationExpr annotation : method.getAnnotations()) {
                String name = annotation.getNameAsString();
                if (name.matches("GetMapping|PostMapping|PutMapping|DeleteMapping|PatchMapping")) {
                    if (annotation instanceof MarkerAnnotationExpr) {
                        return Optional.of(""); // Empty path means use class-level path only
                    }
                }
            }
        }
        
        return path;
    }

    private Optional<String> getAnnotationMemberValueFromNode(NodeWithAnnotations<?> node, String annotationName, String memberName) {
        return node.getAnnotations().stream()
            .filter(a -> a.getNameAsString().equals(annotationName))
            .map(a -> getAnnotationMemberValue(a, memberName))
            .flatMap(Optional::stream)
            .findFirst();
    }

    /**
     * Extracts member value from any annotation expression type.
     * Handles NormalAnnotationExpr, SingleMemberAnnotationExpr, MarkerAnnotationExpr.
     */
    private Optional<String> getAnnotationMemberValue(AnnotationExpr annotation, String memberName) {
        if (annotation instanceof NormalAnnotationExpr normal) {
            return normal.getPairs().stream()
                .filter(p -> p.getNameAsString().equals(memberName))
                .map(p -> p.getValue().toString().replace("\"", ""))
                .findFirst();
        }
        if (annotation instanceof SingleMemberAnnotationExpr single) {
            if (memberName.equals("value")) {
                return Optional.of(single.getMemberValue().toString().replace("\"", ""));
            }
        }
        // MarkerAnnotationExpr has no members (e.g., @Override)
        return Optional.empty();
    }

    private String findServiceCalled(MethodDeclaration method) {
        return method.getBody().flatMap(body -> 
            body.findAll(MethodCallExpr.class).stream()
                .filter(call -> call.getScope().isPresent())
                .map(call -> call.getScope().get().toString())
                .findFirst()
        ).orElse("");
    }

    private void extractServiceMethods(ClassOrInterfaceDeclaration clazz, String className,
                                       List<ServiceMethod> serviceMethods) {
        clazz.getMethods().forEach(method -> {
            if (method.isPublic()) {
                String returnType = resolveTypeWithFallback(method.getType(), clazz);
                List<String> paramTypes = method.getParameters().stream()
                    .map(p -> resolveTypeWithFallback(p.getType(), clazz))
                    .collect(Collectors.toList());
                List<String> calledMethods = method.getBody().map(body -> 
                    body.findAll(MethodCallExpr.class).stream()
                        .map(MethodCallExpr::getNameAsString)
                        .collect(Collectors.toList())
                ).orElse(Collections.emptyList());
                
                serviceMethods.add(new ServiceMethod(className, method.getNameAsString(), returnType, paramTypes, calledMethods));
            }
        });
    }

    private void extractEntityFields(ClassOrInterfaceDeclaration clazz, String className,
                                     List<EntityField> entityFields) {
        clazz.getFields().forEach(field -> {
            String fieldName = field.getVariables().get(0).getNameAsString();
            String fieldType = resolveTypeWithFallback(field.getElementType(), clazz);
            String getterName = "get" + Character.toUpperCase(fieldName.charAt(0)) + fieldName.substring(1);
            String setterName = "set" + Character.toUpperCase(fieldName.charAt(0)) + fieldName.substring(1);
            entityFields.add(new EntityField(className, fieldName, fieldType, getterName, setterName));
        });
    }

    private boolean isDtoClass(ClassOrInterfaceDeclaration clazz) {
        return clazz.getAnnotations().stream()
            .anyMatch(a -> a.getNameAsString().matches("Data|Value|Builder|Dto|DTO|Record"));
    }

    private void extractDto(ClassOrInterfaceDeclaration clazz, String className,
                            List<DtoDefinition> dtos) {
        List<DtoField> fields = clazz.getFields().stream()
            .flatMap(f -> f.getVariables().stream())
            .map(v -> new DtoField(v.getNameAsString(), resolveTypeWithFallback(v.getType(), clazz)))
            .collect(Collectors.toList());
        dtos.add(new DtoDefinition(className, fields));
    }

    private void extractEnum(EnumDeclaration enumDecl, String className,
                             List<EnumDefinition> enums) {
        List<String> values = enumDecl.getEntries().stream()
            .map(EnumConstantDeclaration::getNameAsString)
            .collect(Collectors.toList());
        enums.add(new EnumDefinition(className, values));
    }

    private boolean hasAnnotation(ClassOrInterfaceDeclaration clazz, String annotationName) {
        return clazz.getAnnotations().stream()
            .anyMatch(a -> a.getNameAsString().equals(annotationName));
    }

    /**
     * Resolves a type using SymbolSolver with fallback to AST-based resolution.
     * Handles generics by extracting type arguments from the AST when SymbolSolver fails.
     */
    private String resolveTypeWithFallback(Type type, ClassOrInterfaceDeclaration contextClass) {
        // First try SymbolSolver for full resolution
        try {
            var resolved = type.resolve();
            if (resolved.isReferenceType()) {
                String qualifiedName = resolved.asReferenceType().getQualifiedName();
                // Add generic type arguments if present
                String typeArgs = extractTypeArgumentsFromAST(type);
                if (!typeArgs.isEmpty()) {
                    return qualifiedName + typeArgs;
                }
                return qualifiedName;
            }
            return type.toString();
        } catch (Exception e) {
            // Fallback to AST-based resolution
            return resolveTypeFromAST(type);
        }
    }

    /**
     * Extracts generic type arguments from the AST representation of a type.
     * e.g., for "List<UserDTO>" returns "<UserDTO>"
     */
    private String extractTypeArgumentsFromAST(Type type) {
        if (type instanceof ClassOrInterfaceType classType) {
            Optional<com.github.javaparser.ast.NodeList<Type>> typeArgsOpt = classType.getTypeArguments();
            if (typeArgsOpt.isPresent() && !typeArgsOpt.get().isEmpty()) {
                String args = typeArgsOpt.get().stream()
                    .map(this::resolveTypeFromAST)
                    .collect(Collectors.joining(", "));
                return "<" + args + ">";
            }
        }
        return "";
    }

    /**
     * Resolves a type purely from its AST representation without SymbolSolver.
     * Used as fallback when SymbolSolver fails.
     */
    private String resolveTypeFromAST(Type type) {
        if (type instanceof ClassOrInterfaceType classType) {
            String name = classType.getNameAsString();
            String typeArgs = extractTypeArgumentsFromAST(classType);
            return name + typeArgs;
        }
        return type.toString();
    }

    /**
     * Resolves a type with generics support, using SymbolSolver first then AST fallback.
     * This is the main entry point for type resolution with generics support.
     */
    private String resolveTypeWithGenerics(Type type, ClassOrInterfaceDeclaration contextClass) {
        // Try SymbolSolver first for full qualification
        try {
            var resolved = type.resolve();
            if (resolved.isReferenceType()) {
                String qualifiedName = resolved.asReferenceType().getQualifiedName();
                String typeArgs = extractTypeArgumentsFromAST(type);
                return qualifiedName + typeArgs;
            }
        } catch (Exception ignored) {
            // Fall through to AST-based resolution
        }
        // Fallback: use AST-based resolution with context class imports
        return resolveTypeFromASTWithContext(type, contextClass);
    }

    /**
     * Resolves type from AST with context class imports for unqualified names.
     */
    private String resolveTypeFromASTWithContext(Type type, ClassOrInterfaceDeclaration contextClass) {
        String baseType = resolveTypeFromAST(type);
        
        // If already fully qualified, return as-is
        if (baseType.contains(".")) {
            return baseType;
        }
        
        // Try to find import in context class's compilation unit
        Optional<CompilationUnit> cu = contextClass.findCompilationUnit();
        if (cu.isPresent()) {
            // Check single-type imports
            for (ImportDeclaration imp : cu.get().getImports()) {
                if (!imp.isAsterisk() && imp.getNameAsString().endsWith("." + baseType)) {
                    return imp.getNameAsString();
                }
            }
            // Check if it's in the same package
            String packageName = cu.get().getPackageDeclaration().map(p -> p.getNameAsString() + ".").orElse("");
            if (!packageName.isEmpty()) {
                return packageName + baseType;
            }
        }
        return baseType;
    }
}
