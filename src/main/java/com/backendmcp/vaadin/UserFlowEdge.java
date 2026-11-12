package com.backendmcp.vaadin;

public class UserFlowEdge {
    private final String from;
    private final String to;
    private final boolean dynamic;

    public UserFlowEdge(String from, String to, boolean dynamic) {
        this.from = from;
        this.to = to;
        this.dynamic = dynamic;
    }

    public String from() { return from; }
    public String to() { return to; }
    public boolean isDynamic() { return dynamic; }
}