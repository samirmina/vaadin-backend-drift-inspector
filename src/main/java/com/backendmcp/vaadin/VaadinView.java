package com.backendmcp.vaadin;

import java.util.List;

public record VaadinView(
    String viewClass,
    String routePath,
    List<String> injectedServices,
    List<String> binderFields,
    List<String> gridFields,
    List<String> componentFields,
    List<String> securityAnnotations,
    List<String> rolesAllowed,
    boolean anonymousAllowed,
    boolean permitAll
) {
    public VaadinView(String viewClass, String routePath, List<String> injectedServices,
                      List<String> binderFields, List<String> gridFields, List<String> componentFields) {
        this(viewClass, routePath, injectedServices, binderFields, gridFields, componentFields,
             List.of(), List.of(), false, false);
    }
}
