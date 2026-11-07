package com.backendmcp.vaadin;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.util.*;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class PageNavigationInfo {
    private final String viewClass;
    private final String routePath;
    private final Map<String, String> navigationComponents = new LinkedHashMap<>();
    private final Map<String, String> interactiveElements = new LinkedHashMap<>();
    private final List<String> navigationActions = new ArrayList<>();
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
    public Map<String, String> getNavigationComponents() { return navigationComponents; }
    public Map<String, String> getInteractiveElements() { return interactiveElements; }
    public List<String> getNavigationActions() { return navigationActions; }
    public List<String> getNavigationSetupCalls() { return navigationSetupCalls; }
    public List<String> getLayoutComponents() { return layoutComponents; }
    public boolean hasProfessionalLayout() { return hasProfessionalLayout; }
    public boolean hasResponsiveLayout() { return hasResponsiveLayout; }
    public boolean hasTheming() { return hasTheming; }

    public void addNavigationComponent(String name, String type) {
        navigationComponents.put(name, type);
    }

    public void addInteractiveElement(String name, String type) {
        interactiveElements.put(name, type);
    }

    public void addNavigationAction(String action) {
        navigationActions.add(action);
    }

    public void addNavigationSetupCall(String call) {
        navigationSetupCalls.add(call);
    }

    public void addLayoutComponent(String component) {
        layoutComponents.add(component);
    }

    public void setHasProfessionalLayout(boolean value) {
        hasProfessionalLayout = value;
    }

    public void setHasResponsiveLayout(boolean value) {
        hasResponsiveLayout = value;
    }

    public void setHasTheming(boolean value) {
        hasTheming = value;
    }
}
