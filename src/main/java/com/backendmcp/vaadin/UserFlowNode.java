package com.backendmcp.vaadin;

public class UserFlowNode {
    private final String id;
    private final String label;

    public UserFlowNode(String id, String label) {
        this.id = id;
        this.label = label;
    }

    public String getId() { return id; }
    public String getLabel() { return label; }
}