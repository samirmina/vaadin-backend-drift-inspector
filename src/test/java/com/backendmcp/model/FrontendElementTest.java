package com.backendmcp.model;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;

class FrontendElementTest {

    @Test
    void shouldCreateFrontendElementWithAllFields() {
        FrontendElement element = new FrontendElement(
                "usernameField", "TextField", "com.example.LoginView",
                "Username input field"
        );

        assertThat(element.name()).isEqualTo("usernameField");
        assertThat(element.type()).isEqualTo("TextField");
        assertThat(element.className()).isEqualTo("com.example.LoginView");
        assertThat(element.description()).isEqualTo("Username input field");
    }

    @Test
    void shouldCreateFrontendElementWithVariousTypes() {
        FrontendElement textField = new FrontendElement("field", "TextField", "View", "Text input");
        FrontendElement button = new FrontendElement("submitBtn", "Button", "View", "Submit button");
        FrontendElement grid = new FrontendElement("dataGrid", "Grid", "View", "Data grid");
        FrontendElement comboBox = new FrontendElement("statusCombo", "ComboBox", "View", "Status selector");

        assertThat(textField.type()).isEqualTo("TextField");
        assertThat(button.type()).isEqualTo("Button");
        assertThat(grid.type()).isEqualTo("Grid");
        assertThat(comboBox.type()).isEqualTo("ComboBox");
    }

    @Test
    void shouldHandleEmptyStrings() {
        FrontendElement element = new FrontendElement("", "", "", "");
        assertThat(element.name()).isEmpty();
        assertThat(element.type()).isEmpty();
        assertThat(element.className()).isEmpty();
        assertThat(element.description()).isEmpty();
    }

    @Test
    void shouldHandleNullValues() {
        FrontendElement element = new FrontendElement(null, null, null, null);
        assertThat(element.name()).isNull();
        assertThat(element.type()).isNull();
        assertThat(element.className()).isNull();
        assertThat(element.description()).isNull();
    }

    @Test
    void shouldSupportRecordEquality() {
        FrontendElement e1 = new FrontendElement("name", "type", "class", "desc");
        FrontendElement e2 = new FrontendElement("name", "type", "class", "desc");
        FrontendElement e3 = new FrontendElement("different", "type", "class", "desc");

        assertThat(e1).isEqualTo(e2);
        assertThat(e1).isNotEqualTo(e3);
    }

    @Test
    void shouldHaveCorrectToString() {
        FrontendElement element = new FrontendElement("field", "TextField", "MyView", "Description");
        String toString = element.toString();

        assertThat(toString).contains("name=field");
        assertThat(toString).contains("type=TextField");
        assertThat(toString).contains("className=MyView");
        assertThat(toString).contains("description=Description");
    }
}