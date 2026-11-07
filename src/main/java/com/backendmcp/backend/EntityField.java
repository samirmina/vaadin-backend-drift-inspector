package com.backendmcp.backend;

import java.util.List;

public record EntityField(
    String entityClass,
    String fieldName,
    String fieldType,
    String getterName,
    String setterName
) {}
