package com.backendmcp.vaadin;

import java.util.List;

public record NavigationItem(
    String route,
    String viewClass,
    String parentLayout
) {}
