package com.backendmcp.dataflow;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.RepositoryMethod;

import java.util.List;
import java.util.Map;

public interface SpelResolver {
    List<SpelExpression> resolve(BackendModel model);
    
    List<SpelExpression> resolveInRepositoryQueries(List<RepositoryMethod> repositoryMethods);
    
    List<SpelExpression> resolveInAnnotations(BackendModel model);
    
    SpelExpression.SpelReference resolveReference(String reference, Map<String, String> context);
    
    boolean isResolvable(SpelExpression expression);
}