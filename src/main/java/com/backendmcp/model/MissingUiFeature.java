package com.backendmcp.model;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class MissingUiFeature {
    private final String controllerClass;
    private final String methodName;
    private final String endpoint;
    private final String returnType;

    public MissingUiFeature(String controllerClass, String methodName, String endpoint, String returnType) {
        this.controllerClass = controllerClass;
        this.methodName = methodName;
        this.endpoint = endpoint;
        this.returnType = returnType;
    }

    public String getControllerClass() { return controllerClass; }
    public String getMethodName() { return methodName; }
    public String getEndpoint() { return endpoint; }
    public String getReturnType() { return returnType; }
}