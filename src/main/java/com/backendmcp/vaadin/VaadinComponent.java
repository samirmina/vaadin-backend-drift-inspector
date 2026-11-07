package com.backendmcp.vaadin;

import java.util.List;

public record VaadinComponent(
    String componentClass,
    String componentType,
    List<String> injectedServices,
    List<String> eventHandlers
) {}
