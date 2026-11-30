package com.backendmcp.capability;

import java.util.List;
import java.util.Map;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.stream.Collectors;

public class CapabilityMapReport {
    public static final String SCHEMA_V2 = "2.0";
    private final String schemaVersion;
    private final List<C4Container> containers;
    private final List<C4Component> components;
    private final List<C4Relationship> relationships;

    public CapabilityMapReport(List<C4Container> containers, List<C4Component> components, List<C4Relationship> relationships) {
        this(SCHEMA_V2, containers, components, relationships);
    }

    public CapabilityMapReport(String schemaVersion, List<C4Container> containers, List<C4Component> components, List<C4Relationship> relationships) {
        this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? SCHEMA_V2 : schemaVersion;
        this.containers = containers;
        this.components = components;
        this.relationships = relationships;
    }

    @JsonProperty("schemaVersion")
    public String schemaVersion() { return schemaVersion; }
    public String getSchemaVersion() { return schemaVersion; }
    public List<C4Container> containers() { return containers; }
    public List<C4Component> components() { return components; }
    public List<C4Relationship> relationships() { return relationships; }
    
    public int getTotalComponents() { return components.size(); }
    public int getTotalRelationships() { return relationships.size(); }

    public String toSummary() {
        return "Capability Map (schema " + schemaVersion + "): " + components.size() + " components, " + relationships.size() + " relationships, " + containers.size() + " containers";
    }
}