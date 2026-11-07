package com.backendmcp.backend;

import java.util.List;

public record ControllerEndpoint(
    String controllerClass,
    String methodName,
    String httpMethod,
    String path,
    String returnType,
    List<String> parameterTypes,
    String serviceCalled
) {}
