package com.backendmcp.backend;

import java.util.List;

public record ServiceMethod(
    String serviceClass,
    String methodName,
    String returnType,
    List<String> parameterTypes,
    List<String> calledMethods
) {}
