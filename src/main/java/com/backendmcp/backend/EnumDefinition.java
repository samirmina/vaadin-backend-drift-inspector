package com.backendmcp.backend;

import java.util.List;

public record EnumDefinition(
    String enumClass,
    List<String> values
) {}
