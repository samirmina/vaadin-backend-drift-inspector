package com.example.frontend.view;

import com.example.backend.dto.UserDTO;
import com.example.backend.enumeration.UserRole;
import com.example.backend.service.UserService;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.SpringComponent;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.beans.factory.annotation.Autowired;

@Route("users")
@PageTitle("Users")
@SpringComponent
@RolesAllowed("ADMIN")
public class UserListView extends VerticalLayout {
    
    private final UserService userService;
    private Grid<UserDTO> grid;
    private Binder<UserDTO> binder;
    private TextField usernameFilter;
    private TextField emailFilter;
    private Button addUserButton;
    private Button editUserButton;
    private Button deleteUserButton;
    private Button deactivateUserButton;
    private Button activateUserButton;
    private Button exportUsersButton;
    
    @Autowired
    public UserListView(UserService userService) {
        this.userService = userService;
        setSizeFull();
        setPadding(true);
        setSpacing(true);
        
        initializeComponents();
        configureGrid();
        configureBinder();
        configureLayout();
        refreshGrid();
    }
    
    private void initializeComponents() {
        grid = new Grid<>(UserDTO.class, false);
        binder = new Binder<>(UserDTO.class);
        usernameFilter = new TextField("Filter by username");
        emailFilter = new TextField("Filter by email");
        addUserButton = new Button("Add User");
        editUserButton = new Button("Edit User");
        deleteUserButton = new Button("Delete User");
        deactivateUserButton = new Button("Deactivate User");
        activateUserButton = new Button("Activate User");
        exportUsersButton = new Button("Export Users");
    }
    
    private void configureGrid() {
        grid.addColumn(UserDTO::getId).setHeader("ID").setSortable(true);
        grid.addColumn(UserDTO::getUsername).setHeader("Username").setSortable(true);
        grid.addColumn(UserDTO::getEmail).setHeader("Email").setSortable(true);
        grid.addColumn(UserDTO::getFirstName).setHeader("First Name");
        grid.addColumn(UserDTO::getLastName).setHeader("Last Name");
        grid.addColumn(UserDTO::getPhoneNumber).setHeader("Phone");
        grid.addColumn(UserDTO::getRole).setHeader("Role");
        grid.addColumn(UserDTO::getActive).setHeader("Active");
        grid.addColumn(UserDTO::getCreatedAt).setHeader("Created");
        
        grid.addSelectionListener(event -> {
            UserDTO selected = event.getFirstSelectedItem().orElse(null);
            if (selected != null) {
                binder.readBean(selected);
            }
        });
    }
    
    private void configureBinder() {
        binder.forField(usernameFilter)
            .bind(UserDTO::getUsername, null);
        binder.forField(emailFilter)
            .bind(UserDTO::getEmail, null);
    }
    
    private void configureLayout() {
        add(usernameFilter, emailFilter);
        add(addUserButton, editUserButton, deleteUserButton, deactivateUserButton, activateUserButton, exportUsersButton);
        add(grid);
    }
    
    private void refreshGrid() {
        grid.setItems(userService.findAll());
    }
}
