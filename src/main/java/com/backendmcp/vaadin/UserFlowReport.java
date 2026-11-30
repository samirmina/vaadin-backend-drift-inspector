package com.backendmcp.vaadin;

import java.util.List;
import java.util.stream.Collectors;

public class UserFlowReport {
    private final List<UserFlowNode> nodes;
    private final List<UserFlowEdge> edges;
    private final String schemaVersion = "2.0";

    public UserFlowReport(List<UserFlowNode> nodes, List<UserFlowEdge> edges) {
        this.nodes = nodes;
        this.edges = edges;
    }

    public int getTotalNodes() { return nodes.size(); }
    public int getTotalEdges() { return edges.size(); }
    public int getStaticEdges() { return (int) edges.stream().filter(e -> !e.isDynamic()).count(); }
    public List<UserFlowNode> getNodes() { return nodes; }
    public List<UserFlowEdge> getEdges() { return edges; }

    public String toMermaid() {
        if (nodes.isEmpty()) {
            return "flowchart TD\n";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("flowchart TD\n");
        for (UserFlowNode node : nodes) {
            String id = node.getId().replace("/", "_").replace("-", "_");
            sb.append(String.format("    %s[\"%s\"]\n", id, node.getId()));
        }
        for (UserFlowEdge edge : edges) {
            String from = edge.from().replace("/", "_").replace("-", "_");
            String to = edge.to().replace("/", "_").replace("-", "_");
            sb.append(String.format("    %s --> %s\n", from, to));
        }
        return sb.toString();
    }
    public String schemaVersion() { return schemaVersion; }
    public String getSchemaVersion() { return schemaVersion; }

    public String toSummary() {
        return "User Flow Report (schema " + schemaVersion + "): " + nodes.size() + " nodes, " + edges.size() + " edges";
    }
}