package com.backendmcp.vaadin;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.util.List;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class UserFlowReport {
    private final List<UserFlowNode> nodes;
    private final List<UserFlowEdge> edges;

    public UserFlowReport(List<UserFlowNode> nodes, List<UserFlowEdge> edges) {
        this.nodes = nodes;
        this.edges = edges;
    }

    public List<UserFlowNode> getNodes() {
        return nodes;
    }

    public List<UserFlowEdge> getEdges() {
        return edges;
    }

    public int getTotalNodes() {
        return nodes.size();
    }

    public int getTotalEdges() {
        return edges.size();
    }

    public int getStaticEdges() {
        return (int) edges.stream().filter(e -> "static".equals(e.type())).count();
    }

    public int getDynamicEdges() {
        return (int) edges.stream().filter(e -> "dynamic".equals(e.type())).count();
    }

    public int getLayoutEdges() {
        return (int) edges.stream().filter(e -> "layout".equals(e.type())).count();
    }

    public String toMermaid() {
        if (nodes.isEmpty()) {
            return "flowchart TD\n";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("flowchart TD\n");
        
        // Add nodes
        for (UserFlowNode node : nodes) {
            String id = sanitizeId(node.getId());
            String label = node.getRoutePath().isEmpty() ? node.getViewClass() : node.getRoutePath();
            if (node.hasProfessionalLayout()) {
                sb.append(String.format("    %s[\"%s\"]:::professional\n", id, escapeLabel(label)));
            } else {
                sb.append(String.format("    %s[\"%s\"]\n", id, escapeLabel(label)));
            }
        }
        
        // Add edges
        for (UserFlowEdge edge : edges) {
            String from = sanitizeId(edge.from());
            String to = sanitizeId(edge.to());
            String label = edge.label().isEmpty() ? "" : "|" + escapeLabel(edge.label()) + "|";
            String style = getEdgeStyle(edge.type());
            sb.append(String.format("    %s -->%s %s %s\n", from, style, label, to));
        }
        
        // Add styling
        sb.append("\n    classDef professional fill:#e1f5fe,stroke:#01579b,stroke-width:2px;\n");
        sb.append("    classDef static stroke:#2e7d32,stroke-width:2px;\n");
        sb.append("    classDef dynamic stroke:#c62828,stroke-width:2px,stroke-dasharray: 5 5;\n");
        sb.append("    classDef layout stroke:#6a1b9a,stroke-width:2px;\n");
        
        return sb.toString();
    }

    private String sanitizeId(String id) {
        return id.replace("/", "_").replace("-", "_").replace(".", "_").replace("{", "").replace("}", "");
    }

    private String escapeLabel(String label) {
        return label.replace("\"", "'").replace("\n", " ");
    }

    private String getEdgeStyle(String type) {
        return switch (type) {
            case "static" -> ":::static";
            case "dynamic" -> ":::dynamic";
            case "layout" -> ":::layout";
            default -> "";
        };
    }
}
