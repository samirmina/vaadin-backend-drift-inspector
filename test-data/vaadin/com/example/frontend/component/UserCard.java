package com.example.frontend.component;

import com.example.backend.dto.UserDTO;
import com.example.backend.service.UserService;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.binder.Binder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class UserCard extends VerticalLayout {
    
    private final UserService userService;
    private Binder<UserDTO> binder;
    private H3 nameLabel;
    private Span emailLabel;
    private Span roleLabel;
    private Span statusLabel;
    private Button editButton;
    private Button deleteButton;
    private Button viewDetailsButton;
    private Button sendEmailButton;
    
    @Autowired
    public UserCard(UserService userService) {
        this.userService = userService;
        setSpacing(true);
        setPadding(true);
        
        initializeComponents();
        configureBinder();
        configureLayout();
    }
    
    private void initializeComponents() {
        binder = new Binder<>(UserDTO.class);
        nameLabel = new H3();
        emailLabel = new Span();
        roleLabel = new Span();
        statusLabel = new Span();
        editButton = new Button("Edit");
        deleteButton = new Button("Delete");
        viewDetailsButton = new Button("View Details");
        sendEmailButton = new Button("Send Email");
    }
    
    private void configureBinder() {
        binder.forField(nameLabel)
            .bind(user -> user.getFirstName() + " " + user.getLastName(), null);
        binder.forField(emailLabel)
            .bind(UserDTO::getEmail, null);
        binder.forField(roleLabel)
            .bind(UserDTO::getRole, null);
        binder.forField(statusLabel)
            .bind(user -> user.getActive() ? "Active" : "Inactive", null);
    }
    
    private void configureLayout() {
        add(nameLabel, emailLabel, roleLabel, statusLabel);
        add(editButton, deleteButton, viewDetailsButton, sendEmailButton);
    }
    
    public void setUser(UserDTO user) {
        if (user != null) {
            binder.readBean(user);
        }
    }
}
