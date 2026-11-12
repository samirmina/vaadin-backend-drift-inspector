package com.backendmcp.dataflow;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.RepositoryMethod;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface RepositoryQueryDeriver {
    List<RepositoryQuery> derive(BackendModel model);
    
    RepositoryQuery deriveFromMethod(RepositoryMethod method, BackendModel model);
    
    String deriveQueryFromMethodName(String methodName, String entityType);
    
    List<String> extractParametersFromMethodName(String methodName);
    
    Map<String, String> extractOrderByFromMethodName(String methodName);
    
    Optional<String> extractProjectionFromReturnType(String returnType);
}