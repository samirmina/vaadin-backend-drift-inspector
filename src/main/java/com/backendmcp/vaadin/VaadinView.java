package com.backendmcp.vaadin;

import java.util.List;

public record VaadinView(
    String viewClass,
    String routePath,
    List<String> injectedServices,
    List<String> binderFields,
    List<String> gridFields,
    List<String> componentFields
) {}
