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
import java.util.Objects;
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
                .forEach(p -> handleJarTypeSolver(p, combined));
        } catch (IOException ignored) {
            handleBuildTypeSolverIOException(ignored);
        }
        return combined;
    }

    protected void handleJarTypeSolver(Path jarPath, CombinedTypeSolver combined) {
        try {
            combined.add(new JarTypeSolver(jarPath.toFile()));
        } catch (IOException ignored) {
            handleJarTypeSolverIOException(ignored);
        }
    }

    protected void handleJarTypeSolverIOException(IOException e) {
        // Silently skip invalid JAR files
    }

    protected void handleBuildTypeSolverIOException(IOException e) {
        // Silently skip invalid backend root
    }

    public BackendModel analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public BackendModel analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {
        List<ControllerEndpoint> endpoints = new ArrayList<>();
        List<ServiceMethod> serviceMethods = new ArrayList<>();
        List<RepositoryMethod> repositoryMethods = new ArrayList<>();
        List<EntityField> entityFields = new ArrayList<>();
        List<DtoDefinition> dtos = new ArrayList<>();
        List<EnumDefinition> enums = new ArrayList<>();
        Map<String, String> serviceToClassMap = new HashMap<>();

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> analyzeFile(file, endpoints, serviceMethods, repositoryMethods, entityFields, dtos, enums, serviceToClassMap));
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory", e);
        }

        return new BackendModel(endpoints, serviceMethods, repositoryMethods, entityFields, dtos, enums, serviceToClassMap);
    }

private void analyzeFile(Path file, List<ControllerEndpoint> endpoints, List<ServiceMethod> serviceMethods,
                              List<RepositoryMethod> repositoryMethods, List<EntityField> entityFields, List<DtoDefinition> dtos,
                              List<EnumDefinition> enums, Map<String, String> serviceToClassMap) {
        try {
            CompilationUnit cu = parser.parse(file).getResult().orElseThrow();
            
            cu.findAll(ClassOrInterfaceDeclaration.class).forEach(clazz -> {
                String className = clazz.getFullyQualifiedName().orElse(clazz.getNameAsString());
                
                if (hasAnnotation(clazz, "RestController") || hasAnnotation(clazz, "Controller")) {
                    extractControllerEndpoints(clazz, className, endpoints, serviceToClassMap);
                }
                if (isRepositoryInterface(clazz)) {
                    extractRepositoryMethods(clazz, className, repositoryMethods);
                    serviceToClassMap.put(className, className);
                } else if (hasAnnotation(clazz, "Service") || hasAnnotation(clazz, "Component")) {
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
            
            // Also find enums (EnumDeclaration, not ClassOrInterfaceDeclaration)
            cu.findAll(com.github.javaparser.ast.body.EnumDeclaration.class).forEach(enumDecl -> {
                String className = enumDecl.getFullyQualifiedName().orElse(enumDecl.getNameAsString());
                extractEnum(enumDecl, className, enums);
            });
        } catch (Exception e) {
            handleAnalyzeFileException(e);
        }
    }

    protected void handleAnalyzeFileException(Exception e) {
        // Skip parse errors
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
                List<String> paramNames = method.getParameters().stream()
                    .map(p -> p.getNameAsString())
                    .collect(Collectors.toList());
                List<String> paramAnnotations = method.getParameters().stream()
                    .map(p -> p.getAnnotations().stream()
                        .map(AnnotationExpr::getNameAsString)
                        .collect(Collectors.joining(",")))
                    .collect(Collectors.toList());
                String serviceCalled = findServiceCalled(method);
                List<String> methodAnnotations = method.getAnnotations().stream()
                    .map(AnnotationExpr::getNameAsString)
                    .collect(Collectors.toList());
                List<String> classAnnotations = clazz.getAnnotations().stream()
                    .map(AnnotationExpr::getNameAsString)
                    .collect(Collectors.toList());
                
                // Extract security annotations with SpEL expressions
                String preAuthorizeExpression = extractSpelExpression(method, "PreAuthorize");
                String postAuthorizeExpression = extractSpelExpression(method, "PostAuthorize");
                List<String> securedRoles = extractSecuredRoles(method);
                List<String> rolesAllowed = extractRolesAllowed(method);
                
                String fullPath = classPath + path.get();
                if (fullPath.isEmpty() || fullPath.equals("/")) {
                    fullPath = "/";
                }
                
                endpoints.add(new ControllerEndpoint(
                    className, method.getNameAsString(), httpMethod.get(),
                    fullPath, returnType, paramTypes, paramNames, paramAnnotations, serviceCalled,
                    methodAnnotations, classAnnotations, preAuthorizeExpression, postAuthorizeExpression, securedRoles, rolesAllowed
                ));
            }
        });
    }

    private String extractSpelExpression(MethodDeclaration method, String annotationName) {
        return method.getAnnotations().stream()
            .filter(a -> a.getNameAsString().equals(annotationName))
            .map(a -> {
                if (a instanceof NormalAnnotationExpr normal) {
                    return normal.getPairs().stream()
                        .filter(p -> p.getNameAsString().equals("value"))
                        .map(p -> p.getValue().toString().replace("\"", ""))
                        .findFirst()
                        .orElse(null);
                } else if (a instanceof SingleMemberAnnotationExpr single) {
                    return single.getMemberValue().toString().replace("\"", "");
                }
                return null;
            })
            .filter(Objects::nonNull)
            .findFirst()
            .orElse(null);
    }

    private List<String> extractSecuredRoles(MethodDeclaration method) {
        List<String> roles = new ArrayList<>();
        for (AnnotationExpr annotation : method.getAnnotations()) {
            if (annotation.getNameAsString().equals("Secured")) {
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
                                roles.add(role.trim());
                            }
                        });
                } else if (annotation instanceof SingleMemberAnnotationExpr single) {
                    String value = single.getMemberValue().toString().replace("\"", "");
                    if (value.startsWith("{") && value.endsWith("}")) {
                        value = value.substring(1, value.length() - 1);
                    }
                    for (String role : value.split(",")) {
                        roles.add(role.trim());
                    }
                }
            }
        }
        return roles;
    }

    private List<String> extractRolesAllowed(MethodDeclaration method) {
        List<String> roles = new ArrayList<>();
        for (AnnotationExpr annotation : method.getAnnotations()) {
            if (annotation.getNameAsString().equals("RolesAllowed")) {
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
                                roles.add(role.trim());
                            }
                        });
                } else if (annotation instanceof SingleMemberAnnotationExpr single) {
                    String value = single.getMemberValue().toString().replace("\"", "");
                    if (value.startsWith("{") && value.endsWith("}")) {
                        value = value.substring(1, value.length() - 1);
                    }
                    for (String role : value.split(",")) {
                        roles.add(role.trim());
                    }
                }
            }
        }
        return roles;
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
        Optional<String> path = getAnnotationMemberValueFromNode(method, "GetMapping", "value")
            .or(() -> getAnnotationMemberValueFromNode(method, "PostMapping", "value"))
            .or(() -> getAnnotationMemberValueFromNode(method, "PutMapping", "value"))
            .or(() -> getAnnotationMemberValueFromNode(method, "DeleteMapping", "value"))
            .or(() -> getAnnotationMemberValueFromNode(method, "PatchMapping", "value"))
            .or(() -> getAnnotationMemberValueFromNode(method, "RequestMapping", "value"))
            .or(() -> getAnnotationMemberValueFromNode(method, "RequestMapping", "path"));
        
        if (path.isEmpty()) {
            for (AnnotationExpr annotation : method.getAnnotations()) {
                String name = annotation.getNameAsString();
                if (name.matches("GetMapping|PostMapping|PutMapping|DeleteMapping|PatchMapping")) {
                    if (annotation instanceof MarkerAnnotationExpr) {
                        return Optional.of("");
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

    private boolean isRepositoryInterface(ClassOrInterfaceDeclaration clazz) {
        if (!clazz.isInterface()) return false;
        
        // Check for @Repository annotation
        if (clazz.getAnnotations().stream()
            .anyMatch(a -> a.getNameAsString().equals("Repository"))) {
            return true;
        }
        
        // Check if extends JpaRepository, CrudRepository, PagingAndSortingRepository, etc.
        return clazz.getExtendedTypes().stream()
            .anyMatch(extendedType -> {
                String name = extendedType.getNameAsString();
                return name.matches(".*Repository") || 
                       name.equals("JpaRepository") || 
                       name.equals("CrudRepository") || 
                       name.equals("PagingAndSortingRepository");
            });
    }

private void extractRepositoryMethods(ClassOrInterfaceDeclaration clazz, String className,
                                          List<RepositoryMethod> repositoryMethods) {
        clazz.getMethods().forEach(method -> {
            // In interfaces, methods are implicitly public even without explicit modifier
            boolean isInterfaceMethod = method.isPublic() || method.isDefault() || 
                (!method.isPrivate() && !method.isProtected());
            if (isInterfaceMethod) {
                String returnType = resolveTypeWithFallback(method.getType(), clazz);
                List<String> paramTypes = method.getParameters().stream()
                    .map(p -> resolveTypeWithFallback(p.getType(), clazz))
                    .collect(Collectors.toList());
                List<String> paramNames = method.getParameters().stream()
                    .map(p -> p.getNameAsString())
                    .collect(Collectors.toList());
                
                RepositoryMethod.QueryType queryType = RepositoryMethod.QueryType.UNKNOWN;
                String queryValue = "";
                boolean isModifying = false;
                boolean isNative = false;
                String lockMode = "";
                List<String> entityGraphAttributes = List.of();
                Optional<String> specificationType = Optional.empty();
                
                // Check for @Query annotation
                for (AnnotationExpr annotation : method.getAnnotations()) {
                    String annName = annotation.getNameAsString();
                    if (annName.equals("Query")) {
                        queryType = RepositoryMethod.QueryType.ANNOTATED_QUERY;
                        queryValue = getAnnotationMemberValue(annotation, "value").orElse("");
                        isNative = getAnnotationMemberValue(annotation, "nativeQuery")
                            .map(v -> v.equals("true")).orElse(false);
                    } else if (annName.equals("Modifying")) {
                        isModifying = true;
                    } else if (annName.equals("Lock")) {
                        queryType = RepositoryMethod.QueryType.ANNOTATED_QUERY;
                        lockMode = getAnnotationMemberValue(annotation, "value")
                            .map(v -> v.replace("LockModeType.", "")).orElse("");
                    } else if (annName.equals("EntityGraph")) {
                        queryType = RepositoryMethod.QueryType.ENTITY_GRAPH;
                        entityGraphAttributes = getAnnotationMemberValue(annotation, "attributePaths")
                            .map(v -> parseStringArray(v))
                            .orElseGet(() -> getAnnotationMemberValue(annotation, "value")
                                .map(v -> parseStringArray(v))
                                .orElse(List.of()));
                    }
                }
                
                // Check for Specification return type
                if (returnType.contains("Specification")) {
                    queryType = RepositoryMethod.QueryType.SPECIFICATION;
                    specificationType = Optional.of(returnType);
                }
                
                // Check for QueryByExampleExecutor
                if (returnType.contains("Example")) {
                    queryType = RepositoryMethod.QueryType.QUERY_BY_EXAMPLE;
                }
                
                // Check for derived query from method name
                if (queryType == RepositoryMethod.QueryType.UNKNOWN) {
                    String methodName = method.getNameAsString();
                    if (methodName.startsWith("find") || methodName.startsWith("get") 
                        || methodName.startsWith("read") || methodName.startsWith("query")
                        || methodName.startsWith("search") || methodName.startsWith("count")
                        || methodName.startsWith("exists") || methodName.startsWith("delete")
                        || methodName.startsWith("remove")) {
                        queryType = RepositoryMethod.QueryType.DERIVED;
                    }
                }
                
                repositoryMethods.add(new RepositoryMethod(
                    className, method.getNameAsString(), returnType, paramTypes, paramNames,
                    queryType, queryValue, isModifying, isNative, lockMode, entityGraphAttributes, specificationType
                ));
            }
        });
    }
    
    private List<String> parseStringArray(String value) {
        String cleaned = value.replace("{", "").replace("}", "").replace("\"", "");
        if (cleaned.isBlank()) return List.of();
        return List.of(cleaned.split(",")).stream()
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .toList();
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

private void extractEnum(com.github.javaparser.ast.body.EnumDeclaration enumDecl, String className,
                              List<EnumDefinition> enums) {
        List<String> values = enumDecl.getEntries().stream()
            .map(entry -> entry.getNameAsString())
            .collect(Collectors.toList());
        enums.add(new EnumDefinition(className, values));
    }

    private boolean hasAnnotation(ClassOrInterfaceDeclaration clazz, String annotationName) {
        return clazz.getAnnotations().stream()
            .anyMatch(a -> a.getNameAsString().equals(annotationName));
    }

    private String resolveTypeWithFallback(Type type, ClassOrInterfaceDeclaration contextClass) {
        try {
            var resolved = type.resolve();
            if (resolved.isReferenceType()) {
                String qualifiedName = resolved.asReferenceType().getQualifiedName();
                String typeArgs = extractTypeArgumentsFromAST(type);
                if (!typeArgs.isEmpty()) {
                    return qualifiedName + typeArgs;
                }
                return qualifiedName;
            }
            return type.toString();
        } catch (Exception e) {
            return handleResolveTypeFallbackException(e, type, contextClass);
        }
    }

    protected String handleResolveTypeFallbackException(Exception e, Type type, ClassOrInterfaceDeclaration contextClass) {
        return resolveTypeFromAST(type);
    }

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

    private String resolveTypeFromAST(Type type) {
        if (type instanceof ClassOrInterfaceType classType) {
            String name = classType.getNameAsString();
            String typeArgs = extractTypeArgumentsFromAST(classType);
            return name + typeArgs;
        }
        return type.toString();
    }

    private String resolveTypeWithGenerics(Type type, ClassOrInterfaceDeclaration contextClass) {
        try {
            var resolved = type.resolve();
            if (resolved.isReferenceType()) {
                String qualifiedName = resolved.asReferenceType().getQualifiedName();
                String typeArgs = extractTypeArgumentsFromAST(type);
                return qualifiedName + typeArgs;
            }
        } catch (Exception ignored) {
            handleResolveTypeWithGenericsException(ignored);
        }
        return resolveTypeFromASTWithContext(type, contextClass);
    }

    protected void handleResolveTypeWithGenericsException(Exception ignored) {
        // Fall back to AST-based resolution
    }

    private String resolveTypeFromASTWithContext(Type type, ClassOrInterfaceDeclaration contextClass) {
        String baseType = resolveTypeFromAST(type);
        if (baseType.contains(".")) {
            return baseType;
        }
        Optional<CompilationUnit> cu = contextClass.findCompilationUnit();
        if (cu.isPresent()) {
            for (ImportDeclaration imp : cu.get().getImports()) {
                if (!imp.isAsterisk() && imp.getNameAsString().endsWith("." + baseType)) {
                    return imp.getNameAsString();
                }
            }
            String packageName = cu.get().getPackageDeclaration().map(p -> p.getNameAsString() + ".").orElse("");
            if (!packageName.isEmpty()) {
                return packageName + baseType;
            }
        }
        return baseType;
    }
}