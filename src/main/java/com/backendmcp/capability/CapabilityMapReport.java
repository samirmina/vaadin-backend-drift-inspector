package com.backendmcp.capability;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.util.List;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class CapabilityMapReport {
    private final List<C4Container> containers;
    private final List<C4Component> components;
    private final List<C4Relationship> relationships;

    public CapabilityMapReport(List<C4Container> containers, List<C4Component> components, List<C4Relationship> relationships) {
        this.containers = containers;
        this.components = components;
        this.relationships = relationships;
    }

    public List<C4Container> containers() { return containers; }
    public List<C4Component> components() { return components; }
    public List<C4Relationship> relationships() { return relationships; }
    
    public int getTotalComponents() { return components.size(); }
    public int getTotalRelationships() { return relationships.size(); }
}
