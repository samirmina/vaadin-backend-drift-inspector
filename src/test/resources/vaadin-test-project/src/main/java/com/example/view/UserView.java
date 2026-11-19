package com.example.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.beans.factory.annotation.Autowired;

@Route(value = "users", layout = MainLayout.class)
@AnonymousAllowed
public class UserView extends VerticalLayout {

    private final UserService userService;
    private final Grid<User> grid = new Grid<>(User.class);
    private final TextField nameFilter = new TextField("Filter by name");
    private final Binder<User> binder = new Binder<>(User.class);

    @Autowired
    public UserView(UserService userService) {
        this.userService = userService;
        setupLayout();
        loadUsers();
    }

    private void setupLayout() {
        add(nameFilter, grid);
        grid.setColumns("id", "name", "email", "status");
        nameFilter.addValueChangeListener(e -> loadUsers());
    }

    private void loadUsers() {
        grid.setItems(userService.getAllUsers());
    }
}