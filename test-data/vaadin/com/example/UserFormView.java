package com.example;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;

@Route("user-form")
public class UserFormView extends VerticalLayout {
    private TextField name = new TextField("Name");
    private TextField email = new TextField("Email");
    private Button save = new Button("Save");
    private Binder<User> binder = new Binder<>(User.class);

    public UserFormView() {
        binder.bindInstanceFields(this);
        add(name, email, save);
    }
}