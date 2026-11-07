package com.backendmcp.vaadin;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.util.*;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class UserFlowNode {
    private final String id;
    private final String viewClass;
    private final String routePath;
    private final Map<String, String> navigationComponents = new LinkedHashMap<>();
    private boolean hasProfessionalLayout = false;

    public UserFlowNode(String id, String viewClass, String routePath) {
        this.id = id;
        this.viewClass = viewClass;
        this.routePath = routePath;
    }

    public String getId() { return id; }
    public String getViewClass() { return viewClass; }
    public String getRoutePath() { return routePath; }
    public Map<String, String> getNavigationComponents() { return navigationComponents; }
    public boolean hasProfessionalLayout() { return hasProfessionalLayout; }

    public void addNavigationComponent(String name, String type) {
        navigationComponents.put(name, type);
    }

    public void setHasProfessionalLayout(boolean value) {
        hasProfessionalLayout = value;
    }
}
