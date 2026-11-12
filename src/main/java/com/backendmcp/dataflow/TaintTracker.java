package com.backendmcp.dataflow;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.ServiceMethod;
import com.backendmcp.backend.EntityField;
import com.backendmcp.backend.RepositoryMethod;

import java.util.List;
import java.util.Map;

public interface TaintTracker {
    List<TaintPath> trace(BackendModel model);
    
    List<TaintPath> traceFromController(ControllerEndpoint endpoint, BackendModel model);
    
    List<TaintPath> traceFromService(ServiceMethod serviceMethod, BackendModel model);
    
    Map<String, List<TaintSource>> getSourcesByComponent(BackendModel model);
    
    Map<String, List<TaintSink>> getSinksByComponent(BackendModel model);
}