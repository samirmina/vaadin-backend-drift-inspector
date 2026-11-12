package com.backendmcp.backend;

import java.util.List;

public record ControllerEndpoint(
    String controllerClass,
    String methodName,
    String httpMethod,
    String path,
    String returnType,
    List<String> parameterTypes,
    List<String> parameterNames,
    List<String> parameterAnnotations,
    String serviceCalled,
    List<String> methodAnnotations,
    List<String> classAnnotations,
    String preAuthorizeExpression,
    String postAuthorizeExpression,
    List<String> securedRoles,
    List<String> rolesAllowed
) {
    public ControllerEndpoint(String controllerClass, String methodName, String httpMethod,
                              String path, String returnType, List<String> parameterTypes,
                              List<String> parameterNames, List<String> parameterAnnotations,
                              String serviceCalled) {
        this(controllerClass, methodName, httpMethod, path, returnType, parameterTypes,
             parameterNames, parameterAnnotations, serviceCalled, List.of(), List.of(), null, null, List.of(), List.of());
    }

    public ControllerEndpoint(String controllerClass, String methodName, String httpMethod,
                              String path, String returnType, List<String> parameterTypes,
                              List<String> parameterNames, List<String> parameterAnnotations,
                              String serviceCalled, List<String> methodAnnotations, List<String> classAnnotations) {
        this(controllerClass, methodName, httpMethod, path, returnType, parameterTypes,
             parameterNames, parameterAnnotations, serviceCalled, methodAnnotations, classAnnotations, null, null, List.of(), List.of());
    }
}
