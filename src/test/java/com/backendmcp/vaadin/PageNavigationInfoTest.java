package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PageNavigationInfoTest {

    @Test
    void pageNavigationInfo_constructor_setsFields() {
        PageNavigationInfo info = new PageNavigationInfo("com.example.View", "/view");

        assertThat(info.getViewClass()).isEqualTo("com.example.View");
        assertThat(info.getRoutePath()).isEqualTo("/view");
        assertThat(info.hasProfessionalLayout()).isFalse();
        assertThat(info.hasResponsiveLayout()).isFalse();
        assertThat(info.hasTheming()).isFalse();
        assertThat(info.hasNavigationComponents()).isFalse();
    }

    @Test
    void addNavigationComponent_addsComponent() {
        PageNavigationInfo info = new PageNavigationInfo("View", "/view");
        info.addNavigationComponent("nav", "AppLayout");

        assertThat(info.getNavigationComponents()).hasSize(1);
        assertThat(info.getNavigationComponents().get(0)).isEqualTo("nav (AppLayout)");
    }

    @Test
    void addNavigationAction_addsAction() {
        PageNavigationInfo info = new PageNavigationInfo("View", "/view");
        info.addNavigationAction("addToNavbar");

        assertThat(info.getNavigationActions()).hasSize(1);
        assertThat(info.getNavigationActions().get(0)).isEqualTo("addToNavbar");
    }

    @Test
    void addInteractiveElement_addsElement() {
        PageNavigationInfo info = new PageNavigationInfo("View", "/view");
        info.addInteractiveElement("btn", "Button");

        assertThat(info.getInteractiveElements()).hasSize(1);
        assertThat(info.getInteractiveElements().get(0)).isEqualTo("btn (Button)");
    }

    @Test
    void addNavigationSetupCall_addsCall() {
        PageNavigationInfo info = new PageNavigationInfo("View", "/view");
        info.addNavigationSetupCall("addToNavbar");

        assertThat(info.getNavigationSetupCalls()).hasSize(1);
        assertThat(info.getNavigationSetupCalls().get(0)).isEqualTo("addToNavbar");
    }

    @Test
    void addLayoutComponent_addsComponent() {
        PageNavigationInfo info = new PageNavigationInfo("View", "/view");
        info.addLayoutComponent("Navbar");

        assertThat(info.getLayoutComponents()).hasSize(1);
        assertThat(info.getLayoutComponents().get(0)).isEqualTo("Navbar");
    }

    @Test
    void setHasProfessionalLayout_setsFlag() {
        PageNavigationInfo info = new PageNavigationInfo("View", "/view");
        info.setHasProfessionalLayout(true);

        assertThat(info.hasProfessionalLayout()).isTrue();
    }

    @Test
    void setHasResponsiveLayout_setsFlag() {
        PageNavigationInfo info = new PageNavigationInfo("View", "/view");
        info.setHasResponsiveLayout(true);

        assertThat(info.hasResponsiveLayout()).isTrue();
    }

    @Test
    void setHasTheming_setsFlag() {
        PageNavigationInfo info = new PageNavigationInfo("View", "/view");
        info.setHasTheming(true);

        assertThat(info.hasTheming()).isTrue();
    }

    @Test
    void getTotalInteractiveElements_returnsCount() {
        PageNavigationInfo info = new PageNavigationInfo("View", "/view");
        info.addInteractiveElement("btn1", "Button");
        info.addInteractiveElement("btn2", "Button");

        assertThat(info.getTotalInteractiveElements()).isEqualTo(2);
    }

    @Test
    void getTotalNavigationComponents_returnsCount() {
        PageNavigationInfo info = new PageNavigationInfo("View", "/view");
        info.addNavigationComponent("nav", "AppLayout");
        info.addNavigationAction("addToNavbar");

        assertThat(info.getTotalNavigationComponents()).isEqualTo(2);
    }

    @Test
    void hasNavigationComponents_returnsTrueWhenComponentsExist() {
        PageNavigationInfo info = new PageNavigationInfo("View", "/view");
        info.addNavigationComponent("nav", "AppLayout");

        assertThat(info.hasNavigationComponents()).isTrue();
    }

    @Test
    void hasNavigationComponents_returnsTrueWhenActionsExist() {
        PageNavigationInfo info = new PageNavigationInfo("View", "/view");
        info.addNavigationAction("addToNavbar");

        assertThat(info.hasNavigationComponents()).isTrue();
    }

    @Test
    void hasNavigationComponents_returnsFalseWhenEmpty() {
        PageNavigationInfo info = new PageNavigationInfo("View", "/view");

        assertThat(info.hasNavigationComponents()).isFalse();
    }
}