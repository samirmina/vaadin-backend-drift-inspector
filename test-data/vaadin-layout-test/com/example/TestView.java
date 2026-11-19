package com.example;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.component.textfield.TextField;

@Route("test-view")
public class TestView extends VerticalLayout {
    private TextField name = new TextField("Name");
    private Button save = new Button("Save");
    private Icon icon = new Icon("lumo:save");

    public TestView() {
        setWidth("400px");
        setHeight("300px");
        add(name, save, icon);
    }
}
