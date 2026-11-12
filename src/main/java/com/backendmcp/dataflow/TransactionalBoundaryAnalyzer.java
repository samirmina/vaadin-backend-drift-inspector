package com.backendmcp.dataflow;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.ServiceMethod;
import com.github.javaparser.ast.expr.AnnotationExpr;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface TransactionalBoundaryAnalyzer {
    List<TransactionalBoundary> analyze(BackendModel model);
    
    List<TransactionalBoundary> analyzeControllerEndpoints(List<ControllerEndpoint> endpoints, BackendModel model);
    
    List<TransactionalBoundary> analyzeServiceMethods(List<ServiceMethod> serviceMethods);
    
    TransactionalBoundary analyzeMethod(String className, String methodName, List<AnnotationExpr> annotations);
    
    Map<String, TransactionalBoundary> getBoundaryMap(BackendModel model);
    
    boolean isWithinTransactionalBoundary(String controllerClass, String controllerMethod, String serviceClass, String serviceMethod, BackendModel model);
    
    List<String> findUnprotectedStateChangingOperations(BackendModel model);
}