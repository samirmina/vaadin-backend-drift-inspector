package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class UserFlowReportModelTest {

    @Test
    void userFlowNode_constructor_andGetters() {
        UserFlowNode node = new UserFlowNode("/home", "HomeView");

        assertThat(node.getId()).isEqualTo("/home");
        assertThat(node.getLabel()).isEqualTo("HomeView");
    }

    @Test
    void userFlowEdge_constructor_andGetters() {
        UserFlowEdge edge = new UserFlowEdge("/from", "/to", false);

        assertThat(edge.from()).isEqualTo("/from");
        assertThat(edge.to()).isEqualTo("/to");
        assertThat(edge.isDynamic()).isFalse();
    }

    @Test
    void userFlowEdge_dynamicTrue_returnsTrue() {
        UserFlowEdge edge = new UserFlowEdge("/from", "/to", true);

        assertThat(edge.isDynamic()).isTrue();
    }

    @Test
    void userFlowReport_constructor_andGetters() {
        UserFlowNode node1 = new UserFlowNode("/home", "HomeView");
        UserFlowNode node2 = new UserFlowNode("/about", "AboutView");
        UserFlowEdge edge = new UserFlowEdge("/home", "/about", false);

        UserFlowReport report = new UserFlowReport(List.of(node1, node2), List.of(edge));

        assertThat(report.getNodes()).hasSize(2);
        assertThat(report.getEdges()).hasSize(1);
        assertThat(report.getTotalNodes()).isEqualTo(2);
        assertThat(report.getTotalEdges()).isEqualTo(1);
        assertThat(report.getStaticEdges()).isEqualTo(1);
    }

    @Test
    void userFlowReport_empty_returnsZero() {
        UserFlowReport report = new UserFlowReport(List.of(), List.of());

        assertThat(report.getTotalNodes()).isZero();
        assertThat(report.getTotalEdges()).isZero();
        assertThat(report.getStaticEdges()).isZero();
    }

    @Test
    void userFlowReport_withDynamicEdge_countsStaticCorrectly() {
        UserFlowNode node1 = new UserFlowNode("/home", "HomeView");
        UserFlowNode node2 = new UserFlowNode("/about", "AboutView");
        UserFlowEdge staticEdge = new UserFlowEdge("/home", "/about", false);
        UserFlowEdge dynamicEdge = new UserFlowEdge("/home", "/contact", true);

        UserFlowReport report = new UserFlowReport(List.of(node1, node2), List.of(staticEdge, dynamicEdge));

        assertThat(report.getTotalEdges()).isEqualTo(2);
        assertThat(report.getStaticEdges()).isEqualTo(1);
    }

    @Test
    void toMermaid_emptyReport_returnsHeader() {
        UserFlowReport report = new UserFlowReport(List.of(), List.of());

        String mermaid = report.toMermaid();

        assertThat(mermaid).isEqualTo("flowchart TD\n");
    }

    @Test
    void toMermaid_withNodesAndEdges_generatesDiagram() {
        UserFlowNode node1 = new UserFlowNode("/home", "HomeView");
        UserFlowNode node2 = new UserFlowNode("/about", "AboutView");
        UserFlowEdge edge = new UserFlowEdge("/home", "/about", false);

        UserFlowReport report = new UserFlowReport(List.of(node1, node2), List.of(edge));

        String mermaid = report.toMermaid();

        assertThat(mermaid).contains("flowchart TD");
        assertThat(mermaid).contains("home");
        assertThat(mermaid).contains("about");
        assertThat(mermaid).contains("-->");
    }

    @Test
    void toMermaid_replacesSpecialCharacters() {
        UserFlowNode node1 = new UserFlowNode("/user-profile", "UserProfileView");
        UserFlowNode node2 = new UserFlowNode("/admin-panel", "AdminPanelView");
        UserFlowEdge edge = new UserFlowEdge("/user-profile", "/admin-panel", false);

        UserFlowReport report = new UserFlowReport(List.of(node1, node2), List.of(edge));

        String mermaid = report.toMermaid();

        assertThat(mermaid).contains("user_profile");
        assertThat(mermaid).contains("admin_panel");
    }
}