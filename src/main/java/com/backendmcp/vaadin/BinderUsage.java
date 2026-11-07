package com.backendmcp.vaadin;

import java.util.List;

public record BinderUsage(
    String viewClass,
    String binderFieldName,
    String beanType,
    List<BinderBinding> bindings
) {}
