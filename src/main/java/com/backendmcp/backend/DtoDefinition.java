package com.backendmcp.backend;

import java.util.List;

public record DtoDefinition(
    String className,
    List<DtoField> fields
) {}
