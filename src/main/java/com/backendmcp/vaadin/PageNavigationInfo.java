package com.backendmcp.vaadin;

import java.util.List;

public record PageNavigationInfo(
    String viewClass,
    String routePath,
    List<String> navigationComponents = new ArrayList<>(),
    List<String> navigationActions = new ArrayList<>(),
    List<String> interactiveElements = new ArrayList<>(),
    List<String> navigationSetupCalls = new ArrayList<>(),
    List<String> layoutComponents = new ArrayList<>(),
    boolean hasProfessionalLayout = false,
    boolean hasResponsiveLayout = false,
    boolean hasTheming = false
) {
    public void addNavigationComponent(String name, String type) {
        navigationComponents.add(name + " (" + type + ")");
    }
    public void addNavigationAction(String action) {
        navigationActions.add(action);
    }
    public void addInteractiveElement(String name, String type) {
        interactiveElements.add(name + " (" + type + ")");
    }
    public void addNavigationSetupCall(String call) {
        navigationSetupCalls.add(call);
    }
    public void addLayoutComponent(String component) {
        layoutComponents.add(component);
    }
    public void setHasProfessionalLayout(boolean value) { hasProfessionalLayout = value; }
    public void setHasResponsiveLayout(boolean value) { hasResponsiveLayout = value; }
    public void setHasTheming(boolean value) { hasTheming = value; }
    public int getTotalInteractiveElements() { return interactiveElements.size(); }
    public int getTotalNavigationComponents() { return navigationComponents.size() + navigationActions.size(); }
    public boolean hasNavigationComponents() { return !navigationComponents.isEmpty() || !navigationActions.isEmpty(); }
}