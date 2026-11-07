package com.backendmcp.dataflow;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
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
    private static final Pattern GENERIC_PATTERN = Pattern.compile("<([^<>]+)>");

    public DataFlowAnalyzer(Path backendRoot, Path vaadinRoot) {
        this.backendAnalyzer = new BackendAnalyzer(backendRoot);
        this.vaadinAnalyzer = new VaadinAnalyzer();
    }

    public DataFlowReport analyze(Path backendRoot, Path vaadinRoot) {
        BackendModel backendModel = backendAnalyzer.analyze(backendRoot);
        VaadinModel vaadinModel = vaadinAnalyzer.analyze(vaadinRoot);

        List<DataFlowTrace> traces = new ArrayList<>();
        List<DataFlowIssue> issues = new ArrayList<>();

        // Trace each endpoint
        for (ControllerEndpoint endpoint : backendModel.endpoints()) {
            DataFlowTrace trace = new DataFlowTrace();
            trace.setEndpointPath(endpoint.path());
            trace.setHttpMethod(endpoint.httpMethod());
            trace.setControllerClass(endpoint.controllerClass());
            trace.setControllerMethod(endpoint.methodName());
            trace.setRequestBodyType(endpoint.parameterTypes().stream()
                .filter(p -> p.contains("RequestBody") || p.contains("DTO") || p.contains("Request"))
                .findFirst().orElse(""));

            // Find service called
            String serviceCalled = endpoint.serviceCalled();
            if (!serviceCalled.isEmpty()) {
                trace.setServiceClass(serviceCalled);
                trace.setServiceMethod(findServiceMethod(backendModel.serviceMethods(), serviceCalled, endpoint.methodName()));
            }

            // Find entities involved
            trace.setEntities(findRelatedEntities(endpoint, backendModel));

            // Check for issues
            checkNPlusOne(trace, issues);
            checkMissingTransactional(trace, issues);
            checkLazyLoading(trace, issues);

            traces.add(trace);
        }

        // Check Vaadin views for lazy loading in UI
        for (VaadinView view : vaadinModel.views()) {
            checkViewLazyLoading(view, backendModel, issues);
        }

        return new DataFlowReport(traces, issues);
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
        
        // 1. Extract from service class name (e.g., OrderService -> Order)
        if (endpoint.serviceCalled() != null && !endpoint.serviceCalled().isEmpty()) {
            String svcName = endpoint.serviceCalled().replace("Service", "");
            if (!svcName.isEmpty()) {
                entities.add(svcName);
            }
        }

        // 2. Extract from controller class name (e.g., OrderController -> Order)
        String ctrlName = endpoint.controllerClass().replace("Controller", "");
        if (!ctrlName.isEmpty()) {
            entities.add(ctrlName);
        }

        // 3. Extract from return type generics (e.g., List<OrderDTO> -> Order)
        extractEntitiesFromType(endpoint.returnType(), entities);
        
        // 4. Extract from parameter types
        for (String paramType : endpoint.parameterTypes()) {
            extractEntitiesFromType(paramType, entities);
        }

        // 5. From service methods called
        for (ServiceMethod svc : model.serviceMethods()) {
            if (svc.serviceClass().equals(endpoint.serviceCalled()) || 
                endpoint.serviceCalled().contains(svc.serviceClass())) {
                String methodName = svc.methodName().toLowerCase();
                if (methodName.contains("find") || methodName.contains("get") 
                    || methodName.contains("save") || methodName.contains("create")
                    || methodName.contains("update") || methodName.contains("delete")) {
                    String svcName = svc.serviceClass().replace("Service", "");
                    entities.add(svcName);
                }
            }
        }

        // 6. From entity field names (scan all entities for relationships)
        for (EntityField ef : model.entityFields()) {
            String fieldType = ef.fieldType();
            if (fieldType.contains(ctrlName) || ctrlName.contains(ef.entityClass())) {
                entities.add(ef.entityClass());
            }
        }

        // Clean up: remove DTO/Request suffixes
        return entities.stream()
            .map(e -> e.replace("DTO", "").replace("Request", "").replace("Response", ""))
            .filter(e -> !e.isEmpty())
            .distinct()
            .collect(Collectors.toList());
    }

    private void extractEntitiesFromType(String type, Set<String> entities) {
        if (type == null || type.isEmpty()) return;
        
        // Handle generics: List<OrderDTO>, Set<OrderItem>, etc.
        Matcher m = GENERIC_PATTERN.matcher(type);
        while (m.find()) {
            String generic = m.group(1);
            // Remove DTO/Request/Response suffixes
            String clean = generic.replace("DTO", "").replace("Request", "").replace("Response", "");
            if (!clean.isEmpty()) {
                entities.add(clean);
            }
        }
        
        // Also check the base type
        String baseType = type.replaceAll("<.*>", "");
        if (!baseType.isEmpty() && !baseType.equals("List") && !baseType.equals("Set") 
            && !baseType.equals("Optional") && !baseType.contains(".")) {
            entities.add(baseType.replace("DTO", "").replace("Request", "").replace("Response", ""));
        }
    }

    private void checkNPlusOne(DataFlowTrace trace, List<DataFlowIssue> issues) {
        // N+1 risk: multiple entities accessed in single request without fetch joins
        if (trace.getEntities().size() > 1) {
            issues.add(new DataFlowIssue(
                DataFlowIssueType.N_PLUS_ONE,
                DataFlowSeverity.HIGH,
                trace.getEndpointPath(),
                "N+1 query risk: " + trace.getEntities().size() + " entities accessed in " + trace.getHttpMethod() + " " + trace.getEndpointPath(),
                "Use @EntityGraph or JOIN FETCH to load related entities in single query"
            ));
        }

        // Check for collection access in service
        if (trace.getServiceClass() != null && trace.getServiceClass().contains("List")) {
            issues.add(new DataFlowIssue(
                DataFlowIssueType.N_PLUS_ONE,
                DataFlowSeverity.MEDIUM,
                trace.getEndpointPath(),
                "Potential N+1: service returns collection without fetch strategy",
                "Use @EntityGraph(attributePaths = {...}) on repository method"
            ));
        }
    }

    private void checkMissingTransactional(DataFlowTrace trace, List<DataFlowIssue> issues) {
        // State-changing operations should be @Transactional
        if (trace.getHttpMethod().matches("POST|PUT|DELETE|PATCH")) {
            String methodName = trace.getServiceMethod() != null ? trace.getServiceMethod() : "";
            if (methodName.matches("(?i).*save|create|update|delete|persist|merge.*")) {
                issues.add(new DataFlowIssue(
                    DataFlowIssueType.MISSING_TRANSACTIONAL,
                    DataFlowSeverity.HIGH,
                    trace.getEndpointPath(),
                    "State-changing endpoint " + trace.getHttpMethod() + " " + trace.getEndpointPath() + 
                    " calls service method '" + methodName + "' without verified @Transactional",
                    "Add @Transactional to service method or ensure Spring @Transactional propagation"
                ));
            }
        }

        // Check service methods that modify data
        if (trace.getServiceMethod() != null && trace.getServiceMethod().matches("(?i).*save|create|update|delete|persist|merge.*")) {
            issues.add(new DataFlowIssue(
                DataFlowIssueType.MISSING_TRANSACTIONAL,
                DataFlowSeverity.MEDIUM,
                trace.getServiceClass() != null ? trace.getServiceClass() : "unknown",
                "Service method '" + trace.getServiceMethod() + "' modifies data but @Transactional not verified",
                "Add @Transactional annotation to service method"
            ));
        }
    }

    private void checkLazyLoading(DataFlowTrace trace, List<DataFlowIssue> issues) {
        // Check for lazy loading in controller (accessing lazy collections outside transaction)
        if (trace.getEntities().size() > 0) {
            issues.add(new DataFlowIssue(
                DataFlowIssueType.LAZY_LOADING,
                DataFlowSeverity.MEDIUM,
                trace.getEndpointPath(),
                "Lazy loading risk: " + trace.getEntities().size() + " entities may trigger lazy loading in controller",
                "Ensure @Transactional spans controller method or use DTO projection"
            ));
        }

        // Check for collection fields in entities that could be lazy
        if (trace.getEntities().size() > 0) {
            issues.add(new DataFlowIssue(
                DataFlowIssueType.LAZY_LOADING,
                DataFlowSeverity.LOW,
                trace.getEndpointPath(),
                "Entities may have lazy collections accessed in view layer",
                "Use DTOs with explicit fetch or @EntityGraph for view rendering"
            ));
        }
    }

    private void checkViewLazyLoading(VaadinView view, BackendModel model, List<DataFlowIssue> issues) {
        // Vaadin views with grids/binders may trigger lazy loading
        if (!view.gridFields().isEmpty() || !view.binderFields().isEmpty()) {
            issues.add(new DataFlowIssue(
                DataFlowIssueType.LAZY_LOADING,
                DataFlowSeverity.MEDIUM,
                view.viewClass(),
                "Vaadin view '" + view.viewClass() + "' uses Grid/Binder - may trigger lazy loading in UI",
                "Ensure service returns fully loaded DTOs or use @EntityGraph in service"
            ));
        }
    }

}
