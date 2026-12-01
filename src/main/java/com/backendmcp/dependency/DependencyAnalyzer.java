package com.backendmcp.dependency;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.VariableDeclarationExpr;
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
        return analyze(backendRoot, null);
    }

    public DependencyModel analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {
        return analyze(Collections.singletonList(backendRoot));
    }

    public DependencyModel analyze(List<Path> backendRoots) {
        return analyze(backendRoots, null);
    }

    public DependencyModel analyze(List<Path> backendRoots, com.backendmcp.config.DriftInspectorConfig config) {
        List<Path> roots = (backendRoots == null || backendRoots.isEmpty()) ? new ArrayList<>(moduleRoots) : backendRoots;
        Map<String, DependencyNode> nodes = new HashMap<>();
        Map<String, String> classToPackage = new HashMap<>();
        Map<String, List<String>> classToMethods = new HashMap<>();
        Map<String, List<String>> classToFields = new HashMap<>();
        Map<String, List<String>> classToAnnotations = new HashMap<>();
        Map<String, List<String>> classToExtendedTypes = new HashMap<>();
        Map<String, List<String>> classToImplementedInterfaces = new HashMap<>();
        Map<String, CompilationUnit> classToCompilationUnit = new HashMap<>();

        for (Path root : roots) {
            if (root == null) continue;
            walkAndAnalyze(root, nodes, classToPackage, classToMethods, classToFields,
                    classToAnnotations, classToExtendedTypes, classToImplementedInterfaces, classToCompilationUnit);
        }

        List<DependencyEdge> edges = buildAllEdges(classToCompilationUnit, nodes.keySet(), classToPackage, classToExtendedTypes, classToImplementedInterfaces);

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
                                Map<String, List<String>> classToMethods,
                                Map<String, List<String>> classToFields,
                                Map<String, List<String>> classToAnnotations,
                                Map<String, List<String>> classToExtendedTypes,
                                Map<String, List<String>> classToImplementedInterfaces,
                                Map<String, CompilationUnit> classToCompilationUnit) {
        try {
            if (!Files.exists(root)) return;
            Files.walk(root)
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".java"))
                    .forEach(file -> {
                        try {
                            analyzeFile(file, nodes, classToPackage, classToMethods, classToFields,
                                    classToAnnotations, classToExtendedTypes, classToImplementedInterfaces, classToCompilationUnit);
                        } catch (Exception ignored) {
                        }
                    });
        } catch (IOException ignored) {
        }
    }

    private void analyzeFile(Path file,
                             Map<String, DependencyNode> nodes,
                             Map<String, String> classToPackage,
                             Map<String, List<String>> classToMethods,
                             Map<String, List<String>> classToFields,
                             Map<String, List<String>> classToAnnotations,
                             Map<String, List<String>> classToExtendedTypes,
                             Map<String, List<String>> classToImplementedInterfaces,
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
                classToAnnotations.put(className, annotations);
                classToExtendedTypes.put(className, extendedTypes);
                classToImplementedInterfaces.put(className, implementedInterfaces);
                List<String> methods = clazz.getMethods().stream()
                        .map(m -> m.getNameAsString())
                        .collect(Collectors.toList());
                classToMethods.put(className, methods);
                List<String> fields = clazz.getFields().stream()
                        .flatMap(f -> f.getVariables().stream())
                        .map(v -> v.getNameAsString())
                        .collect(Collectors.toList());
                classToFields.put(className, fields);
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
                classToAnnotations.put(className, List.of());
                classToExtendedTypes.put(className, List.of());
                classToImplementedInterfaces.put(className, List.of());
                classToMethods.put(className, List.of());
                classToFields.put(className, List.of());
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

    private List<DependencyEdge> buildAllEdges(Map<String, CompilationUnit> classToCompilationUnit, Set<String> classNames, Map<String, String> classToPackage,
                                               Map<String, List<String>> classToExtendedTypes, Map<String, List<String>> classToImplementedInterfaces) {
        List<DependencyEdge> edges = new ArrayList<>();
        edges.addAll(buildMethodCallEdges(classToCompilationUnit, classNames, classToPackage));
        edges.addAll(buildFieldAccessEdges(classToCompilationUnit, classNames, classToPackage));
        edges.addAll(buildTypeReferenceEdges(classToCompilationUnit, classNames, classToPackage));
        edges.addAll(buildInjectionEdges(classToCompilationUnit, classNames, classToPackage));
        edges.addAll(buildBeanReturnEdges(classToCompilationUnit, classNames, classToPackage));
        edges.addAll(buildDeclaredTypeEdges(classToCompilationUnit, classNames, classToPackage));
        edges.addAll(buildInheritanceEdges(classToExtendedTypes, classToImplementedInterfaces, classNames, classToPackage));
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

    private List<DependencyEdge> buildMethodCallEdges(Map<String, CompilationUnit> classToCompilationUnit, Set<String> classNames, Map<String, String> classToPackage) {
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

    private List<DependencyEdge> buildFieldAccessEdges(Map<String, CompilationUnit> classToCompilationUnit, Set<String> classNames, Map<String, String> classToPackage) {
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

    private List<DependencyEdge> buildTypeReferenceEdges(Map<String, CompilationUnit> classToCompilationUnit, Set<String> classNames, Map<String, String> classToPackage) {
        List<DependencyEdge> edges = new ArrayList<>();
        for (Map.Entry<String, CompilationUnit> entry : classToCompilationUnit.entrySet()) {
            String sourceClass = entry.getKey();
            String srcPkg = classToPackage.getOrDefault(sourceClass, "");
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

            // B3 extra: X.class
            cu.findAll(com.github.javaparser.ast.expr.ClassExpr.class).forEach(ce -> {
                try {
                    String tname = ce.getType().asString();
                    String target = resolveTypeNameToClass(tname, classNames, srcPkg);
                    if (target != null && !target.equals(sourceClass)) {
                        edges.add(new DependencyEdge(sourceClass, target, "class-literal", tname, "type_reference", 1));
                    } else {
                        try {
                            ResolvedType resolved = ce.getType().resolve();
                            if (resolved != null && resolved.isReferenceType()) {
                                String qn = resolved.asReferenceType().getQualifiedName();
                                if (qn != null && classNames.contains(qn) && !qn.equals(sourceClass)) {
                                    edges.add(new DependencyEdge(sourceClass, qn, "class-literal", tname, "type_reference", 1));
                                }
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
                                String argStr = arg.asString();
                                // heuristic fallback first (helps when solver fails)
                                String hTarget = resolveTypeNameToClass(argStr, classNames, srcPkg);
                                if (hTarget != null && !hTarget.equals(sourceClass)) {
                                    edges.add(new DependencyEdge(sourceClass, hTarget, "generic-arg", "generic:" + argStr, "type_reference", 1));
                                }
                                try {
                                    ResolvedType resolved = arg.resolve();
                                    if (resolved != null && resolved.isReferenceType()) {
                                        try {
                                            String targetClass = resolved.asReferenceType().getQualifiedName();
                                            if (targetClass != null && classNames.contains(targetClass) && !sourceClass.equals(targetClass)) {
                                                edges.add(new DependencyEdge(sourceClass, targetClass, "generic", "generic", "type_reference", 1));
                                            }
                                        } catch (Exception ignored) {
                                        }
                                    }
                                } catch (Exception ignored) {
                                }
                            } catch (Exception ignored) {
                            }
                        });
                    }
                    // Also try to resolve the raw type itself (bounded)
                    try {
                        String rawStr = classType.asString();
                        String hTarget = resolveTypeNameToClass(rawStr, classNames, srcPkg);
                        if (hTarget != null && !hTarget.equals(sourceClass)) {
                            edges.add(new DependencyEdge(sourceClass, hTarget, "type-ref", classType.getNameAsString(), "type_reference", 1));
                        }
                    } catch (Exception ignored) {
                    }
                    try {
                        ResolvedType resolved = classType.resolve();
                        if (resolved != null && resolved.isReferenceType()) {
                            String targetClass = resolved.asReferenceType().getQualifiedName();
                            if (targetClass != null && classNames.contains(targetClass) && !sourceClass.equals(targetClass)) {
                                edges.add(new DependencyEdge(sourceClass, targetClass, "type-ref", classType.getNameAsString(), "type_reference", 1));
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

    private List<DependencyEdge> buildInheritanceEdges(Map<String, List<String>> classToExtendedTypes,
                                                      Map<String, List<String>> classToImplementedInterfaces,
                                                      Set<String> classNames, Map<String, String> classToPackage) {
        List<DependencyEdge> edges = new ArrayList<>();
        for (Map.Entry<String, List<String>> e : classToExtendedTypes.entrySet()) {
            String src = e.getKey();
            String srcPkg = classToPackage.getOrDefault(src, "");
            for (String tname : e.getValue()) {
                if (tname == null || tname.isEmpty()) continue;
                String target = resolveTypeNameToClass(tname, classNames, srcPkg);
                if (target != null && !target.equals(src)) {
                    edges.add(new DependencyEdge(src, target, "extends", tname, "inheritance", 1));
                }
            }
        }
        for (Map.Entry<String, List<String>> e : classToImplementedInterfaces.entrySet()) {
            String src = e.getKey();
            String srcPkg = classToPackage.getOrDefault(src, "");
            for (String tname : e.getValue()) {
                if (tname == null || tname.isEmpty()) continue;
                String target = resolveTypeNameToClass(tname, classNames, srcPkg);
                if (target != null && !target.equals(src)) {
                    edges.add(new DependencyEdge(src, target, "implements", tname, "inheritance", 1));
                }
            }
        }
        return edges;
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

    private List<DependencyEdge> buildInjectionEdges(Map<String, CompilationUnit> classToCompilationUnit, Set<String> classNames, Map<String, String> classToPackage) {
        List<DependencyEdge> edges = new ArrayList<>();
        for (Map.Entry<String, CompilationUnit> entry : classToCompilationUnit.entrySet()) {
            String sourceClass = entry.getKey();
            String srcPkg = classToPackage.getOrDefault(sourceClass, "");
            CompilationUnit cu = entry.getValue();
            cu.findAll(FieldDeclaration.class).forEach(fd -> {
                try {
                    boolean isInjected = fd.getAnnotations().stream().anyMatch(a -> {
                        String n = a.getNameAsString();
                        return "Autowired".equals(n) || "Inject".equals(n) || "Resource".equals(n) || n.endsWith("Autowired") || n.endsWith("Inject") || n.endsWith("Resource");
                    });
                    if (!isInjected) return;
                    String typeName = fd.getElementType().asString();
                    String target = resolveTypeNameToClass(typeName, classNames, srcPkg);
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
                            String target = resolveTypeNameToClass(typeName, classNames, srcPkg);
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
                            String target = resolveTypeNameToClass(typeName, classNames, srcPkg);
                            if (target != null && !target.equals(sourceClass)) {
                                edges.add(new DependencyEdge(sourceClass, target, "setter-param", md.getNameAsString(), "injection", 1));
                            }
                        } else if (md.getNameAsString().startsWith("set") && md.getNameAsString().length() > 3) {
                            String typeName = md.getParameter(0).getType().asString();
                            String target = resolveTypeNameToClass(typeName, classNames, srcPkg);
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

    private List<DependencyEdge> buildBeanReturnEdges(Map<String, CompilationUnit> classToCompilationUnit, Set<String> classNames, Map<String, String> classToPackage) {
        List<DependencyEdge> edges = new ArrayList<>();
        for (Map.Entry<String, CompilationUnit> entry : classToCompilationUnit.entrySet()) {
            String sourceClass = entry.getKey();
            String srcPkg = classToPackage.getOrDefault(sourceClass, "");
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
                    String target = resolveTypeNameToClass(typeName, classNames, srcPkg);
                    if (target != null && !target.equals(sourceClass)) {
                        edges.add(new DependencyEdge(sourceClass, target, "bean-return", md.getNameAsString(), "type_reference", 1));
                    }
                } catch (Exception ignored) {
                }
            });
        }
        return edges;
    }

    private List<DependencyEdge> buildDeclaredTypeEdges(Map<String, CompilationUnit> classToCompilationUnit, Set<String> classNames, Map<String, String> classToPackage) {
        List<DependencyEdge> edges = new ArrayList<>();
        for (Map.Entry<String, CompilationUnit> entry : classToCompilationUnit.entrySet()) {
            String sourceClass = entry.getKey();
            String srcPkg = classToPackage.getOrDefault(sourceClass, "");
            CompilationUnit cu = entry.getValue();
            // B2: annotation type references (project classes) + annotation value type refs
            cu.findAll(com.github.javaparser.ast.expr.AnnotationExpr.class).forEach(ann -> {
                try {
                    String annName = ann.getNameAsString();
                    String target = resolveTypeNameToClass(annName, classNames, srcPkg);
                    if (target != null && !target.equals(sourceClass)) {
                        String ctx = "annotation";
                        var parent = ann.getParentNode().orElse(null);
                        if (parent instanceof com.github.javaparser.ast.body.MethodDeclaration) ctx = "annotation-method";
                        else if (parent instanceof com.github.javaparser.ast.body.FieldDeclaration) ctx = "annotation-field";
                        else if (parent instanceof com.github.javaparser.ast.body.ConstructorDeclaration) ctx = "annotation-constructor";
                        else if (parent instanceof com.github.javaparser.ast.body.Parameter) ctx = "annotation-param";
                        else if (parent instanceof com.github.javaparser.ast.body.ClassOrInterfaceDeclaration) ctx = "annotation-type";
                        else if (parent instanceof com.github.javaparser.ast.body.EnumDeclaration) ctx = "annotation-type";
                        edges.add(new DependencyEdge(sourceClass, target, ctx, annName, "annotation", 1));
                    }
                    // values like @Foo(Bar.class)
                    ann.findAll(com.github.javaparser.ast.expr.ClassExpr.class).forEach(ce -> {
                        try {
                            String tname = ce.getType().asString();
                            String t = resolveTypeNameToClass(tname, classNames, srcPkg);
                            if (t != null && !t.equals(sourceClass)) {
                                edges.add(new DependencyEdge(sourceClass, t, "annotation-value-class", annName, "annotation", 1));
                            } else {
                                try {
                                    ResolvedType resolved = ce.getType().resolve();
                                    if (resolved != null && resolved.isReferenceType()) {
                                        String qn = resolved.asReferenceType().getQualifiedName();
                                        if (qn != null && classNames.contains(qn) && !qn.equals(sourceClass)) {
                                            edges.add(new DependencyEdge(sourceClass, qn, "annotation-value-class", annName, "annotation", 1));
                                        }
                                    }
                                } catch (Exception ignored) {
                                }
                            }
                        } catch (Exception ignored) {
                        }
                    });
                    // B2 extra: other ClassOrInterfaceType nodes in annotation values (conservative), skip ClassExpr types
                    ann.findAll(ClassOrInterfaceType.class).forEach(ct -> {
                        try {
                            var pnode = ct.getParentNode().orElse(null);
                            if (pnode instanceof com.github.javaparser.ast.expr.ClassExpr) return;
                            String ht = resolveTypeNameToClass(ct.asString(), classNames, srcPkg);
                            if (ht != null && !ht.equals(sourceClass)) {
                                edges.add(new DependencyEdge(sourceClass, ht, "annotation-value-type", annName, "annotation", 1));
                            }
                            ct.getTypeArguments().ifPresent(args -> {
                                for (com.github.javaparser.ast.type.Type arg : args) {
                                    try {
                                        String at = resolveTypeNameToClass(arg.asString(), classNames, srcPkg);
                                        if (at != null && !at.equals(sourceClass)) {
                                            edges.add(new DependencyEdge(sourceClass, at, "annotation-value-type-generic-arg", annName, "annotation", 1));
                                        }
                                    } catch (Exception ignored) {
                                    }
                                }
                            });
                        } catch (Exception ignored) {
                        }
                    });
                } catch (Exception ignored) {
                }
            });
            cu.findAll(FieldDeclaration.class).forEach(fd -> {
                try {
                    String typeName = fd.getElementType().asString();
                    String target = resolveTypeNameToClass(typeName, classNames, srcPkg);
                    if (target == null) {
                        try {
                            ResolvedType rt = fd.getElementType().resolve();
                            if (rt != null && rt.isReferenceType()) {
                                String qn = rt.asReferenceType().getQualifiedName();
                                if (qn != null && classNames.contains(qn) && !qn.equals(sourceClass)) target = qn;
                            }
                        } catch (Exception ignored) { }
                    }
                    if (target != null && !target.equals(sourceClass)) {
                        String fieldName = fd.getVariables().isEmpty() ? "" : fd.getVariables().get(0).getNameAsString();
                        edges.add(new DependencyEdge(sourceClass, target, "field-type", fieldName, "type_reference", 1));
                    }
                    String fname = fd.getVariables().isEmpty() ? "" : fd.getVariables().get(0).getNameAsString();
                    fd.getElementType().findAll(ClassOrInterfaceType.class).forEach(ct -> {
                        try {
                            String ht = resolveTypeNameToClass(ct.asString(), classNames, srcPkg);
                            if (ht != null && !ht.equals(sourceClass)) {
                                edges.add(new DependencyEdge(sourceClass, ht, "field-type-generic", fname, "type_reference", 1));
                            }
                            ct.getTypeArguments().ifPresent(args -> {
                                for (com.github.javaparser.ast.type.Type arg : args) {
                                    try {
                                        String at = resolveTypeNameToClass(arg.asString(), classNames, srcPkg);
                                        if (at != null && !at.equals(sourceClass)) {
                                            edges.add(new DependencyEdge(sourceClass, at, "field-type-generic-arg", fname, "type_reference", 1));
                                        }
                                    } catch (Exception ignored) {
                                    }
                                }
                            });
                        } catch (Exception ignored) {
                        }
                    });
                } catch (Exception ignored) {
                }
            });
            cu.findAll(ConstructorDeclaration.class).forEach(cd -> {
                try {
                    cd.getParameters().forEach(param -> {
                        try {
                            String typeName = param.getType().asString();
                            String target = resolveTypeNameToClass(typeName, classNames, srcPkg);
                            if (target != null && !sourceClass.equals(target)) {
                                edges.add(new DependencyEdge(sourceClass, target, "param-type", param.getNameAsString(), "type_reference", 1));
                            }
                            param.getType().findAll(ClassOrInterfaceType.class).forEach(ct -> {
                                try {
                                    String ht = resolveTypeNameToClass(ct.asString(), classNames, srcPkg);
                                    if (ht != null && !ht.equals(sourceClass)) {
                                        edges.add(new DependencyEdge(sourceClass, ht, "param-type-generic", param.getNameAsString(), "type_reference", 1));
                                    }
                                    ct.getTypeArguments().ifPresent(args -> {
                                        for (com.github.javaparser.ast.type.Type arg : args) {
                                            try {
                                                String at = resolveTypeNameToClass(arg.asString(), classNames, srcPkg);
                                                if (at != null && !at.equals(sourceClass)) {
                                                    edges.add(new DependencyEdge(sourceClass, at, "param-type-generic-arg", param.getNameAsString(), "type_reference", 1));
                                                }
                                            } catch (Exception ignored) {
                                            }
                                        }
                                    });
                                } catch (Exception ignored) {
                                }
                            });
                        } catch (Exception ignored) {
                        }
                    });
                    cd.getThrownExceptions().forEach(t -> {
                        try {
                            String target = resolveTypeNameToClass(t.asString(), classNames, srcPkg);
                            if (target != null && !sourceClass.equals(target)) {
                                edges.add(new DependencyEdge(sourceClass, target, "throws", cd.getNameAsString(), "type_reference", 1));
                            }
                            t.findAll(ClassOrInterfaceType.class).forEach(ct -> {
                                try {
                                    String ht = resolveTypeNameToClass(ct.asString(), classNames, srcPkg);
                                    if (ht != null && !ht.equals(sourceClass)) {
                                        edges.add(new DependencyEdge(sourceClass, ht, "throws-generic", cd.getNameAsString(), "type_reference", 1));
                                    }
                                    ct.getTypeArguments().ifPresent(args -> {
                                        for (com.github.javaparser.ast.type.Type arg : args) {
                                            try {
                                                String at = resolveTypeNameToClass(arg.asString(), classNames, srcPkg);
                                                if (at != null && !at.equals(sourceClass)) {
                                                    edges.add(new DependencyEdge(sourceClass, at, "throws-generic-arg", cd.getNameAsString(), "type_reference", 1));
                                                }
                                            } catch (Exception ignored) {
                                            }
                                        }
                                    });
                                } catch (Exception ignored) {
                                }
                            });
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
                        String target = resolveTypeNameToClass(typeName, classNames, srcPkg);
                        if (target == null) {
                            try {
                                ResolvedType rt = md.getType().resolve();
                                if (rt != null && rt.isReferenceType()) {
                                    String qn = rt.asReferenceType().getQualifiedName();
                                    if (qn != null && classNames.contains(qn) && !qn.equals(sourceClass)) target = qn;
                                }
                            } catch (Exception ignored) { }
                        }
                        if (target != null && !target.equals(sourceClass)) {
                            edges.add(new DependencyEdge(sourceClass, target, "return-type", md.getNameAsString(), "type_reference", 1));
                        }
                        md.getType().findAll(ClassOrInterfaceType.class).forEach(ct -> {
                            try {
                                String ht = resolveTypeNameToClass(ct.asString(), classNames, srcPkg);
                                if (ht != null && !ht.equals(sourceClass)) {
                                    edges.add(new DependencyEdge(sourceClass, ht, "return-type-generic", md.getNameAsString(), "type_reference", 1));
                                }
                                ct.getTypeArguments().ifPresent(args -> {
                                    for (com.github.javaparser.ast.type.Type arg : args) {
                                        try {
                                            String at = resolveTypeNameToClass(arg.asString(), classNames, srcPkg);
                                            if (at != null && !at.equals(sourceClass)) {
                                                edges.add(new DependencyEdge(sourceClass, at, "return-type-generic-arg", md.getNameAsString(), "type_reference", 1));
                                            }
                                        } catch (Exception ignored) {
                                        }
                                    }
                                });
                            } catch (Exception ignored) {
                            }
                        });
                    }
                    md.getParameters().forEach(param -> {
                        try {
                            param.getType().findAll(ClassOrInterfaceType.class).forEach(ct -> {
                                try {
                                    String ht = resolveTypeNameToClass(ct.asString(), classNames, srcPkg);
                                    if (ht != null && !ht.equals(sourceClass)) {
                                        edges.add(new DependencyEdge(sourceClass, ht, "param-type-generic", md.getNameAsString() + ":" + param.getNameAsString(), "type_reference", 1));
                                    }
                                    ct.getTypeArguments().ifPresent(args -> {
                                        for (com.github.javaparser.ast.type.Type arg : args) {
                                            try {
                                                String at = resolveTypeNameToClass(arg.asString(), classNames, srcPkg);
                                                if (at != null && !at.equals(sourceClass)) {
                                                    edges.add(new DependencyEdge(sourceClass, at, "param-type-generic-arg", md.getNameAsString() + ":" + param.getNameAsString(), "type_reference", 1));
                                                }
                                            } catch (Exception ignored) {
                                            }
                                        }
                                    });
                                } catch (Exception ignored) {
                                }
                            });
                        } catch (Exception ignored) {
                        }
                    });
                    md.getThrownExceptions().forEach(t -> {
                        try {
                            String target = resolveTypeNameToClass(t.asString(), classNames, srcPkg);
                            if (target != null && !sourceClass.equals(target)) {
                                edges.add(new DependencyEdge(sourceClass, target, "throws", md.getNameAsString(), "type_reference", 1));
                            }
                            t.findAll(ClassOrInterfaceType.class).forEach(ct -> {
                                try {
                                    String ht = resolveTypeNameToClass(ct.asString(), classNames, srcPkg);
                                    if (ht != null && !ht.equals(sourceClass)) {
                                        edges.add(new DependencyEdge(sourceClass, ht, "throws-generic", md.getNameAsString(), "type_reference", 1));
                                    }
                                    ct.getTypeArguments().ifPresent(args -> {
                                        for (com.github.javaparser.ast.type.Type arg : args) {
                                            try {
                                                String at = resolveTypeNameToClass(arg.asString(), classNames, srcPkg);
                                                if (at != null && !at.equals(sourceClass)) {
                                                    edges.add(new DependencyEdge(sourceClass, at, "throws-generic-arg", md.getNameAsString(), "type_reference", 1));
                                                }
                                            } catch (Exception ignored) {
                                            }
                                        }
                                    });
                                } catch (Exception ignored) {
                                }
                            });
                        } catch (Exception ignored) {
                        }
                    });
                } catch (Exception ignored) {
                }
            });
            cu.findAll(com.github.javaparser.ast.expr.VariableDeclarationExpr.class).forEach(lv -> {
                try {
                    String typeName = lv.getElementType().asString();
                    String target = resolveTypeNameToClass(typeName, classNames, srcPkg);
                    if (target != null && !target.equals(sourceClass)) {
                        String vname = lv.getVariables().isEmpty() ? "" : lv.getVariables().get(0).getNameAsString();
                        edges.add(new DependencyEdge(sourceClass, target, "local-var-type", vname, "type_reference", 1));
                    }
                    lv.getElementType().findAll(ClassOrInterfaceType.class).forEach(ct -> {
                        try {
                            String ht = resolveTypeNameToClass(ct.asString(), classNames, srcPkg);
                            if (ht != null && !ht.equals(sourceClass)) {
                                String vname = lv.getVariables().isEmpty() ? "" : lv.getVariables().get(0).getNameAsString();
                                edges.add(new DependencyEdge(sourceClass, ht, "local-var-type-generic", vname, "type_reference", 1));
                            }
                            ct.getTypeArguments().ifPresent(args -> {
                                for (com.github.javaparser.ast.type.Type arg : args) {
                                    try {
                                        String at = resolveTypeNameToClass(arg.asString(), classNames, srcPkg);
                                        if (at != null && !at.equals(sourceClass)) {
                                            String vname = lv.getVariables().isEmpty() ? "" : lv.getVariables().get(0).getNameAsString();
                                            edges.add(new DependencyEdge(sourceClass, at, "local-var-type-generic-arg", vname, "type_reference", 1));
                                        }
                                    } catch (Exception ignored) {
                                    }
                                }
                            });
                        } catch (Exception ignored) {
                        }
                    });
                } catch (Exception ignored) {
                }
            });
            try {
                cu.findAll(com.github.javaparser.ast.stmt.ForEachStmt.class).forEach(efs -> {
                    try {
                        var v = efs.getVariable();
                        String vname = v.getVariables().isEmpty() ? "" : v.getVariables().get(0).getNameAsString();
                        String typeName = v.getElementType().asString();
                        String target = resolveTypeNameToClass(typeName, classNames, srcPkg);
                        if (target != null && !target.equals(sourceClass)) {
                            edges.add(new DependencyEdge(sourceClass, target, "local-var-type", vname, "type_reference", 1));
                        }
                        v.getElementType().findAll(ClassOrInterfaceType.class).forEach(ct -> {
                            try {
                                String ht = resolveTypeNameToClass(ct.asString(), classNames, srcPkg);
                                if (ht != null && !ht.equals(sourceClass)) {
                                    edges.add(new DependencyEdge(sourceClass, ht, "local-var-type-generic", vname, "type_reference", 1));
                                }
                                ct.getTypeArguments().ifPresent(args -> {
                                    for (com.github.javaparser.ast.type.Type arg : args) {
                                        try {
                                            String at = resolveTypeNameToClass(arg.asString(), classNames, srcPkg);
                                            if (at != null && !at.equals(sourceClass)) {
                                                edges.add(new DependencyEdge(sourceClass, at, "local-var-type-generic-arg", vname, "type_reference", 1));
                                            }
                                        } catch (Exception ignored) {
                                        }
                                    }
                                });
                            } catch (Exception ignored) {
                            }
                        });
                    } catch (Exception ignored) {
                    }
                });
            } catch (Exception ignored) {
            }
            // Further-3b: try-with-resources (best-effort for VariableDeclarationExpr resources)
            try {
                cu.findAll(com.github.javaparser.ast.stmt.TryStmt.class).forEach(ts -> {
                    try {
                        ts.getResources().forEach(res -> {
                            try {
                                if (res instanceof com.github.javaparser.ast.expr.VariableDeclarationExpr vde) {
                                    String typeName = vde.getElementType().asString();
                                    String target = resolveTypeNameToClass(typeName, classNames, srcPkg);
                                    if (target != null && !target.equals(sourceClass)) {
                                        String vname = vde.getVariables().isEmpty() ? "" : vde.getVariables().get(0).getNameAsString();
                                        edges.add(new DependencyEdge(sourceClass, target, "local-var-type", vname, "type_reference", 1));
                                    }
                                    vde.getElementType().findAll(ClassOrInterfaceType.class).forEach(ct -> {
                                        try {
                                            String ht = resolveTypeNameToClass(ct.asString(), classNames, srcPkg);
                                            if (ht != null && !ht.equals(sourceClass)) {
                                                String vname = vde.getVariables().isEmpty() ? "" : vde.getVariables().get(0).getNameAsString();
                                                edges.add(new DependencyEdge(sourceClass, ht, "local-var-type-generic", vname, "type_reference", 1));
                                            }
                                            ct.getTypeArguments().ifPresent(args -> {
                                                for (com.github.javaparser.ast.type.Type arg : args) {
                                                    try {
                                                        String at = resolveTypeNameToClass(arg.asString(), classNames, srcPkg);
                                                        if (at != null && !at.equals(sourceClass)) {
                                                            String vname = vde.getVariables().isEmpty() ? "" : vde.getVariables().get(0).getNameAsString();
                                                            edges.add(new DependencyEdge(sourceClass, at, "local-var-type-generic-arg", vname, "type_reference", 1));
                                                        }
                                                    } catch (Exception ignored) {
                                                    }
                                                }
                                            });
                                        } catch (Exception ignored) {
                                        }
                                    });
                                }
                            } catch (Exception ignored) {
                            }
                        });
                    } catch (Exception ignored) {
                    }
                });
            } catch (Exception ignored) {
            }
            // B1 + B3: catch clause exception types and generics
            cu.findAll(com.github.javaparser.ast.stmt.CatchClause.class).forEach(cc -> {
                try {
                    var param = cc.getParameter();
                    if (param == null) return;
                    String typeName = param.getType().asString();
                    String target = resolveTypeNameToClass(typeName, classNames, srcPkg);
                    if (target != null && !target.equals(sourceClass)) {
                        edges.add(new DependencyEdge(sourceClass, target, "catch-param", param.getNameAsString(), "type_reference", 1));
                    }
                    param.getType().findAll(ClassOrInterfaceType.class).forEach(ct -> {
                        try {
                            String ht = resolveTypeNameToClass(ct.asString(), classNames, srcPkg);
                            if (ht != null && !ht.equals(sourceClass)) {
                                edges.add(new DependencyEdge(sourceClass, ht, "catch-param-generic", param.getNameAsString(), "type_reference", 1));
                            }
                            ct.getTypeArguments().ifPresent(args -> {
                                for (com.github.javaparser.ast.type.Type arg : args) {
                                    try {
                                        String at = resolveTypeNameToClass(arg.asString(), classNames, srcPkg);
                                        if (at != null && !at.equals(sourceClass)) {
                                            edges.add(new DependencyEdge(sourceClass, at, "catch-param-generic-arg", param.getNameAsString(), "type_reference", 1));
                                        }
                                    } catch (Exception ignored) {
                                    }
                                }
                            });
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
        return resolveTypeNameToClass(typeName, classNames, null);
    }

    private String resolveTypeNameToClass(String typeName, Set<String> classNames, String sourcePackage) {
        if (typeName == null || typeName.isEmpty()) return null;
        String cleaned = typeName.replaceAll("<.*>", "").replace("[]", "").replace("?", "").trim();
        if (cleaned.isEmpty()) return null;
        if (cleaned.equals("var") || cleaned.equals("void") || cleaned.endsWith(".class")) return null;
        String[] primitives = {"byte","short","int","long","float","double","boolean","char","String"};
        for (String prim : primitives) {
            if (cleaned.equals(prim)) return null;
        }
        if (classNames.contains(cleaned)) return cleaned;
        int dot = cleaned.lastIndexOf('.');
        String simple = dot >= 0 && dot + 1 < cleaned.length() ? cleaned.substring(dot + 1) : cleaned;
        if (simple.isEmpty()) return null;
        char c = simple.charAt(0);
        if (!Character.isUpperCase(c)) return null;
        String[] noise = {
            "List","ArrayList","LinkedList","Map","HashMap","LinkedHashMap","TreeMap","Set","HashSet","LinkedHashSet","TreeSet",
            "Collection","Collections","Iterator","Iterable","Stream","Optional","OptionalInt","OptionalLong","OptionalDouble","Arrays","Objects","StringBuilder","StringBuffer",
            "BigDecimal","BigInteger","Date","LocalDate","LocalDateTime","Instant","Duration","Path","Paths","Files","UUID",
            "Exception","RuntimeException","Throwable","Error","Class","Object","Enum",
            "Function","Consumer","Supplier","Predicate","BiFunction","BiConsumer","UnaryOperator","BinaryOperator","Comparator",
            "ResponseEntity","HttpStatus","Page","Pageable","PageRequest","Sort",
            "Logger","Log","Slf4j","LoggerFactory",
            "Override","Deprecated","SuppressWarnings","Target","Retention","Documented","FunctionalInterface","PostConstruct","PreDestroy"
        };
        for (String n : noise) {
            if (simple.equals(n)) return null;
        }
        if (!cleaned.contains(".")) {
            java.util.List<String> candidates = new java.util.ArrayList<>();
            for (String cn : classNames) {
                String cnSimple = cn.substring(cn.lastIndexOf('.') + 1);
                if (simple.equals(cnSimple)) {
                    candidates.add(cn);
                }
            }
            if (candidates.size() == 1) return candidates.get(0);
            if (candidates.size() > 1 && sourcePackage != null && !sourcePackage.isEmpty()) {
                String samePkg = sourcePackage + "." + simple;
                for (String cn : candidates) {
                    if (cn.equals(samePkg)) return cn;
                }
            }
            return null;
        } else {
            for (String cn : classNames) {
                if (cn.endsWith("." + simple) || cn.equals(cleaned)) return cn;
            }
        }
        return null;
    }

    protected void handleAnalyzeFileException(Exception e) {
    }
}
