package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NavigationReportTest {

    @Test
    void navigationReport_emptyList_returnsZero() {
        NavigationReport report = new NavigationReport(List.of());

        assertThat(report.getTotalPages()).isZero();
        assertThat(report.getPagesWithNavigation()).isZero();
        assertThat(report.getPagesWithProfessionalLayout()).isZero();
        assertThat(report.getPagesWithResponsiveLayout()).isZero();
        assertThat(report.getPagesWithTheming()).isZero();
        assertThat(report.getTotalInteractiveElements()).isZero();
        assertThat(report.getTotalNavigationComponents()).isZero();
    }

    @Test
    void navigationReport_withPages_calculatesCorrectly() {
        PageNavigationInfo page1 = new PageNavigationInfo("View1", "/view1");
        page1.addNavigationComponent("nav1", "AppLayout");
        page1.addNavigationAction("addToNavbar");
        page1.setHasProfessionalLayout(true);
        page1.setHasResponsiveLayout(true);
        page1.setHasTheming(true);
        page1.addInteractiveElement("btn", "Button");

        PageNavigationInfo page2 = new PageNavigationInfo("View2", "/view2");
        page2.addNavigationComponent("nav2", "Drawer");
        page2.addNavigationAction("addToDrawer");
        page2.setHasProfessionalLayout(false);
        page2.setHasResponsiveLayout(true);
        page2.setHasTheming(false);
        page2.addInteractiveElement("link", "Anchor");

        NavigationReport report = new NavigationReport(List.of(page1, page2));

        assertThat(report.getTotalPages()).isEqualTo(2);
        assertThat(report.getPagesWithNavigation()).isEqualTo(2);
        assertThat(report.getPagesWithProfessionalLayout()).isEqualTo(1);
        assertThat(report.getPagesWithResponsiveLayout()).isEqualTo(2);
        assertThat(report.getPagesWithTheming()).isEqualTo(1);
        assertThat(report.getTotalInteractiveElements()).isEqualTo(2);
        assertThat(report.getTotalNavigationComponents()).isEqualTo(4); // 2 nav comps + 2 nav actions
    }

    @Test
    void navigationReport_pagesAccessor_returnsList() {
        PageNavigationInfo page = new PageNavigationInfo("View", "/view");
        NavigationReport report = new NavigationReport(List.of(page));

        assertThat(report.pages()).hasSize(1);
        assertThat(report.pages().get(0)).isEqualTo(page);
    }
}