package com.backendmcp.vaadin;

import java.util.List;
import java.util.Map;

public record VaadinModel(
    List<VaadinView> views,
    List<VaadinComponent> components,
    List<BinderUsage> binders,
    List<GridUsage> grids,
    List<NavigationItem> navigation,
    Map<String, String> viewToRouteMap
) {}
