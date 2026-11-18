package com.backendmcp.dependency;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.FieldAccessExpr;
import com.github.javaparser.ast.expr.InstanceOfExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.github.javaparser.resolution.declarations.ResolvedReferenceTypeDeclaration;
import com.github.javaparser.resolution.types.ResolvedType;
import com.github.javaparser.symbolsolver.JavaSymbolSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.CombinedTypeSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.JarTypeSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.JavaParserTypeSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.ReflectionTypeSolver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public class DependencyAnalyzer {

    private final JavaParser parser;
    private final CombinedTypeSolver typeSolver;
    private final Set<Path> moduleRoots;
    private final Map<String, Path> classToModuleRoot;

    public DependencyAnalyzer(Path backendRoot) {
        this(Collections.singletonList(backendRoot));
    }

    public DependencyAnalyzer(List<Path> moduleRoots) {
        this.moduleRoots = new HashSet<>(moduleRoots == null ? Collections.emptySet() : moduleRoots);
        this.parser = new JavaParser();
        this.typeSolver = buildTypeSolver(new ArrayList<>(this.moduleRoots));
        this.classToModuleRoot = new HashMap<>();
        try {
            JavaSymbolSolver symbolSolver = new JavaSymbolSolver(typeSolver);
            parser.getParserConfiguration().setSymbolResolver(symbolSolver);
        } catch (Exception ignored) {
        }
        buildClassToModuleMapping();
    }

    private CombinedTypeSolver buildTypeSolver(List<Path> moduleRoots) {
        CombinedTypeSolver combined = new CombinedTypeSolver();
        combined.add(new ReflectionTypeSolver());
        for (Path root : moduleRoots) {
            if (root == null) continue;
            try {
                if (Files.exists(root)) {
                    combined.add(new JavaParserTypeSolver(root));
                }
                Files.walk(root)
                        .filter(Files::isRegularFile)
                        .filter(p -> p.toString().endsWith(".jar"))
                        .forEach(p -> {
                            try {
                                combined.add(new JarTypeSolver(p.toFile()));
                            } catch (IOException ignored) {
                            }
                        });
            } catch (Exception ignored) {
            }
        }
        return combined;
    }

    private void buildClassToModuleMapping() {
        for (Path root : moduleRoots) {
            if (root == null || !Files.exists(root)) continue;
            try {
                Files.walk(root)
                        .filter(Files::isRegularFile)
                        .filter(p -> p.toString().endsWith(".java"))
                        .forEach(file -> {
                            try {
                                Optional<CompilationUnit> opt = parser.parse(file).getResult();
                                if (opt.isEmpty()) return;
                                CompilationUnit cu = opt.get();
                                cu.findAll(ClassOrInterfaceDeclaration.class).forEach(clazz -> {
                                    String className = clazz.getFullyQualifiedName().orElse(clazz.getNameAsString());
                                    classToModuleRoot.put(className, root);
                                });
                                cu.findAll(EnumDeclaration.class).forEach(enumDecl -> {
                                    String className = enumDecl.getFullyQualifiedName().orElse(enumDecl.getNameAsString());
                                    classToModuleRoot.put(className, root);
                                });
                            } catch (Exception ignored) {
                            }
                        });
            } catch (IOException ignored) {
            }
        }
    }

    public DependencyModel analyze(Path backendRoot) {
        return analyze(Collections.singletonList(backendRoot));
    }

    public DependencyModel analyze(List<Path> backendRoots) {
        List<Path> roots = (backendRoots == null || backendRoots.isEmpty()) ? new ArrayList<>(moduleRoots) : backendRoots;
        Map<String, DependencyNode> nodes = new HashMap<>();
        Map<String, String> classToPackage = new HashMap<>();
        Map<String, CompilationUnit> classToCompilationUnit = new HashMap<>();

        for (Path root : roots) {
            if (root == null) continue;
            walkAndAnalyze(root, nodes, classToPackage, classToCompilationUnit);
        }

        List<DependencyEdge> edges = buildAllEdges(classToCompilationUnit, nodes.keySet());

        Map<String, List<String>> cycles = detectCycles(nodes.keySet(), edges);
        int circularDependencies = cycles.size();

        Set<String> classesWithDependencies = new HashSet<>();
        for (DependencyEdge e : edges) {
            classesWithDependencies.add(e.sourceClass());
            classesWithDependencies.add(e.targetClass());
        }
        int orphanedClasses = (int) nodes.keySet().stream()
                .filter(c -> !classesWithDependencies.contains(c))
                .count();

        return new DependencyModel(
                new ArrayList<>(nodes.values()),
                edges,
                nodes.size(),
                edges.size(),
                circularDependencies,
                orphanedClasses,
                cycles
        );
    }

    private void walkAndAnalyze(Path root,
                                Map<String, DependencyNode> nodes,
                                Map<String, String> classToPackage,
                                Map<String, CompilationUnit> classToCompilationUnit) {
        try {
            if (!Files.exists(root)) return;
            Files.walk(root)
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".java"))
                    .forEach(file -> {
                        try {
                            analyzeFile(file, nodes, classToPackage, classToCompilationUnit);
                        } catch (Exception ignored) {
                        }
                    });
        } catch (IOException ignored) {
        }
    }

    private void analyzeFile(Path file,
                             Map<String, DependencyNode> nodes,
                             Map<String, String> classToPackage,
                             Map<String, CompilationUnit> classToCompilationUnit) {
        try {
            Optional<CompilationUnit> opt = parser.parse(file).getResult();
            if (opt.isEmpty()) return;
            CompilationUnit cu = opt.get();

            String packageName = cu.getPackageDeclaration()
                    .map(p -> p.getNameAsString())
                    .orElse("");

            cu.findAll(ClassOrInterfaceDeclaration.class).forEach(clazz -> {
                String className = clazz.getFullyQualifiedName().orElse(clazz.getNameAsString());
                String nodeType = classifyClass(clazz);
                List<String> annotations = clazz.getAnnotations().stream()
                        .map(AnnotationExpr::getNameAsString)
                        .collect(Collectors.toList());
                List<String> extendedTypes = clazz.getExtendedTypes().stream()
                        .map(t -> t.getNameAsString())
                        .collect(Collectors.toList());
                List<String> implementedInterfaces = clazz.getImplementedTypes().stream()
                        .map(t -> t.getNameAsString())
                        .collect(Collectors.toList());
                int methodCount = clazz.getMethods().size();
                int fieldCount = clazz.getFields().size();

                nodes.put(className, new DependencyNode(
                        className, packageName, nodeType, annotations, extendedTypes,
                        implementedInterfaces, methodCount, fieldCount
                ));
                classToPackage.put(className, packageName);
                classToCompilationUnit.put(className, cu);
            });

            cu.findAll(EnumDeclaration.class).forEach(enumDecl -> {
                String className = enumDecl.getFullyQualifiedName().orElse(enumDecl.getNameAsString());
                nodes.put(className, new DependencyNode(
                        className, packageName, "enum",
                        List.of(), List.of(), List.of(),
                        enumDecl.getEntries().size(), 0
                ));
                classToPackage.put(className, packageName);
                classToCompilationUnit.put(className, cu);
            });
        } catch (Exception ignored) {
        }
    }

    private String classifyClass(ClassOrInterfaceDeclaration clazz) {
        if (clazz.isInterface()) {
            return "interface";
        }
        List<String> annotations = clazz.getAnnotations().stream()
                .map(AnnotationExpr::getNameAsString)
                .collect(Collectors.toList());
        String fqn = clazz.getFullyQualifiedName().orElse(clazz.getNameAsString());
        String lowerFqn = fqn.toLowerCase();
        String lowerName = clazz.getNameAsString().toLowerCase();

        if (annotations.contains("RestController") || annotations.contains("Controller")) {
            return "controller";
        }
        if (annotations.contains("Repository") || annotations.contains("CrudRepository") || annotations.contains("JpaRepository")) {
            return "repository";
        }
        if (annotations.contains("Service") || annotations.contains("Component") || annotations.contains("Configuration")) {
            return "service";
        }
        if (annotations.contains("Entity") || annotations.contains("Table")) {
            return "entity";
        }
        if (annotations.contains("Data") || annotations.contains("Value") || annotations.contains("Builder")) {
            // Lombok/common data holders often DTOs
            if (lowerName.endsWith("dto") || lowerName.endsWith("request") || lowerName.endsWith("response")
                    || lowerName.endsWith("command") || lowerName.endsWith("query") || lowerName.endsWith("result")
                    || lowerName.endsWith("payload") || lowerName.endsWith("vo")) {
                return "dto";
            }
        }
        if (lowerName.endsWith("dto") || lowerName.endsWith("dtos")
                || lowerName.endsWith("request") || lowerName.endsWith("response")
                || lowerName.endsWith("command") || lowerName.endsWith("query")
                || lowerName.endsWith("result") || lowerName.endsWith("payload")
                || lowerName.endsWith("vo") || lowerName.endsWith("model")) {
            return "dto";
        }
        if (lowerFqn.contains(".dto.") || lowerFqn.contains(".dtos.") || lowerFqn.contains(".model.")) {
            return "dto";
        }
        if (lowerName.startsWith("i") && Character.isUpperCase(clazz.getNameAsString().length() > 1 ? clazz.getNameAsString().charAt(1) : 'a') && annotations.contains("FunctionalInterface")) {
            return "interface";
        }
        return "other";
    }

    private List<DependencyEdge> buildAllEdges(Map<String, CompilationUnit> classToCompilationUnit, Set<String> classNames) {
        List<DependencyEdge> edges = new ArrayList<>();
        edges.addAll(buildMethodCallEdges(classToCompilationUnit, classNames));
        edges.addAll(buildFieldAccessEdges(classToCompilationUnit, classNames));
        edges.addAll(buildTypeReferenceEdges(classToCompilationUnit, classNames));
        edges.addAll(buildInjectionEdges(classToCompilationUnit, classNames));
        edges.addAll(buildBeanReturnEdges(classToCompilationUnit, classNames));
        edges.addAll(buildDeclaredTypeEdges(classToCompilationUnit, classNames));
        return dedupeEdges(edges);
    }

    private List<DependencyEdge> dedupeEdges(List<DependencyEdge> edges) {
        Map<String, DependencyEdge> map = new LinkedHashMap<>();
        for (DependencyEdge e : edges) {
            String key = e.sourceClass() + "|" + e.targetClass() + "|" + e.dependencyType() + "|" + e.sourceMethod() + "|" + e.targetMethod();
            DependencyEdge existing = map.get(key);
            if (existing != null) {
                map.put(key, new DependencyEdge(e.sourceClass(), e.targetClass(), e.sourceMethod(), e.targetMethod(), e.dependencyType(), existing.callCount() + e.callCount()));
            } else {
                map.put(key, e);
            }
        }
        return new ArrayList<>(map.values());
    }

    private List<DependencyEdge> buildMethodCallEdges(Map<String, CompilationUnit> classToCompilationUnit, Set<String> classNames) {
        List<DependencyEdge> edges = new ArrayList<>();
        for (Map.Entry<String, CompilationUnit> entry : classToCompilationUnit.entrySet()) {
            String sourceClass = entry.getKey();
            CompilationUnit cu = entry.getValue();
            cu.findAll(MethodCallExpr.class).forEach(call -> {
                try {
                    Expression scopeExpr = call.getScope().orElse(null);
                    if (scopeExpr == null) return;
                    String scopeStr = scopeExpr.toString();
                    String targetClass = resolveScopeToClass(scopeStr, classNames);
                    if (targetClass != null && !sourceClass.equals(targetClass)) {
                        edges.add(new DependencyEdge(
                                sourceClass, targetClass, call.getNameAsString(),
                                call.getNameAsString(), "method_call", 1
                        ));
                    }
                } catch (Exception ignored) {
                }
            });
        }
        return edges;
    }

    private List<DependencyEdge> buildFieldAccessEdges(Map<String, CompilationUnit> classToCompilationUnit, Set<String> classNames) {
        List<DependencyEdge> edges = new ArrayList<>();
        for (Map.Entry<String, CompilationUnit> entry : classToCompilationUnit.entrySet()) {
            String sourceClass = entry.getKey();
            CompilationUnit cu = entry.getValue();
            cu.findAll(FieldAccessExpr.class).forEach(fieldAccess -> {
                try {
                    Expression scopeExpr = fieldAccess.getScope();
                    if (scopeExpr == null) return;
                    String scopeStr = scopeExpr.toString();
                    String targetClass = resolveScopeToClass(scopeStr, classNames);
                    if (targetClass != null && !sourceClass.equals(targetClass)) {
                        edges.add(new DependencyEdge(
                                sourceClass, targetClass, fieldAccess.getNameAsString(),
                                fieldAccess.getNameAsString(), "field_access", 1
                        ));
                    }
                } catch (Exception ignored) {
                }
            });
        }
        return edges;
    }

    private List<DependencyEdge> buildTypeReferenceEdges(Map<String, CompilationUnit> classToCompilationUnit, Set<String> classNames) {
        List<DependencyEdge> edges = new ArrayList<>();
        for (Map.Entry<String, CompilationUnit> entry : classToCompilationUnit.entrySet()) {
            String sourceClass = entry.getKey();
            CompilationUnit cu = entry.getValue();

            cu.findAll(ObjectCreationExpr.class).forEach(creation -> {
                try {
                    ResolvedType resolved = creation.getType().resolve();
                    if (resolved != null && resolved.isReferenceType()) {
                        try {
                            String targetClass = resolved.asReferenceType().getQualifiedName();
                            if (targetClass != null && classNames.contains(targetClass) && !sourceClass.equals(targetClass)) {
                                edges.add(new DependencyEdge(
                                        sourceClass, targetClass, "constructor",
                                        "new", "type_reference", 1
                                ));
                            }
                        } catch (Exception ignored) {
                        }
                    }
                } catch (Exception ignored) {
                }
            });

            cu.findAll(InstanceOfExpr.class).forEach(instanceofExpr -> {
                try {
                    ResolvedType resolved = instanceofExpr.getType().resolve();
                    if (resolved != null && resolved.isReferenceType()) {
                        try {
                            String targetClass = resolved.asReferenceType().getQualifiedName();
                            if (targetClass != null && classNames.contains(targetClass) && !sourceClass.equals(targetClass)) {
                                edges.add(new DependencyEdge(
                                        sourceClass, targetClass, "instanceof",
                                        "instanceof", "type_reference", 1
                                ));
                            }
                        } catch (Exception ignored) {
                        }
                    }
                } catch (Exception ignored) {
                }
            });

            cu.findAll(ClassOrInterfaceType.class).forEach(classType -> {
                try {
                    if (classType.getTypeArguments().isPresent()) {
                        classType.getTypeArguments().get().forEach(arg -> {
                            try {
                                ResolvedType resolved = arg.resolve();
                                if (resolved != null && resolved.isReferenceType()) {
                                    try {
                                        String targetClass = resolved.asReferenceType().getQualifiedName();
                                        if (targetClass != null && classNames.contains(targetClass) && !sourceClass.equals(targetClass)) {
                                            edges.add(new DependencyEdge(
                                                    sourceClass, targetClass, "generic",
                                                    "generic", "type_reference", 1
                                            ));
                                        }
                                    } catch (Exception ignored) {
                                    }
                                }
                            } catch (Exception ignored) {
                            }
                        });
                    }
                    // Also try to resolve the raw type itself (bounded)
                    try {
                        ResolvedType resolved = classType.resolve();
                        if (resolved != null && resolved.isReferenceType()) {
                            String targetClass = resolved.asReferenceType().getQualifiedName();
                            if (targetClass != null && classNames.contains(targetClass) && !sourceClass.equals(targetClass)) {
                                edges.add(new DependencyEdge(
                                        sourceClass, targetClass, "type-ref",
                                        classType.getNameAsString(), "type_reference", 1
                                ));
                            }
                        }
                    } catch (Exception ignored) {
                    }
                } catch (Exception ignored) {
                }
            });
        }
        return edges;
    }

    private String resolveScopeToClass(String scope, Set<String> classNames) {
        if (scope == null || scope.isEmpty()) return null;
        String cleaned = scope.replaceAll("<.*>", "").replace("[]", "").trim();
        if (cleaned.isEmpty()) return null;
        if (classNames.contains(cleaned)) return cleaned;
        for (String className : classNames) {
            if (cleaned.endsWith("." + className)) return className;
        }
        String simpleName = cleaned;
        int dot = cleaned.lastIndexOf('.');
        if (dot >= 0 && dot + 1 < cleaned.length()) {
            simpleName = cleaned.substring(dot + 1);
        }
        if (simpleName.isEmpty()) return null;
        for (String className : classNames) {
            String classSimpleName = className;
            int lastDot = className.lastIndexOf('.');
            if (lastDot >= 0 && lastDot + 1 < className.length()) {
                classSimpleName = className.substring(lastDot + 1);
            }
            if (simpleName.equals(classSimpleName)) return className;
        }
        return null;
    }

    private Map<String, List<String>> detectCycles(Set<String> classNames, List<DependencyEdge> edges) {
        Map<String, List<String>> adjacency = new HashMap<>();
        for (DependencyEdge e : edges) {
            adjacency.computeIfAbsent(e.sourceClass(), k -> new ArrayList<>()).add(e.targetClass());
        }
        Map<String, List<String>> cycles = new HashMap<>();
        Set<String> visited = new HashSet<>();
        Set<String> inStack = new HashSet<>();
        List<String> path = new ArrayList<>();
        for (String node : classNames) {
            if (!visited.contains(node)) {
                dfsCycles(node, adjacency, visited, inStack, path, cycles);
            }
        }
        return cycles;
    }

    private void dfsCycles(String node, Map<String, List<String>> adjacency,
                           Set<String> visited, Set<String> inStack,
                           List<String> path, Map<String, List<String>> cycles) {
        visited.add(node);
        inStack.add(node);
        path.add(node);
        List<String> neighbors = adjacency.getOrDefault(node, List.of());
        for (String neighbor : neighbors) {
            if (!visited.contains(neighbor)) {
                dfsCycles(neighbor, adjacency, visited, inStack, path, cycles);
            } else if (inStack.contains(neighbor)) {
                int cycleStart = path.indexOf(neighbor);
                List<String> cycle = new ArrayList<>(path.subList(cycleStart, path.size()));
                cycles.putIfAbsent(node, cycle);
            }
        }
        path.remove(path.size() - 1);
        inStack.remove(node);
    }

    private List<DependencyEdge> buildInjectionEdges(Map<String, CompilationUnit> classToCompilationUnit, Set<String> classNames) {
        List<DependencyEdge> edges = new ArrayList<>();
        for (Map.Entry<String, CompilationUnit> entry : classToCompilationUnit.entrySet()) {
            String sourceClass = entry.getKey();
            CompilationUnit cu = entry.getValue();
            cu.findAll(FieldDeclaration.class).forEach(fd -> {
                try {
                    boolean isInjected = fd.getAnnotations().stream().anyMatch(a -> {
                        String n = a.getNameAsString();
                        return "Autowired".equals(n) || "Inject".equals(n) || "Resource".equals(n) || n.endsWith("Autowired") || n.endsWith("Inject") || n.endsWith("Resource");
                    });
                    if (!isInjected) return;
                    String typeName = fd.getElementType().asString();
                    String target = resolveTypeNameToClass(typeName, classNames);
                    if (target != null && !target.equals(sourceClass)) {
                        String fieldName = fd.getVariables().isEmpty() ? "" : fd.getVariables().get(0).getNameAsString();
                        edges.add(new DependencyEdge(sourceClass, target, "field", fieldName, "injection", 1));
                    }
                } catch (Exception ignored) {
                }
            });
            cu.findAll(ConstructorDeclaration.class).forEach(cd -> {
                try {
                    cd.getParameters().forEach(param -> {
                        try {
                            String typeName = param.getType().asString();
                            String target = resolveTypeNameToClass(typeName, classNames);
                            if (target != null && !sourceClass.equals(target)) {
                                edges.add(new DependencyEdge(sourceClass, target, "constructor-param", param.getNameAsString(), "injection", 1));
                            }
                        } catch (Exception ignored) {
                        }
                    });
                } catch (Exception ignored) {
                }
            });
            cu.findAll(MethodDeclaration.class).forEach(md -> {
                try {
                    if (md.getParameters().size() == 1) {
                        boolean isInjected = md.getAnnotations().stream().anyMatch(a -> {
                            String n = a.getNameAsString();
                            return "Autowired".equals(n) || "Inject".equals(n) || "Resource".equals(n) || n.endsWith("Autowired") || n.endsWith("Inject") || n.endsWith("Resource");
                        });
                        if (isInjected) {
                            String typeName = md.getParameter(0).getType().asString();
                            String target = resolveTypeNameToClass(typeName, classNames);
                            if (target != null && !target.equals(sourceClass)) {
                                edges.add(new DependencyEdge(sourceClass, target, "setter-param", md.getNameAsString(), "injection", 1));
                            }
                        } else if (md.getNameAsString().startsWith("set") && md.getNameAsString().length() > 3) {
                            String typeName = md.getParameter(0).getType().asString();
                            String target = resolveTypeNameToClass(typeName, classNames);
                            if (target != null && !target.equals(sourceClass)) {
                                edges.add(new DependencyEdge(sourceClass, target, "setter-type", md.getNameAsString(), "type_reference", 1));
                            }
                        }
                    }
                } catch (Exception ignored) {
                }
            });
        }
        return edges;
    }

    private List<DependencyEdge> buildBeanReturnEdges(Map<String, CompilationUnit> classToCompilationUnit, Set<String> classNames) {
        List<DependencyEdge> edges = new ArrayList<>();
        for (Map.Entry<String, CompilationUnit> entry : classToCompilationUnit.entrySet()) {
            String sourceClass = entry.getKey();
            CompilationUnit cu = entry.getValue();
            cu.findAll(MethodDeclaration.class).forEach(md -> {
                try {
                    boolean hasBean = md.getAnnotations().stream().anyMatch(a -> {
                        String n = a.getNameAsString();
                        return "Bean".equals(n) || n.endsWith(".Bean") || n.endsWith("Bean");
                    });
                    if (!hasBean) return;
                    String typeName = md.getType().asString();
                    if ("void".equals(typeName)) return;
                    String target = resolveTypeNameToClass(typeName, classNames);
                    if (target != null && !target.equals(sourceClass)) {
                        edges.add(new DependencyEdge(sourceClass, target, "bean-return", md.getNameAsString(), "type_reference", 1));
                    }
                } catch (Exception ignored) {
                }
            });
        }
        return edges;
    }

    private List<DependencyEdge> buildDeclaredTypeEdges(Map<String, CompilationUnit> classToCompilationUnit, Set<String> classNames) {
        List<DependencyEdge> edges = new ArrayList<>();
        for (Map.Entry<String, CompilationUnit> entry : classToCompilationUnit.entrySet()) {
            String sourceClass = entry.getKey();
            CompilationUnit cu = entry.getValue();
            cu.findAll(FieldDeclaration.class).forEach(fd -> {
                try {
                    String typeName = fd.getElementType().asString();
                    String target = resolveTypeNameToClass(typeName, classNames);
                    if (target != null && !target.equals(sourceClass)) {
                        String fieldName = fd.getVariables().isEmpty() ? "" : fd.getVariables().get(0).getNameAsString();
                        edges.add(new DependencyEdge(sourceClass, target, "field-type", fieldName, "type_reference", 1));
                    }
                } catch (Exception ignored) {
                }
            });
            cu.findAll(ConstructorDeclaration.class).forEach(cd -> {
                try {
                    cd.getParameters().forEach(param -> {
                        try {
                            String typeName = param.getType().asString();
                            String target = resolveTypeNameToClass(typeName, classNames);
                            if (target != null && !sourceClass.equals(target)) {
                                edges.add(new DependencyEdge(sourceClass, target, "param-type", param.getNameAsString(), "type_reference", 1));
                            }
                        } catch (Exception ignored) {
                        }
                    });
                    cd.getThrownExceptions().forEach(t -> {
                        try {
                            String target = resolveTypeNameToClass(t.asString(), classNames);
                            if (target != null && !sourceClass.equals(target)) {
                                edges.add(new DependencyEdge(sourceClass, target, "throws", cd.getNameAsString(), "type_reference", 1));
                            }
                        } catch (Exception ignored) {
                        }
                    });
                } catch (Exception ignored) {
                }
            });
            cu.findAll(MethodDeclaration.class).forEach(md -> {
                try {
                    String typeName = md.getType().asString();
                    if (!"void".equals(typeName)) {
                        String target = resolveTypeNameToClass(typeName, classNames);
                        if (target != null && !target.equals(sourceClass)) {
                            edges.add(new DependencyEdge(sourceClass, target, "return-type", md.getNameAsString(), "type_reference", 1));
                        }
                    }
                    md.getThrownExceptions().forEach(t -> {
                        try {
                            String target = resolveTypeNameToClass(t.asString(), classNames);
                            if (target != null && !sourceClass.equals(target)) {
                                edges.add(new DependencyEdge(sourceClass, target, "throws", md.getNameAsString(), "type_reference", 1));
                            }
                        } catch (Exception ignored) {
                        }
                    });
                } catch (Exception ignored) {
                }
            });
        }
        return edges;
    }

    private String resolveTypeNameToClass(String typeName, Set<String> classNames) {
        if (typeName == null || typeName.isEmpty()) return null;
        String cleaned = typeName.replaceAll("<.*>", "").replace("[]", "").trim();
        if (cleaned.isEmpty()) return null;
        if (classNames.contains(cleaned)) return cleaned;
        int dot = cleaned.lastIndexOf('.');
        String simple = dot >= 0 && dot + 1 < cleaned.length() ? cleaned.substring(dot + 1) : cleaned;
        for (String cn : classNames) {
            String cnSimple = cn.substring(cn.lastIndexOf('.') + 1);
            if (simple.equals(cnSimple)) return cn;
        }
        return null;
    }

    protected void handleAnalyzeFileException(Exception e) {
    }
}
