package com.backendmcp.spring;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.ServiceMethod;
import com.backendmcp.backend.RepositoryMethod;
import com.backendmcp.backend.EntityField;
import com.backendmcp.backend.DtoDefinition;
import com.backendmcp.backend.EnumDefinition;
import com.backendmcp.incremental.AnalysisCache;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.nodeTypes.NodeWithAnnotations;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Analyzes Spring Boot projects for beans, endpoints, and circular dependencies.
 * Extends BackendAnalyzer to reuse JavaParser infrastructure.
 */
public class SpringBeanAnalyzer extends BackendAnalyzer {

    private static final Logger log = LoggerFactory.getLogger(SpringBeanAnalyzer.class);

    private final JavaParser parser;
    private final AnalysisCache cache;

    public SpringBeanAnalyzer(Path projectRoot) {
        super(projectRoot);
        this.parser = new JavaParser();
        this.cache = AnalysisCache.createDefault(projectRoot);
    }

    public SpringBeanAnalyzer(Path projectRoot, AnalysisCache cache) {
        super(projectRoot);
        this.parser = new JavaParser();
        this.cache = cache;
    }

    public SpringBeanAnalysis analyzeSpringBeans(Path projectRoot, boolean includeDependencies, boolean includeCycles) {
        return analyzeSpringBeans(projectRoot, includeDependencies, includeCycles, null, null);
    }

    public SpringBeanAnalysis analyzeSpringBeans(Path projectRoot, boolean includeDependencies, boolean includeCycles, com.backendmcp.config.DriftInspectorConfig config) {
        return analyzeSpringBeans(projectRoot, includeDependencies, includeCycles, null, config);
    }

    public SpringBeanAnalysis analyzeSpringBeans(Path projectRoot, boolean includeDependencies, boolean includeCycles, AnalysisCache externalCache) {
        return analyzeSpringBeans(projectRoot, includeDependencies, includeCycles, externalCache, null);
    }

    public SpringBeanAnalysis analyzeSpringBeans(Path projectRoot, boolean includeDependencies, boolean includeCycles, AnalysisCache externalCache, com.backendmcp.config.DriftInspectorConfig config) {
        AnalysisCache activeCache = externalCache != null ? externalCache : this.cache;
        
        // Compute cache key
        Map<String, String> fileHashes = AnalysisCache.computeProjectHashes(projectRoot, ".java", ".yml", ".yaml", ".xml");
        String cacheKey = AnalysisCache.createCacheKey("spring-bean-analyzer", projectRoot, fileHashes);
        
        // Try cache first
        AnalysisCache activeCacheRef = activeCache;
        SpringBeanAnalysis cached = activeCacheRef.get(cacheKey + "|deps=" + includeDependencies + "|cycles=" + includeCycles, 
            AnalysisCache.computeProjectHashes(projectRoot, ".java", ".yml", ".yaml", ".xml"), SpringBeanAnalysis.class);
        if (cached != null) {
            log.debug("[SpringBeanAnalyzer] Cache hit for {}", projectRoot);
            return cached;
        }

        log.debug("[SpringBeanAnalyzer] Cache miss for {}, analyzing...", projectRoot);
        BackendModel model = analyze(projectRoot);
        
        List<SpringBean> beans = extractSpringBeans(model, projectRoot, includeDependencies);
        List<SpringEndpoint> endpoints = extractSpringEndpoints(model);
        List<List<String>> cycles = includeCycles ? detectCycles(beans) : Collections.emptyList();
        
        SpringBeanAnalysis result = new SpringBeanAnalysis(beans, endpoints, cycles);
        
        // Cache the result
        activeCacheRef.put(cacheKey + "|deps=" + includeDependencies + "|cycles=" + includeCycles, 
            AnalysisCache.computeProjectHashes(projectRoot, ".java", ".yml", ".yaml", ".xml"), result);
        
        return result;
    }

    private List<SpringBean> extractSpringBeans(BackendModel model, Path projectRoot, boolean includeDependencies) {
        List<SpringBean> beans = new ArrayList<>();
        Map<String, List<String>> beanDependencies = new HashMap<>();

        // Extract @Component, @Service, @Repository beans from service methods
        for (ServiceMethod svc : model.serviceMethods()) {
            String beanName = decapitalize(svc.serviceClass());
            String beanType = determineBeanType(svc.serviceClass());
            
            List<String> deps = Collections.emptyList();
            if (includeDependencies) {
                deps = svc.calledMethods().stream()
                    .filter(m -> !m.startsWith("java.") && !m.startsWith("org.springframework"))
                    .distinct()
                    .collect(Collectors.toList());
            }
            
            beans.add(new SpringBean(beanName, svc.serviceClass(), beanType, deps));
            beanDependencies.put(beanName, deps);
        }

        // Extract @Repository beans
        for (RepositoryMethod repo : model.repositoryMethods()) {
            String beanName = decapitalize(repo.repositoryInterface());
            String beanType = "Repository";
            
            List<String> deps = Collections.emptyList();
            if (includeDependencies) {
                deps = List.of(repo.returnType());
            }
            
            beans.add(new SpringBean(beanName, repo.repositoryInterface(), beanType, deps));
            beanDependencies.put(beanName, deps);
        }

        // Extract @Configuration @Bean methods - scan project directly
        extractConfigurationBeans(projectRoot, beans, beanDependencies, includeDependencies);

        // Deduplicate beans by className (merge dependencies)
        beans = deduplicateBeansByClassName(beans);

        // Enhance bean dependencies with constructor injection for @Service classes
        if (includeDependencies) {
            enhanceBeanDependenciesWithConstructorInjection(projectRoot, beans, beanDependencies);
        }

        return beans;
    }

    private List<SpringBean> deduplicateBeansByClassName(List<SpringBean> beans) {
        Map<String, SpringBean> merged = new LinkedHashMap<>();
        for (SpringBean bean : beans) {
            merged.merge(bean.className(), bean, (existing, incoming) -> {
                // Merge dependencies
                List<String> combinedDeps = new ArrayList<>(existing.dependencies());
                for (String dep : incoming.dependencies()) {
                    if (!combinedDeps.contains(dep)) {
                        combinedDeps.add(dep);
                    }
                }
                // Keep the first bean's name and type, but merge dependencies
                return new SpringBean(existing.name(), existing.className(), existing.type(), combinedDeps);
            });
        }
        return new ArrayList<>(merged.values());
    }

    private void enhanceBeanDependenciesWithConstructorInjection(Path projectRoot, List<SpringBean> beans, 
                                                                  Map<String, List<String>> beanDependencies) {
        // Build a map from full class name to bean name for quick lookup
        Map<String, String> classNameToBeanName = new HashMap<>();
        for (SpringBean bean : beans) {
            classNameToBeanName.put(bean.className(), bean.name());
        }
        
        try {
            Files.walk(projectRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        CompilationUnit cu = parser.parse(file).getResult().orElse(null);
                        if (cu == null) return;
                        
                        cu.findAll(ClassOrInterfaceDeclaration.class).forEach(clazz -> {
                            if (hasSpringComponentAnnotation(clazz)) {
                                String className = clazz.getFullyQualifiedName().orElse(clazz.getNameAsString());
                                
                                SpringBean existingBean = beans.stream()
                                    .filter(b -> b.className().equals(className))
                                    .findFirst()
                                    .orElse(null);
                                
                                if (existingBean != null) {
                                    List<String> constructorDeps = extractConstructorDependencies(clazz);
                                    if (!constructorDeps.isEmpty()) {
                                        // Convert full class names to bean names
                                        List<String> beanNameDeps = constructorDeps.stream()
                                            .map(dep -> classNameToBeanName.getOrDefault(dep, decapitalize(dep.substring(dep.lastIndexOf('.') + 1))))
                                            .collect(Collectors.toList());
                                        
                                        List<String> combinedDeps = new ArrayList<>(existingBean.dependencies());
                                        for (String dep : beanNameDeps) {
                                            if (!combinedDeps.contains(dep)) {
                                                combinedDeps.add(dep);
                                            }
                                        }
                                        beans.remove(existingBean);
                                        beans.add(new SpringBean(
                                            existingBean.name(),
                                            existingBean.className(),
                                            existingBean.type(),
                                            combinedDeps
                                        ));
                                    }
                                }
                            }
                        });
                    } catch (Exception e) {
                        // Skip parse errors
                    }
                });
        } catch (IOException e) {
            // Skip walk errors
        }
    }

    private boolean hasSpringComponentAnnotation(ClassOrInterfaceDeclaration clazz) {
        return clazz.getAnnotations().stream()
            .anyMatch(a -> a.getNameAsString().matches("Service|Component|Repository|Controller|RestController"));
    }

    private List<String> extractConstructorDependencies(ClassOrInterfaceDeclaration clazz) {
        List<String> deps = new ArrayList<>();
        for (com.github.javaparser.ast.body.ConstructorDeclaration ctor : clazz.getConstructors()) {
            for (com.github.javaparser.ast.body.Parameter param : ctor.getParameters()) {
                String paramType = param.getType().toString();
                // Filter out primitives and common non-bean types
                if (!isPrimitiveOrCommonType(paramType)) {
                    deps.add(paramType);
                }
            }
        }
        return deps.stream().distinct().collect(Collectors.toList());
    }

    private boolean isPrimitiveOrCommonType(String type) {
        String simpleType = type.replaceAll("\\[.*\\]", "").replaceAll("<.*>", "");
        return simpleType.matches("^(int|long|double|float|boolean|char|byte|short|String|Integer|Long|Double|Float|Boolean|Character|Byte|Short|List|Set|Map|Collection|Optional|Stream)$");
    }

    private void extractConfigurationBeans(Path projectRoot, List<SpringBean> beans, 
                                           Map<String, List<String>> beanDependencies, 
                                           boolean includeDependencies) {
        try {
            Files.walk(projectRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        CompilationUnit cu = parser.parse(file).getResult().orElse(null);
                        if (cu == null) return;
                        
                        cu.findAll(ClassOrInterfaceDeclaration.class).forEach(clazz -> {
                            if (hasAnnotation(clazz, "Configuration")) {
                                String className = clazz.getFullyQualifiedName().orElse(clazz.getNameAsString());
                                
                                clazz.getMethods().forEach(method -> {
                                    if (hasAnnotation(method, "Bean")) {
                                        String beanName = method.getNameAsString();
                                        String beanType = "Configuration Bean";
                                        
                                        List<String> deps = Collections.emptyList();
                                        if (includeDependencies) {
                                            deps = extractMethodDependencies(method);
                                        }
                                        
                                        beans.add(new SpringBean(beanName, className + "." + method.getNameAsString(), beanType, deps));
                                        // beanDependencies not used for config beans currently
                                    }
                                });
                            }
                        });
                    } catch (Exception e) {
                        // Skip parse errors
                    }
                });
        } catch (IOException e) {
            // Skip walk errors
        }
    }

    private List<SpringEndpoint> extractSpringEndpoints(BackendModel model) {
        return model.endpoints().stream()
            .map(ep -> new SpringEndpoint(
                ep.controllerClass(),
                ep.methodName(),
                ep.httpMethod(),
                ep.path(),
                ep.returnType(),
                ep.parameterTypes(),
                ep.parameterNames(),
                ep.parameterAnnotations(),
                ep.serviceCalled()
            ))
            .collect(Collectors.toList());
    }

    private List<List<String>> detectCycles(List<SpringBean> beans) {
        Map<String, List<String>> graph = new HashMap<>();
        Map<String, SpringBean> beanMap = new HashMap<>();
        
        for (SpringBean bean : beans) {
            beanMap.put(bean.name(), bean);
            graph.put(bean.name(), bean.dependencies());
        }

        List<List<String>> cycles = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        Set<String> recStack = new HashSet<>();
        Map<String, String> parent = new HashMap<>();

        for (String beanName : graph.keySet()) {
            if (!visited.contains(beanName)) {
                dfsCycleDetection(beanName, graph, visited, recStack, parent, cycles, beanMap);
            }
        }

        return cycles;
    }

    private void dfsCycleDetection(String node, Map<String, List<String>> graph, 
                                    Set<String> visited, Set<String> recStack,
                                    Map<String, String> parent, List<List<String>> cycles,
                                    Map<String, SpringBean> beanMap) {
        visited.add(node);
        recStack.add(node);

        for (String neighbor : graph.getOrDefault(node, Collections.emptyList())) {
            if (!beanMap.containsKey(neighbor)) continue;
            
            if (!visited.contains(neighbor)) {
                parent.put(neighbor, node);
                dfsCycleDetection(neighbor, graph, visited, recStack, parent, cycles, beanMap);
            } else if (recStack.contains(neighbor)) {
                // Found a cycle
                List<String> cycle = new ArrayList<>();
                String current = node;
                cycle.add(neighbor);
                while (!current.equals(neighbor)) {
                    cycle.add(current);
                    current = parent.get(current);
                }
                cycle.add(neighbor);
                Collections.reverse(cycle);
                cycles.add(cycle);
            }
        }

        recStack.remove(node);
    }

    private List<String> extractMethodDependencies(MethodDeclaration method) {
        List<String> deps = new ArrayList<>();
        if (method.getBody().isPresent()) {
            method.getBody().get().findAll(MethodCallExpr.class).forEach(call -> {
                if (call.getScope().isPresent()) {
                    String scope = call.getScope().get().toString();
                    if (!scope.startsWith("java.") && !scope.startsWith("org.springframework")) {
                        deps.add(scope);
                    }
                }
            });
        }
        return deps.stream().distinct().collect(Collectors.toList());
    }

    private boolean hasAnnotation(NodeWithAnnotations<?> node, String annotationName) {
        return node.getAnnotations().stream()
            .anyMatch(a -> a.getNameAsString().equals(annotationName));
    }

    private String determineBeanType(String className) {
        String simpleName = className.substring(className.lastIndexOf('.') + 1);
        if (simpleName.endsWith("Service")) return "Service";
        if (simpleName.endsWith("Repository")) return "Repository";
        if (simpleName.endsWith("Component")) return "Component";
        if (simpleName.endsWith("Controller")) return "Controller";
        if (simpleName.contains("Config")) return "Configuration";
        return "Component";
    }

    private String decapitalize(String className) {
        String simpleName = className.substring(className.lastIndexOf('.') + 1);
        if (simpleName.length() == 0) return simpleName;
        return Character.toLowerCase(simpleName.charAt(0)) + simpleName.substring(1);
    }

    public record SpringBean(
        String name,
        String className,
        String type,
        List<String> dependencies
    ) implements java.io.Serializable {}

    public record SpringEndpoint(
        String controllerClass,
        String methodName,
        String httpMethod,
        String path,
        String returnType,
        List<String> paramTypes,
        List<String> paramNames,
        List<String> paramAnnotations,
        String serviceCalled
    ) implements java.io.Serializable {}

    public record SpringBeanAnalysis(
        List<SpringBean> beans,
        List<SpringEndpoint> endpoints,
        List<List<String>> cycles
    ) implements java.io.Serializable {}
}