package com.backendmcp.dataflow;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.RepositoryMethod;
import com.backendmcp.backend.ServiceMethod;
import com.backendmcp.backend.EntityField;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;

import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DataFlowAnalyzer {

    private final BackendAnalyzer backendAnalyzer;
    private final VaadinAnalyzer vaadinAnalyzer;
    private final TaintTracker taintTracker;
    private final SpelResolver spelResolver;
    private final RepositoryQueryDeriver repositoryQueryDeriver;
    private final TransactionalBoundaryAnalyzer transactionalBoundaryAnalyzer;
    private static final Pattern GENERIC_PATTERN = Pattern.compile("<([^<>]+)>");

    private final com.backendmcp.config.DriftInspectorConfig config;

    public DataFlowAnalyzer(Path backendRoot, Path vaadinRoot) {
        this(backendRoot, vaadinRoot, com.backendmcp.config.DriftInspectorConfig.defaults());
    }

    public DataFlowAnalyzer(Path backendRoot, Path vaadinRoot, com.backendmcp.config.DriftInspectorConfig config) {
        this.config = config == null ? com.backendmcp.config.DriftInspectorConfig.defaults() : config;
        this.backendAnalyzer = new BackendAnalyzer(backendRoot);
        this.vaadinAnalyzer = new VaadinAnalyzer();
        this.taintTracker = new TaintTrackerImpl();
        this.spelResolver = new SpelResolverImpl();
        this.repositoryQueryDeriver = new RepositoryQueryDeriverImpl();
        this.transactionalBoundaryAnalyzer = new TransactionalBoundaryAnalyzerImpl();
    }

    public DataFlowReport analyze(Path backendRoot, Path vaadinRoot) {
        BackendModel backendModel = backendAnalyzer.analyze(backendRoot, config);
        VaadinModel vaadinModel = vaadinAnalyzer.analyze(vaadinRoot, config);

        List<DataFlowTrace> traces = new ArrayList<>();
        List<DataFlowIssue> issues = new ArrayList<>();

        // Run new analyses
        List<TaintPath> taintPaths = taintTracker.trace(backendModel);
        List<SpelExpression> spelExpressions = spelResolver.resolve(backendModel);
        List<RepositoryQuery> repositoryQueries = repositoryQueryDeriver.derive(backendModel);
        List<TransactionalBoundary> transactionalBoundaries = transactionalBoundaryAnalyzer.analyze(backendModel);

        // Enhance traces with new analysis data
        for (ControllerEndpoint endpoint : backendModel.endpoints()) {
            DataFlowTrace trace = new DataFlowTrace();
            trace.setEndpointPath(endpoint.path());
            trace.setHttpMethod(endpoint.httpMethod());
            trace.setControllerClass(endpoint.controllerClass());
            trace.setControllerMethod(endpoint.methodName());
            trace.setRequestBodyType(endpoint.parameterTypes().stream()
                .filter(p -> p.contains("RequestBody") || p.contains("DTO") || p.contains("Request"))
                .findFirst().orElse(""));

            String serviceCalled = endpoint.serviceCalled();
            if (!serviceCalled.isEmpty()) {
                trace.setServiceClass(serviceCalled);
                trace.setServiceMethod(findServiceMethod(backendModel.serviceMethods(), serviceCalled, endpoint.methodName()));
            }

            trace.setEntities(findRelatedEntities(endpoint, backendModel));

            checkNPlusOne(trace, issues, repositoryQueries);
            checkMissingTransactional(trace, issues, transactionalBoundaries);
            checkLazyLoading(trace, issues);
            checkTaintTracking(trace, issues, taintPaths);
            checkSpelExpressions(trace, issues, spelExpressions);
            checkRepositoryQueries(trace, issues, repositoryQueries);
            checkTransactionalBoundaries(trace, issues, transactionalBoundaries, backendModel);

            traces.add(trace);
        }

        for (VaadinView view : vaadinModel.views()) {
            checkViewLazyLoading(view, vaadinModel, issues);
        }

        // Add summary issues from new analyses
        addAnalysisSummaries(issues, taintPaths, spelExpressions, repositoryQueries, transactionalBoundaries);

        List<DataFlowIssue> filtered = com.backendmcp.model.FindingFilter.filter(
                issues,
                i -> i.getSeverity() == null ? "INFO" : i.getSeverity().name(),
                DataFlowIssue::getConfidence,
                DataFlowIssue::getRuleId,
                config);
        return new DataFlowReport(traces, filtered);
    }

    private void checkTaintTracking(DataFlowTrace trace, List<DataFlowIssue> issues, List<TaintPath> taintPaths) {
        // Check for taint paths that end in SQL sinks without sanitization
        for (TaintPath path : taintPaths) {
            if (path.sink().kind() == TaintSink.SinkKind.SQL_FRAGMENT || 
                path.sink().kind() == TaintSink.SinkKind.NATIVE_QUERY ||
                path.sink().kind() == TaintSink.SinkKind.JPA_QUERY_METHOD) {
                
                boolean hasSanitization = path.steps().stream().anyMatch(TaintPath.TaintStep::isSanitized);
                if (!hasSanitization) {
                    issues.add(new DataFlowIssue(
                        DataFlowIssueType.TAINT_TRACKING,
                        DataFlowSeverity.HIGH,
                        trace.getEndpointPath(),
                        "Unsanitized data flow from " + path.source().origin() + " to " + path.sink().kind(),
                        "Ensure proper input validation and parameterized queries",
                        "HIGH", "TAINT_UNSANITIZED_FLOW",
                        java.util.List.of("source=" + path.source().origin(), "sink=" + path.sink().kind(), "endpoint=" + trace.getEndpointPath()),
                        java.util.Map.of("source", String.valueOf(path.source().origin()), "sink", String.valueOf(path.sink().kind()))
                    ));
                }
            }
        }
    }

    private void checkSpelExpressions(DataFlowTrace trace, List<DataFlowIssue> issues, List<SpelExpression> spelExpressions) {
        for (SpelExpression spel : spelExpressions) {
            if (!spel.isResolvable()) {
                issues.add(new DataFlowIssue(
                    DataFlowIssueType.SPEL_UNRESOLVABLE,
                    DataFlowSeverity.MEDIUM,
                    spel.location(),
                    "Unresolvable SpEL expression: " + spel.rawExpression() + " - " + spel.resolutionError(),
                    "Verify bean references and type resolution in SpEL expressions",
                    "MEDIUM", "DATAFLOW_SPEL_UNRESOLVABLE",
                    java.util.List.of("type=SPEL_UNRESOLVABLE", "severity=MEDIUM", "location=" + String.valueOf(spel.location())),
                    java.util.Map.of("issueType","SPEL_UNRESOLVABLE","severity","MEDIUM")
                ));
            }
            
            for (SpelExpression.SpelReference ref : spel.references()) {
                if (!ref.isResolvable()) {
                    issues.add(new DataFlowIssue(
                        DataFlowIssueType.SPEL_UNRESOLVABLE,
                        DataFlowSeverity.MEDIUM,
                        spel.location(),
                        "Unresolvable SpEL reference: " + ref.reference() + " (" + ref.kind() + ")",
                        "Ensure referenced beans/types exist and are accessible",
                        "MEDIUM", "DATAFLOW_SPEL_UNRESOLVABLE",
                        java.util.List.of("type=SPEL_UNRESOLVABLE", "severity=MEDIUM", "location=" + String.valueOf(spel.location())),
                        java.util.Map.of("issueType","SPEL_UNRESOLVABLE","severity","MEDIUM")
                    ));
                }
            }
        }
    }

    private void checkRepositoryQueries(DataFlowTrace trace, List<DataFlowIssue> issues, List<RepositoryQuery> queries) {
        for (RepositoryQuery query : queries) {
            if (query.complexity() == RepositoryQuery.QueryComplexity.POTENTIALLY_N_PLUS_ONE) {
                issues.add(new DataFlowIssue(
                    DataFlowIssueType.N_PLUS_ONE,
                    DataFlowSeverity.HIGH,
                    trace.getEndpointPath(),
                    "Repository method '" + query.methodName() + "' may cause N+1 queries",
                    "Use @EntityGraph or JOIN FETCH to load related entities",
                    "HIGH", "DATAFLOW_N_PLUS_ONE",
                    java.util.List.of("type=N_PLUS_ONE", "severity=HIGH", "location=" + String.valueOf(trace.getEndpointPath())),
                    java.util.Map.of("issueType","N_PLUS_ONE","severity","HIGH")
                ));
            }
            
            if (query.isModifying() && !query.parameters().isEmpty()) {
                issues.add(new DataFlowIssue(
                    DataFlowIssueType.MISSING_TRANSACTIONAL,
                    DataFlowSeverity.HIGH,
                    query.repositoryInterface() + "." + query.methodName(),
                    "Modifying query '" + query.methodName() + "' should be executed within @Transactional",
                    "Ensure @Transactional is present on calling service method",
                    "HIGH", "DATAFLOW_MISSING_TRANSACTIONAL",
                    java.util.List.of("type=MISSING_TRANSACTIONAL", "severity=HIGH", "location=" + String.valueOf(query.repositoryInterface() + "." + query.methodName())),
                    java.util.Map.of("issueType","MISSING_TRANSACTIONAL","severity","HIGH")
                ));
            }
        }
    }

    private void checkTransactionalBoundaries(DataFlowTrace trace, List<DataFlowIssue> issues, List<TransactionalBoundary> boundaries, BackendModel backendModel) {
        // Check if controller method is within a transactional boundary
        if (trace.getHttpMethod().matches("POST|PUT|DELETE|PATCH")) {
            String controllerClass = trace.getControllerClass();
            String controllerMethod = trace.getControllerMethod();
            String serviceClass = trace.getServiceClass();
            String serviceMethod = trace.getServiceMethod();
            
            if (serviceClass != null && serviceMethod != null) {
                boolean withinBoundary = transactionalBoundaryAnalyzer.isWithinTransactionalBoundary(
                    controllerClass, controllerMethod, serviceClass, serviceMethod, backendModel);
                
                if (!withinBoundary) {
                    issues.add(new DataFlowIssue(
                        DataFlowIssueType.MISSING_TRANSACTIONAL,
                        DataFlowSeverity.HIGH,
                        trace.getEndpointPath(),
                        "State-changing endpoint " + trace.getHttpMethod() + " " + trace.getEndpointPath() + 
                        " calls service method '" + serviceMethod + "' without verified transactional boundary",
                        "Add @Transactional to service method or ensure Spring @Transactional propagation",
                        "HIGH", "DATAFLOW_MISSING_TRANSACTIONAL",
                        java.util.List.of("type=MISSING_TRANSACTIONAL", "severity=HIGH", "location=" + String.valueOf(trace.getEndpointPath())),
                        java.util.Map.of("issueType","MISSING_TRANSACTIONAL","severity","HIGH")
                    ));
                }
            }
        }
        
        // Check for unprotected state-changing operations
        List<String> unprotected = transactionalBoundaryAnalyzer.findUnprotectedStateChangingOperations(backendModel);
        for (String unprotectedOp : unprotected) {
            issues.add(new DataFlowIssue(
                DataFlowIssueType.MISSING_TRANSACTIONAL,
                DataFlowSeverity.CRITICAL,
                unprotectedOp,
                "State-changing operation without transactional protection",
                "Add @Transactional annotation to service method",
                "HIGH", "DATAFLOW_MISSING_TRANSACTIONAL",
                java.util.List.of("type=MISSING_TRANSACTIONAL", "severity=CRITICAL", "location=" + String.valueOf(unprotectedOp)),
                java.util.Map.of("issueType","MISSING_TRANSACTIONAL","severity","CRITICAL")
            ));
        }
    }

    private void addAnalysisSummaries(List<DataFlowIssue> issues, List<TaintPath> taintPaths, 
                                      List<SpelExpression> spelExpressions, List<RepositoryQuery> queries,
                                      List<TransactionalBoundary> boundaries) {
        long taintCount = taintPaths.size();
        long spelCount = spelExpressions.size();
        long queryCount = queries.size();
        long boundaryCount = boundaries.size();
        
        if (taintCount > 0) {
            issues.add(new DataFlowIssue(
                DataFlowIssueType.TAINT_TRACKING,
                DataFlowSeverity.INFO,
                "Analysis Summary",
                "Found " + taintCount + " taint paths from controller parameters to repository queries",
                "Review taint paths for potential security vulnerabilities",
                "LOW", "DATAFLOW_TAINT_TRACKING",
                java.util.List.of("type=TAINT_TRACKING", "severity=INFO", "location=" + String.valueOf("Analysis Summary")),
                java.util.Map.of("issueType","TAINT_TRACKING","severity","INFO")
            ));
        }
        
        if (spelCount > 0) {
            long unresolvable = spelExpressions.stream().filter(s -> !s.isResolvable()).count();
            DataFlowSeverity sev = unresolvable > 0 ? DataFlowSeverity.MEDIUM : DataFlowSeverity.INFO;
            issues.add(new DataFlowIssue(
                DataFlowIssueType.SPEL_UNRESOLVABLE,
                sev,
                "Analysis Summary",
                "Found " + spelCount + " SpEL expressions (" + unresolvable + " unresolvable)",
                "Verify all SpEL expressions resolve correctly",
                sev == DataFlowSeverity.MEDIUM ? "MEDIUM" : "LOW", "DATAFLOW_SPEL_UNRESOLVABLE",
                java.util.List.of("type=SPEL_UNRESOLVABLE", "severity=" + sev, "location=Analysis Summary", "unresolvable=" + unresolvable),
                java.util.Map.of("issueType","SPEL_UNRESOLVABLE","severity",sev.name())
            ));
        }
        
        if (queryCount > 0) {
            long complex = queries.stream().filter(q -> q.complexity() == RepositoryQuery.QueryComplexity.COMPLEX).count();
            DataFlowSeverity sev = complex > 0 ? DataFlowSeverity.MEDIUM : DataFlowSeverity.INFO;
            issues.add(new DataFlowIssue(
                DataFlowIssueType.REPOSITORY_QUERY_COMPLEXITY,
                sev,
                "Analysis Summary",
                "Analyzed " + queryCount + " repository queries (" + complex + " complex)",
                "Review complex queries for performance optimization",
                sev == DataFlowSeverity.MEDIUM ? "MEDIUM" : "LOW", "DATAFLOW_REPOSITORY_QUERY_COMPLEXITY",
                java.util.List.of("type=REPOSITORY_QUERY_COMPLEXITY", "severity=" + sev, "location=Analysis Summary", "complex=" + complex),
                java.util.Map.of("issueType","REPOSITORY_QUERY_COMPLEXITY","severity",sev.name())
            ));
        }
        
        if (boundaryCount > 0) {
            long transactional = boundaries.stream().filter(TransactionalBoundary::hasTransactional).count();
            issues.add(new DataFlowIssue(
                DataFlowIssueType.TRANSACTIONAL_BOUNDARY,
                DataFlowSeverity.INFO,
                "Analysis Summary",
                "Analyzed " + boundaryCount + " transactional boundaries (" + transactional + " transactional)",
                "Verify transactional boundaries cover all state-changing operations",
                "LOW", "DATAFLOW_TRANSACTIONAL_BOUNDARY",
                java.util.List.of("type=TRANSACTIONAL_BOUNDARY", "severity=INFO", "location=" + String.valueOf("Analysis Summary")),
                java.util.Map.of("issueType","TRANSACTIONAL_BOUNDARY","severity","INFO")
            ));
        }
    }

    private String findServiceMethod(List<ServiceMethod> services, String serviceClass, String controllerMethod) {
        return services.stream()
            .filter(s -> s.serviceClass().equals(serviceClass))
            .map(ServiceMethod::methodName)
            .findFirst()
            .orElse(controllerMethod);
    }

    private List<String> findRelatedEntities(ControllerEndpoint endpoint, BackendModel model) {
        Set<String> entities = new HashSet<>();
        
        if (endpoint.serviceCalled() != null && !endpoint.serviceCalled().isEmpty()) {
            String svcName = endpoint.serviceCalled().replace("Service", "");
            if (!svcName.isEmpty()) entities.add(svcName);
        }
        String ctrlName = endpoint.controllerClass().replace("Controller", "");
        if (!ctrlName.isEmpty()) entities.add(ctrlName);
        extractEntitiesFromType(endpoint.returnType(), entities);
        for (String paramType : endpoint.parameterTypes()) {
            extractEntitiesFromType(paramType, entities);
        }
        
        // Match service methods by checking if serviceCalled field name corresponds to service class
        String serviceCalledLower = endpoint.serviceCalled() != null ? endpoint.serviceCalled().toLowerCase() : "";
        for (ServiceMethod svc : model.serviceMethods()) {
            // Get simple class name from fully qualified name
            String svcSimpleClass = svc.serviceClass();
            int lastDot = svcSimpleClass.lastIndexOf('.');
            if (lastDot >= 0) {
                svcSimpleClass = svcSimpleClass.substring(lastDot + 1);
            }
            String svcClassLower = svcSimpleClass.toLowerCase();
            String svcClassWithoutService = svcClassLower.replace("service", "");
            boolean matches = svcClassLower.equals(serviceCalledLower) 
                || serviceCalledLower.contains(svcClassLower)
                || (svcClassWithoutService.length() > 2 && serviceCalledLower.contains(svcClassWithoutService));
            if (matches) {
                String methodName = svc.methodName().toLowerCase();
                if (methodName.contains("find") || methodName.contains("get") 
                    || methodName.contains("save") || methodName.contains("create")
                    || methodName.contains("update") || methodName.contains("delete")) {
                    String svcName = svcSimpleClass.replace("Service", "");
                    entities.add(svcName);
                }
            }
        }
        for (EntityField ef : model.entityFields()) {
            String fieldType = ef.fieldType();
            if (fieldType.contains(endpoint.controllerClass().replace("Controller", ""))) {
                entities.add(ef.entityClass());
            }
        }
        return entities.stream()
            .map(e -> e.replace("DTO", "").replace("Request", "").replace("Response", ""))
            .filter(e -> !e.isEmpty())
            .distinct()
            .collect(Collectors.toList());
    }

    private void extractEntitiesFromType(String type, Set<String> entities) {
        if (type == null || type.isEmpty()) return;
        Matcher m = GENERIC_PATTERN.matcher(type);
        while (m.find()) {
            String generic = m.group(1);
            String clean = generic.replace("DTO", "").replace("Request", "").replace("Response", "");
            if (!clean.isEmpty()) entities.add(clean);
        }
        String baseType = type.replaceAll("<.*>", "");
        if (!baseType.isEmpty() && !baseType.equals("List") && !baseType.equals("Set") 
            && !baseType.equals("Optional") && !baseType.contains(".")) {
            entities.add(baseType.replace("DTO", "").replace("Request", "").replace("Response", ""));
        }
    }

    private void checkNPlusOne(DataFlowTrace trace, List<DataFlowIssue> issues, List<RepositoryQuery> queries) {
        if (trace.getEntities().size() > 1) {
            issues.add(new DataFlowIssue(
                DataFlowIssueType.N_PLUS_ONE,
                DataFlowSeverity.HIGH,
                trace.getEndpointPath(),
                "N+1 query risk: " + trace.getEntities().size() + " entities accessed in " + trace.getHttpMethod() + " " + trace.getEndpointPath(),
                "Use @EntityGraph or JOIN FETCH to load related entities in single query",
                "HIGH", "DATAFLOW_N_PLUS_ONE",
                java.util.List.of("type=N_PLUS_ONE", "severity=HIGH", "location=" + String.valueOf(trace.getEndpointPath())),
                java.util.Map.of("issueType","N_PLUS_ONE","severity","HIGH")
            ));
        }
        // Check repository queries for N+1 potential
        for (RepositoryQuery query : queries) {
            if (query.complexity() == RepositoryQuery.QueryComplexity.POTENTIALLY_N_PLUS_ONE) {
                issues.add(new DataFlowIssue(
                    DataFlowIssueType.N_PLUS_ONE,
                    DataFlowSeverity.MEDIUM,
                    trace.getEndpointPath(),
                    "Repository method '" + query.methodName() + "' may cause N+1 queries",
                    "Use @EntityGraph or JOIN FETCH to load related entities",
                    "MEDIUM", "DATAFLOW_N_PLUS_ONE",
                    java.util.List.of("type=N_PLUS_ONE", "severity=MEDIUM", "location=" + String.valueOf(trace.getEndpointPath())),
                    java.util.Map.of("issueType","N_PLUS_ONE","severity","MEDIUM")
                ));
            }
        }
    }

    private void checkMissingTransactional(DataFlowTrace trace, List<DataFlowIssue> issues, List<TransactionalBoundary> boundaries) {
        if (trace.getHttpMethod().matches("POST|PUT|DELETE|PATCH")) {
            String methodName = trace.getServiceMethod() != null ? trace.getServiceMethod() : "";
            if (methodName.matches("(?i).*save|create|update|delete|persist|merge.*")) {
                issues.add(new DataFlowIssue(
                    DataFlowIssueType.MISSING_TRANSACTIONAL,
                    DataFlowSeverity.HIGH,
                    trace.getEndpointPath(),
                    "State-changing endpoint " + trace.getHttpMethod() + " " + trace.getEndpointPath() + 
                    " calls service method '" + methodName + "' without verified @Transactional",
                    "Add @Transactional to service method or ensure Spring @Transactional propagation",
                    "HIGH", "DATAFLOW_MISSING_TRANSACTIONAL",
                    java.util.List.of("type=MISSING_TRANSACTIONAL", "severity=HIGH", "location=" + String.valueOf(trace.getEndpointPath())),
                    java.util.Map.of("issueType","MISSING_TRANSACTIONAL","severity","HIGH")
                ));
            }
        }
        if (trace.getServiceMethod() != null && trace.getServiceMethod().matches("(?i).*save|create|update|delete|persist|merge.*")) {
            issues.add(new DataFlowIssue(
                DataFlowIssueType.MISSING_TRANSACTIONAL,
                DataFlowSeverity.MEDIUM,
                trace.getServiceClass() != null ? trace.getServiceClass() : "unknown",
                "Service method '" + trace.getServiceMethod() + "' modifies data but @Transactional not verified",
                "Add @Transactional annotation to service method",
                "MEDIUM", "DATAFLOW_MISSING_TRANSACTIONAL",
                java.util.List.of("type=MISSING_TRANSACTIONAL", "severity=MEDIUM", "location=" + String.valueOf(trace.getServiceClass() != null ? trace.getServiceClass() : "unknown")),
                java.util.Map.of("issueType","MISSING_TRANSACTIONAL","severity","MEDIUM")
            ));
        }
    }

    private void checkLazyLoading(DataFlowTrace trace, List<DataFlowIssue> issues) {
        if (trace.getEntities().size() > 0) {
            issues.add(new DataFlowIssue(
                DataFlowIssueType.LAZY_LOADING,
                DataFlowSeverity.MEDIUM,
                trace.getEndpointPath(),
                "Lazy loading risk: " + trace.getEntities().size() + " entities may trigger lazy loading in controller",
                "Ensure @Transactional spans controller method or use DTO projection",
                "MEDIUM", "DATAFLOW_LAZY_LOADING",
                java.util.List.of("type=LAZY_LOADING", "severity=MEDIUM", "location=" + String.valueOf(trace.getEndpointPath())),
                java.util.Map.of("issueType","LAZY_LOADING","severity","MEDIUM")
            ));
        }
        if (trace.getEntities().size() > 0) {
            issues.add(new DataFlowIssue(
                DataFlowIssueType.LAZY_LOADING,
                DataFlowSeverity.LOW,
                trace.getEndpointPath(),
                "Entities may have lazy collections accessed in view layer",
                "Use DTOs with explicit fetch or @EntityGraph for view rendering",
                "LOW", "DATAFLOW_LAZY_LOADING",
                java.util.List.of("type=LAZY_LOADING", "severity=LOW", "location=" + String.valueOf(trace.getEndpointPath())),
                java.util.Map.of("issueType","LAZY_LOADING","severity","LOW")
            ));
        }
    }

    private void checkViewLazyLoading(VaadinView view, VaadinModel model, List<DataFlowIssue> issues) {
        if (!view.gridFields().isEmpty() || !view.binderFields().isEmpty()) {
            issues.add(new DataFlowIssue(
                DataFlowIssueType.LAZY_LOADING,
                DataFlowSeverity.MEDIUM,
                view.viewClass(),
                "Vaadin view '" + view.viewClass() + "' uses Grid/Binder - may trigger lazy loading in UI",
                "Ensure service returns fully loaded DTOs or use @EntityGraph in service",
                "MEDIUM", "DATAFLOW_LAZY_LOADING",
                java.util.List.of("type=LAZY_LOADING", "severity=MEDIUM", "location=" + String.valueOf(view.viewClass())),
                java.util.Map.of("issueType","LAZY_LOADING","severity","MEDIUM")
            ));
        }
    }
}
