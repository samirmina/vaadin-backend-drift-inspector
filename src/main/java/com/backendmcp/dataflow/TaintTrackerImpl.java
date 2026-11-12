package com.backendmcp.dataflow;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.RepositoryMethod;
import com.backendmcp.backend.ServiceMethod;
import com.github.javaparser.ast.expr.AnnotationExpr;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class TaintTrackerImpl implements TaintTracker {

    private static final Pattern PATH_VARIABLE_PATTERN = Pattern.compile("\\{([^}]+)\\}");
    private static final Pattern SPEL_PATTERN = Pattern.compile("#\\{([^}]+)\\}");
    private static final Pattern REQUEST_PARAM_PATTERN = Pattern.compile("@RequestParam\\s*\\(?\\s*([\"'])([^\"')]+)\\1");

    @Override
    public List<TaintPath> trace(BackendModel model) {
        List<TaintPath> allPaths = new ArrayList<>();
        
        for (ControllerEndpoint endpoint : model.endpoints()) {
            allPaths.addAll(traceFromController(endpoint, model));
        }
        
        for (ServiceMethod serviceMethod : model.serviceMethods()) {
            allPaths.addAll(traceFromService(serviceMethod, model));
        }
        
        // Add SpEL expression sources from repositories
        allPaths.addAll(traceSpelExpressions(model));
        
        // Add native query sinks from repositories
        allPaths.addAll(traceNativeQuerySinks(model));
        
        return allPaths;
    }

    @Override
    public List<TaintPath> traceFromController(ControllerEndpoint endpoint, BackendModel model) {
        List<TaintPath> paths = new ArrayList<>();
        
        List<TaintSource> sources = extractControllerSources(endpoint);
        
        String serviceCalled = endpoint.serviceCalled();
        if (serviceCalled != null && !serviceCalled.isEmpty()) {
            for (ServiceMethod svc : model.serviceMethods()) {
                // Match service by class name (case insensitive) or field name
                String simpleServiceName = svc.serviceClass().substring(svc.serviceClass().lastIndexOf('.') + 1);
                String fieldName = Character.toLowerCase(simpleServiceName.charAt(0)) + simpleServiceName.substring(1);
                if (svc.serviceClass().equals(serviceCalled) || 
                    svc.serviceClass().contains(serviceCalled) ||
                    simpleServiceName.equalsIgnoreCase(serviceCalled) ||
                    fieldName.equals(serviceCalled)) {
                    // Find repository methods - match by repository interface name pattern
                    for (RepositoryMethod repo : model.repositoryMethods()) {
                        // Match if repository interface relates to service
                        String expectedRepoName = simpleServiceName.replace("Service", "Repository");
                        if (repo.repositoryInterface().contains(expectedRepoName) ||
                            repo.repositoryInterface().contains(simpleServiceName) ||
                            svc.calledMethods().stream().anyMatch(repo.methodName()::equals)) {
                            List<TaintSink> sinks = extractRepositorySinks(repo);
                            for (TaintSource source : sources) {
                                for (TaintSink sink : sinks) {
                                    paths.add(buildPath(source, sink, endpoint, svc, repo));
                                }
                            }
                        }
                    }
                }
            }
        }
        
        return paths;
    }

    @Override
    public List<TaintPath> traceFromService(ServiceMethod serviceMethod, BackendModel model) {
        List<TaintPath> paths = new ArrayList<>();
        
        List<TaintSource> sources = extractServiceSources(serviceMethod);
        
        for (String calledMethod : serviceMethod.calledMethods()) {
            for (RepositoryMethod repo : model.repositoryMethods()) {
                if (repo.methodName().equals(calledMethod)) {
                    List<TaintSink> sinks = extractRepositorySinks(repo);
                    for (TaintSource source : sources) {
                        for (TaintSink sink : sinks) {
                            paths.add(new TaintPath(
                                source, sink,
                                List.of(new TaintPath.TaintStep(
                                    serviceMethod.serviceClass(), repo.repositoryInterface(),
                                    serviceMethod.methodName(), "parameters",
                                    "service-to-repository", false
                                )),
                                true, "MEDIUM",
                                "Data flows from " + serviceMethod.serviceClass() + "." + serviceMethod.methodName() + 
                                " to " + repo.repositoryInterface() + "." + repo.methodName()
                            ));
                        }
                    }
                }
            }
        }
        
        return paths;
    }

    @Override
    public Map<String, List<TaintSource>> getSourcesByComponent(BackendModel model) {
        Map<String, List<TaintSource>> map = new HashMap<>();
        
        for (ControllerEndpoint endpoint : model.endpoints()) {
            map.put(endpoint.controllerClass(), extractControllerSources(endpoint));
        }
        
        for (ServiceMethod svc : model.serviceMethods()) {
            map.put(svc.serviceClass(), extractServiceSources(svc));
        }
        
        return map;
    }

    @Override
    public Map<String, List<TaintSink>> getSinksByComponent(BackendModel model) {
        Map<String, List<TaintSink>> map = new HashMap<>();
        
        for (RepositoryMethod repo : model.repositoryMethods()) {
            map.put(repo.repositoryInterface(), extractRepositorySinks(repo));
        }
        
        return map;
    }

    private List<TaintSource> extractControllerSources(ControllerEndpoint endpoint) {
        List<TaintSource> sources = new ArrayList<>();
        
        // Path variables - extract each one separately
        Matcher pathMatcher = PATH_VARIABLE_PATTERN.matcher(endpoint.path());
        while (pathMatcher.find()) {
            String varName = pathMatcher.group(1);
            sources.add(new TaintSource(
                "PathVariable", varName, "String", List.of(varName),
                TaintSource.TaintOrigin.CONTROLLER_PATH_VARIABLE
            ));
        }
        
        // Request parameters and body - parse parameter types for annotations
        for (int i = 0; i < endpoint.parameterTypes().size(); i++) {
            String paramType = endpoint.parameterTypes().get(i);
            String paramName = endpoint.parameterNames().size() > i ? endpoint.parameterNames().get(i) : "param" + i;
            String paramAnnotation = endpoint.parameterAnnotations().size() > i ? endpoint.parameterAnnotations().get(i) : "";
            
            // Check for @RequestBody
            if (paramType.contains("RequestBody") || paramType.contains("DTO") || paramType.contains("Request") || paramAnnotation.contains("RequestBody")) {
                sources.add(new TaintSource(
                    "RequestBody", paramName, paramType, List.of("*"),
                    TaintSource.TaintOrigin.CONTROLLER_REQUEST_BODY
                ));
            }
            // Check for @RequestParam
            else if (paramType.contains("RequestParam") || paramAnnotation.contains("RequestParam")) {
                sources.add(new TaintSource(
                    "RequestParam", paramName, paramType, List.of(paramName),
                    TaintSource.TaintOrigin.CONTROLLER_REQUEST_PARAM
                ));
            }
            // Path variable in parameter
            else if (paramType.contains("PathVariable") || paramAnnotation.contains("PathVariable")) {
                sources.add(new TaintSource(
                    "PathVariable", paramName, paramType, List.of(paramName),
                    TaintSource.TaintOrigin.CONTROLLER_PATH_VARIABLE
                ));
            }
        }
        
        return sources;
    }

    private List<TaintSource> extractServiceSources(ServiceMethod serviceMethod) {
        List<TaintSource> sources = new ArrayList<>();
        
        for (int i = 0; i < serviceMethod.parameterTypes().size(); i++) {
            String paramType = serviceMethod.parameterTypes().get(i);
            String paramName = "param" + i;
            sources.add(new TaintSource(
                "ServiceParameter", paramName, paramType, List.of("*"),
                TaintSource.TaintOrigin.SERVICE_METHOD_PARAMETER
            ));
        }
        
        return sources;
    }

    List<TaintSink> extractRepositorySinks(RepositoryMethod repo) {
        List<TaintSink> sinks = new ArrayList<>();
        
        TaintSink.SinkKind kind = switch (repo.queryType()) {
            case ANNOTATED_QUERY -> repo.isNative() ? TaintSink.SinkKind.NATIVE_QUERY : TaintSink.SinkKind.SQL_FRAGMENT;
            case DERIVED -> TaintSink.SinkKind.JPA_QUERY_METHOD;
            case SPECIFICATION -> TaintSink.SinkKind.REPOSITORY_QUERY_PARAMETER;
            case ENTITY_GRAPH -> TaintSink.SinkKind.ENTITY_GRAPH_ATTRIBUTE;
            case NAMED_QUERY -> TaintSink.SinkKind.REPOSITORY_QUERY_PARAMETER;
            case QUERY_BY_EXAMPLE -> TaintSink.SinkKind.REPOSITORY_QUERY_PARAMETER;
            case DELETE_QUERY -> TaintSink.SinkKind.SQL_FRAGMENT;
            default -> TaintSink.SinkKind.REPOSITORY_QUERY_PARAMETER;
        };
        
        for (int i = 0; i < repo.parameterTypes().size(); i++) {
            String paramType = repo.parameterTypes().get(i);
            String paramName = repo.parameterNames().size() > i ? repo.parameterNames().get(i) : "param" + i;
            
            // Check for SpEL in query value
            List<String> taintedFields = List.of(paramName);
            if (repo.queryValue() != null && !repo.queryValue().isEmpty()) {
                Matcher spelMatcher = SPEL_PATTERN.matcher(repo.queryValue());
                if (spelMatcher.find()) {
                    // Add a SpEL taint source
                    taintedFields = new ArrayList<>(taintedFields);
                    ((ArrayList<String>) taintedFields).add("spel:" + spelMatcher.group(1));
                }
            }
            
            sinks.add(new TaintSink(
                "RepositoryParameter", paramName, paramType, kind,
                taintedFields, repo.methodName(), repo.queryValue()
            ));
        }
        
        return sinks;
    }

    private TaintPath buildPath(TaintSource source, TaintSink sink, ControllerEndpoint endpoint, 
                                ServiceMethod svc, RepositoryMethod repo) {
        List<TaintPath.TaintStep> steps = new ArrayList<>();
        
        steps.add(new TaintPath.TaintStep(
            endpoint.controllerClass(), svc.serviceClass(),
            endpoint.methodName(), "parameters",
            "controller-to-service", false
        ));
        
        steps.add(new TaintPath.TaintStep(
            svc.serviceClass(), repo.repositoryInterface(),
            svc.methodName(), "parameters",
            "service-to-repository", false
        ));
        
        return new TaintPath(
            source, sink, steps, true, "MEDIUM",
            "Data flows from " + endpoint.controllerClass() + "." + endpoint.methodName() + 
            " -> " + svc.serviceClass() + "." + svc.methodName() + 
            " -> " + repo.repositoryInterface() + "." + repo.methodName()
        );
    }

    private List<TaintPath> traceSpelExpressions(BackendModel model) {
        List<TaintPath> paths = new ArrayList<>();
        
        for (RepositoryMethod repo : model.repositoryMethods()) {
            if (repo.queryValue() != null && !repo.queryValue().isEmpty()) {
                Matcher spelMatcher = SPEL_PATTERN.matcher(repo.queryValue());
                while (spelMatcher.find()) {
                    String spelExpression = spelMatcher.group(1);
                    TaintSource spelSource = new TaintSource(
                        "SpEL", spelExpression, "String", List.of(spelExpression),
                        TaintSource.TaintOrigin.SPEL_EXPRESSION
                    );
                    
                    // Create a sink for the repository query - even if no parameters
                    TaintSink.SinkKind kind = repo.isNative() ? TaintSink.SinkKind.NATIVE_QUERY : TaintSink.SinkKind.SQL_FRAGMENT;
                    
                    TaintSink sink = new TaintSink(
                        "RepositoryQuery", repo.methodName(), repo.returnType(), kind,
                        List.of("spel:" + spelExpression), repo.methodName(), repo.queryValue()
                    );
                    
                    paths.add(new TaintPath(
                        spelSource, sink,
                        List.of(new TaintPath.TaintStep(
                            repo.repositoryInterface(), repo.repositoryInterface(),
                            repo.methodName(), "query",
                            "spel-in-query", false
                        )),
                        true, "HIGH",
                        "SpEL expression '" + spelExpression + "' used in repository query " + repo.repositoryInterface() + "." + repo.methodName()
                    ));
                    
                    // Also create paths for each parameter if they exist
                    for (int i = 0; i < repo.parameterTypes().size(); i++) {
                        String paramType = repo.parameterTypes().get(i);
                        String paramName = repo.parameterNames().size() > i ? repo.parameterNames().get(i) : "param" + i;
                        
                        TaintSink paramSink = new TaintSink(
                            "RepositoryParameter", paramName, paramType, kind,
                            List.of(paramName, "spel:" + spelExpression), repo.methodName(), repo.queryValue()
                        );
                        
                        paths.add(new TaintPath(
                            spelSource, paramSink,
                            List.of(new TaintPath.TaintStep(
                                repo.repositoryInterface(), repo.repositoryInterface(),
                                repo.methodName(), paramName,
                                "spel-in-query", false
                            )),
                            true, "HIGH",
                            "SpEL expression '" + spelExpression + "' used in repository query " + repo.repositoryInterface() + "." + repo.methodName()
                        ));
                    }
                }
            }
        }
        
        return paths;
    }

    private List<TaintPath> traceNativeQuerySinks(BackendModel model) {
        List<TaintPath> paths = new ArrayList<>();
        
        for (RepositoryMethod repo : model.repositoryMethods()) {
            if (repo.isNative() && repo.queryType() == RepositoryMethod.QueryType.ANNOTATED_QUERY) {
                // Create a generic source for native query parameters
                TaintSource nativeSource = new TaintSource(
                    "NativeQueryParameter", "native", "String", List.of("*"),
                    TaintSource.TaintOrigin.REPOSITORY_METHOD_PARAMETER
                );
                
                TaintSink.SinkKind kind = TaintSink.SinkKind.NATIVE_QUERY;
                
                // Create a sink for the repository query itself
                TaintSink querySink = new TaintSink(
                    "NativeQuery", repo.methodName(), repo.returnType(), kind,
                    List.of("*"), repo.methodName(), repo.queryValue()
                );
                
                paths.add(new TaintPath(
                    nativeSource, querySink,
                    List.of(new TaintPath.TaintStep(
                        repo.repositoryInterface(), repo.repositoryInterface(),
                        repo.methodName(), "query",
                        "native-query", false
                    )),
                    true, "HIGH",
                    "Native query in " + repo.repositoryInterface() + "." + repo.methodName()
                ));
                
                // Also create sinks for each parameter
                for (int i = 0; i < repo.parameterTypes().size(); i++) {
                    String paramType = repo.parameterTypes().get(i);
                    String paramName = repo.parameterNames().size() > i ? repo.parameterNames().get(i) : "param" + i;
                    
                    TaintSink paramSink = new TaintSink(
                        "RepositoryParameter", paramName, paramType, kind,
                        List.of(paramName), repo.methodName(), repo.queryValue()
                    );
                    
                    paths.add(new TaintPath(
                        nativeSource, paramSink,
                        List.of(new TaintPath.TaintStep(
                            repo.repositoryInterface(), repo.repositoryInterface(),
                            repo.methodName(), paramName,
                            "native-query-param", false
                        )),
                        true, "HIGH",
                        "Native query parameter in " + repo.repositoryInterface() + "." + repo.methodName()
                    ));
                }
            }
        }
        
        return paths;
    }
}