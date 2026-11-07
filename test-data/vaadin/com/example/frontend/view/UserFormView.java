package com.example.frontend.view;

import com.example.backend.dto.CreateUserRequest;
import com.example.backend.dto.UserDTO;
import com.example.backend.enumeration.UserRole;
import com.example.backend.service.UserService;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.SpringComponent;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.beans.factory.annotation.Autowired;

@Route("users/new")
@PageTitle("New User")
@SpringComponent
@RolesAllowed("ADMIN")
public class UserFormView extends VerticalLayout {
    
    private final UserService userService;
    private Binder<CreateUserRequest> binder;
    private TextField usernameField;
    private TextField emailField;
    private TextField firstNameField;
    private TextField lastNameField;
    private TextField phoneField;
    private TextField nonExistentField;  // ADDED: field that doesn't exist in backend
    private ComboBox<UserRole> roleComboBox;
    private Button saveButton;
    private Button cancelButton;
    private Button deleteButton;
    
    @Autowired
    public UserFormView(UserService userService) {
        this.userService = userService;
        setSizeFull();
        setPadding(true);
        setSpacing(true);
        
        initializeComponents();
        configureBinder();
        configureLayout();
    }
    
    private void initializeComponents() {
        binder = new Binder<>(CreateUserRequest.class);
        usernameField = new TextField("Username");
        emailField = new TextField("Email");
        firstNameField = new TextField("First Name");
        lastNameField = new TextField("Last Name");
        phoneField = new TextField("Phone Number");
        nonExistentField = new TextField("Non Existent Field");  // ADDED
        roleComboBox = new ComboBox<>("Role");
        saveButton = new Button("Save");
        cancelButton = new Button("Cancel");
        deleteButton = new Button("Delete");
    }
    
    private void configureBinder() {
        binder.forField(usernameField)
            .asRequired("Username is required")
            .bind(CreateUserRequest::getUsername, CreateUserRequest::setUsername);
        binder.forField(emailField)
            .asRequired("Email is required")
            .withValidator(email -> email.contains("@"), "Invalid email format")
            .bind(CreateUserRequest::getEmail, CreateUserRequest::setEmail);
        binder.forField(firstNameField)
            .asRequired("First name is required")
            .bind(CreateUserRequest::getFirstName, CreateUserRequest::setFirstName);
        binder.forField(lastNameField)
            .asRequired("Last name is required")
            .bind(CreateUserRequest::getLastName, CreateUserRequest::setLastName);
        binder.forField(phoneField)
            .bind(CreateUserRequest::getPhoneNumber, CreateUserRequest::setPhoneNumber);
        // ADDED: binding for non-existent field
        binder.forField(nonExistentField)
            .bind(CreateUserRequest::getNonExistentField, CreateUserRequest::setNonExistentField);
        binder.forField(roleComboBox)
            .bind(CreateUserRequest::getRole, CreateUserRequest::setRole);
    }
    
    private void configureLayout() {
        FormLayout form = new FormLayout();
        form.add(usernameField, emailField, firstNameField, lastNameField, phoneField, nonExistentField, roleComboBox);
        form.setResponsiveSteps(
            new FormLayout.ResponsiveStep("0", 1),
            new FormLayout.ResponsiveStep("600px", 2)
        );
        
        HorizontalLayout buttons = new HorizontalLayout(saveButton, cancelButton, deleteButton);
        buttons.setSpacing(true);
        
        add(form, buttons);
    }
    
    public void setUser(UserDTO user) {
        CreateUserRequest request = new CreateUserRequest();
        request.setUsername(user.getUsername());
        request.setEmail(user.getEmail());
        request.setFirstName(user.getFirstName());
        request.setLastName(user.getLastName());
        request.setPhoneNumber(user.getPhoneNumber());
        request.setRole(user.getRole());
        binder.readBean(request);
    }
    
    public void clearForm() {
        binder.readBean(new CreateUserRequest());
    }
}
