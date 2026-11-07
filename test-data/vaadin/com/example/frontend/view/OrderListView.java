package com.example.frontend.view;

import com.example.backend.dto.OrderDTO;
import com.example.backend.enumeration.OrderStatus;
import com.example.backend.service.OrderService;
import com.example.backend.service.UserService;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.SpringComponent;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.beans.factory.annotation.Autowired;

@Route("orders")
@PageTitle("Orders")
@SpringComponent
@RolesAllowed({"ADMIN", "MANAGER"})
public class OrderListView extends VerticalLayout {
    
    private final OrderService orderService;
    private final UserService userService;
    private Grid<OrderDTO> grid;
    private Binder<OrderDTO> binder;
    private TextField orderNumberFilter;
    private TextField customerFilter;
    private ComboBox<OrderStatus> statusFilter;
    private Button addOrderButton;
    private Button editOrderButton;
    private Button cancelOrderButton;
    private Button updateStatusButton;
    private Button exportOrdersButton;
    
    @Autowired
    public OrderListView(OrderService orderService, UserService userService) {
        this.orderService = orderService;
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
        grid = new Grid<>(OrderDTO.class, false);
        binder = new Binder<>(OrderDTO.class);
        orderNumberFilter = new TextField("Filter by order number");
        customerFilter = new TextField("Filter by customer");
        statusFilter = new ComboBox<>("Filter by status");
        addOrderButton = new Button("Add Order");
        editOrderButton = new Button("Edit Order");
        cancelOrderButton = new Button("Cancel Order");
        updateStatusButton = new Button("Update Status");
        exportOrdersButton = new Button("Export Orders");
    }
    
    private void configureGrid() {
        grid.addColumn(OrderDTO::getId).setHeader("ID").setSortable(true);
        grid.addColumn(OrderDTO::getOrderNumber).setHeader("Order #").setSortable(true);
        grid.addColumn(OrderDTO::getUsername).setHeader("Customer").setSortable(true);
        grid.addColumn(OrderDTO::getStatus).setHeader("Status").setSortable(true);
        grid.addColumn(OrderDTO::getTotalAmount).setHeader("Total").setSortable(true);
        grid.addColumn(OrderDTO::getShippingAddress).setHeader("Shipping Address");
        grid.addColumn(OrderDTO::getCreatedAt).setHeader("Created").setSortable(true);
        
        grid.addSelectionListener(event -> {
            OrderDTO selected = event.getFirstSelectedItem().orElse(null);
            if (selected != null) {
                binder.readBean(selected);
            }
        });
    }
    
    private void configureBinder() {
        binder.forField(orderNumberFilter)
            .bind(OrderDTO::getOrderNumber, null);
        binder.forField(customerFilter)
            .bind(OrderDTO::getUsername, null);
        binder.forField(statusFilter)
            .bind(OrderDTO::getStatus, null);
    }
    
    private void configureLayout() {
        statusFilter.setItems(OrderStatus.values());
        
        add(orderNumberFilter, customerFilter, statusFilter);
        add(addOrderButton, editOrderButton, cancelOrderButton, updateStatusButton, exportOrdersButton);
        add(grid);
    }
    
    private void refreshGrid() {
        grid.setItems(orderService.findAll());
    }
}
