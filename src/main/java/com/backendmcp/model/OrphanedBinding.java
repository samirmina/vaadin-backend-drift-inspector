package com.backendmcp.model;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class OrphanedBinding {
    private final String vaadinElement;
    private final String bindingType;
    private final String missingBackendField;
    private final String severity;

    public OrphanedBinding(String vaadinElement, String bindingType, String missingBackendField, String severity) {
        this.vaadinElement = vaadinElement;
        this.bindingType = bindingType;
        this.missingBackendField = missingBackendField;
        this.severity = severity;
    }

    public String getVaadinElement() { return vaadinElement; }
    public String getBindingType() { return bindingType; }
    public String getMissingBackendField() { return missingBackendField; }
    public String getSeverity() { return severity; }
}