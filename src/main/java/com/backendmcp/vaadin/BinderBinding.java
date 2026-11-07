package com.backendmcp.vaadin;

public record BinderBinding(
    String uiField,
    String beanProperty,
    String bindingType
) {}
