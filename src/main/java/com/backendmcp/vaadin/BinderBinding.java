package com.backendmcp.vaadin;

import java.util.List;

public record BinderBinding(
    String fieldName,
    String propertyPath,
    String bindingType
) {}
