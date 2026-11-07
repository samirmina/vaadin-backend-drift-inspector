package com.backendmcp.backend;

public record EntityField(
    String entityClass,
    String fieldName,
    String fieldType,
    String getterName,
    String setterName
) {}
