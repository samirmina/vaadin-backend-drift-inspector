package com.backendmcp.vaadin;

public record NavigationItem(
    String route,
    String viewClass,
    String parentLayout
) {}
