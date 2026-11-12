package com.backendmcp.vaadin;

import java.util.ArrayList;
import java.util.List;

public class PageNavigationInfo {
    private final String viewClass;
    private final String routePath;
    private final List<String> navigationComponents = new ArrayList<>();
    private final List<String> navigationActions = new ArrayList<>();
    private final List<String> interactiveElements = new ArrayList<>();
    private final List<String> navigationSetupCalls = new ArrayList<>();
    private final List<String> layoutComponents = new ArrayList<>();
    private boolean hasProfessionalLayout = false;
    private boolean hasResponsiveLayout = false;
    private boolean hasTheming = false;

    public PageNavigationInfo(String viewClass, String routePath) {
        this.viewClass = viewClass;
        this.routePath = routePath;
    }

    public String getViewClass() { return viewClass; }
    public String getRoutePath() { return routePath; }
    public List<String> getNavigationComponents() { return navigationComponents; }
    public List<String> getNavigationActions() { return navigationActions; }
    public List<String> getInteractiveElements() { return interactiveElements; }
    public List<String> getNavigationSetupCalls() { return navigationSetupCalls; }
    public List<String> getLayoutComponents() { return layoutComponents; }
    public boolean hasProfessionalLayout() { return hasProfessionalLayout; }
    public boolean hasResponsiveLayout() { return hasResponsiveLayout; }
    public boolean hasTheming() { return hasTheming; }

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
