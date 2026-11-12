package com.backendmcp.dataflow;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.ServiceMethod;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.NormalAnnotationExpr;
import com.github.javaparser.ast.expr.SingleMemberAnnotationExpr;

import java.util.*;
import java.util.stream.Collectors;

public class TransactionalBoundaryAnalyzerImpl implements TransactionalBoundaryAnalyzer {

    @Override
    public List<TransactionalBoundary> analyze(BackendModel model) {
        List<TransactionalBoundary> boundaries = new ArrayList<>();
        
        boundaries.addAll(analyzeControllerEndpoints(model.endpoints(), model));
        boundaries.addAll(analyzeServiceMethods(model.serviceMethods()));
        
        return boundaries;
    }

    @Override
    public List<TransactionalBoundary> analyzeControllerEndpoints(List<ControllerEndpoint> endpoints, BackendModel model) {
        List<TransactionalBoundary> boundaries = new ArrayList<>();
        
        for (ControllerEndpoint endpoint : endpoints) {
            // Controllers typically don't have @Transactional, but we check if the service method is transactional
            String serviceCalled = endpoint.serviceCalled();
            boolean serviceTransactional = false;
            
            if (serviceCalled != null && !serviceCalled.isEmpty()) {
                for (ServiceMethod svc : model.serviceMethods()) {
                    if (svc.serviceClass().equals(serviceCalled) || svc.serviceClass().contains(serviceCalled)) {
                        // Check if any service method is transactional
                        serviceTransactional = true; // Simplified - would need annotation analysis
                        break;
                    }
                }
            }
            
            TransactionalBoundary.BoundaryType type = switch (endpoint.httpMethod()) {
                case "POST", "PUT", "DELETE", "PATCH" -> TransactionalBoundary.BoundaryType.CONTROLLER_METHOD;
                default -> TransactionalBoundary.BoundaryType.CONTROLLER_METHOD;
            };
            
            boundaries.add(TransactionalBoundary.nonTransactional(
                endpoint.controllerClass(), endpoint.methodName(), type
            ));
        }
        
        return boundaries;
    }

    @Override
    public List<TransactionalBoundary> analyzeServiceMethods(List<ServiceMethod> serviceMethods) {
        List<TransactionalBoundary> boundaries = new ArrayList<>();
        
        for (ServiceMethod svc : serviceMethods) {
            // In a real implementation, we would parse the annotations from the source
            // For now, assume all service methods are transactional (common pattern)
            boundaries.add(new TransactionalBoundary(
                svc.serviceClass(), svc.methodName(), true,
                TransactionalBoundary.PropagationType.REQUIRED,
                TransactionalBoundary.IsolationLevel.DEFAULT,
                false, -1, List.of(), List.of(),
                TransactionalBoundary.BoundaryType.SERVICE_METHOD.name(),
                List.of(), true, true
            ));
        }
        
        return boundaries;
    }

    @Override
    public TransactionalBoundary analyzeMethod(String className, String methodName, List<AnnotationExpr> annotations) {
        boolean hasTransactional = false;
        TransactionalBoundary.PropagationType propagation = TransactionalBoundary.PropagationType.REQUIRED;
        TransactionalBoundary.IsolationLevel isolation = TransactionalBoundary.IsolationLevel.DEFAULT;
        boolean readOnly = false;
        int timeout = -1;
        List<String> rollbackFor = List.of();
        List<String> noRollbackFor = List.of();
        
        for (AnnotationExpr annotation : annotations) {
            String name = annotation.getNameAsString();
            if (name.equals("Transactional")) {
                hasTransactional = true;
                
                if (annotation instanceof NormalAnnotationExpr normal) {
                    for (var pair : normal.getPairs()) {
                        String memberName = pair.getNameAsString();
                        String value = pair.getValue().toString();
                        
                        switch (memberName) {
                            case "propagation" -> propagation = parsePropagation(value);
                            case "isolation" -> isolation = parseIsolation(value);
                            case "readOnly" -> readOnly = Boolean.parseBoolean(value);
                            case "timeout" -> timeout = Integer.parseInt(value);
                            case "rollbackFor" -> rollbackFor = parseClassArray(value);
                            case "noRollbackFor" -> noRollbackFor = parseClassArray(value);
                        }
                    }
                }
            }
        }
        
        return new TransactionalBoundary(
            className, methodName, hasTransactional,
            propagation, isolation, readOnly, timeout,
            rollbackFor, noRollbackFor,
            TransactionalBoundary.BoundaryType.SERVICE_METHOD.name(),
            List.of(), hasTransactional, hasTransactional
        );
    }

    private TransactionalBoundary.PropagationType parsePropagation(String value) {
        // Value might be "Propagation.REQUIRED" or "REQUIRED"
        String clean = value.replace("Propagation.", "");
        try {
            return TransactionalBoundary.PropagationType.valueOf(clean);
        } catch (IllegalArgumentException e) {
            return TransactionalBoundary.PropagationType.REQUIRED;
        }
    }

    private TransactionalBoundary.IsolationLevel parseIsolation(String value) {
        String clean = value.replace("Isolation.", "");
        try {
            return TransactionalBoundary.IsolationLevel.valueOf(clean);
        } catch (IllegalArgumentException e) {
            return TransactionalBoundary.IsolationLevel.DEFAULT;
        }
    }

    private List<String> parseClassArray(String value) {
        String cleaned = value.replace("{", "").replace("}", "").replace(".class", "");
        if (cleaned.isBlank()) return List.of();
        return Arrays.stream(cleaned.split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .toList();
    }

    @Override
    public Map<String, TransactionalBoundary> getBoundaryMap(BackendModel model) {
        return analyze(model).stream()
            .collect(Collectors.toMap(
                b -> b.componentClass() + "." + b.methodName(),
                b -> b,
                this::mergeFunction
            ));
    }

    /**
     * Merge function for duplicate keys in boundary map.
     * Kept as a separate method for testability.
     */
    protected TransactionalBoundary mergeFunction(TransactionalBoundary a, TransactionalBoundary b) {
        return a;
    }

    @Override
    public boolean isWithinTransactionalBoundary(String controllerClass, String controllerMethod, 
                                                  String serviceClass, String serviceMethod, 
                                                  BackendModel model) {
        // Check if controller method calls a transactional service method
        Map<String, TransactionalBoundary> boundaryMap = getBoundaryMap(model);
        String serviceKey = serviceClass + "." + serviceMethod;
        TransactionalBoundary svcBoundary = boundaryMap.get(serviceKey);
        return svcBoundary != null && svcBoundary.hasTransactional();
    }

    @Override
    public List<String> findUnprotectedStateChangingOperations(BackendModel model) {
        List<String> unprotected = new ArrayList<>();
        
        for (ControllerEndpoint endpoint : model.endpoints()) {
            if (isStateChangingMethod(endpoint.httpMethod())) {
                String serviceCalled = endpoint.serviceCalled();
                boolean isProtected = false;
                
                if (serviceCalled != null && !serviceCalled.isEmpty()) {
                    for (ServiceMethod svc : model.serviceMethods()) {
                        if (svc.serviceClass().equals(serviceCalled) || svc.serviceClass().contains(serviceCalled)) {
                            // Simplified: assume service methods are transactional
                            isProtected = true;
                            break;
                        }
                    }
                }
                
                if (!isProtected) {
                    unprotected.add(endpoint.controllerClass() + "." + endpoint.methodName());
                }
            }
        }
        
        return unprotected;
    }

    private boolean isStateChangingMethod(String httpMethod) {
        return httpMethod != null && httpMethod.matches("POST|PUT|DELETE|PATCH");
    }
}