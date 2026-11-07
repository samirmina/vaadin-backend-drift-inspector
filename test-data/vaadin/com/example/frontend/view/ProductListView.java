package com.example.frontend.view;

import com.example.backend.dto.ProductDTO;
import com.example.backend.service.ProductService;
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

@Route("products")
@PageTitle("Products")
@SpringComponent
@RolesAllowed({"ADMIN", "MANAGER"})
public class ProductListView extends VerticalLayout {
    
    private final ProductService productService;
    private Grid<ProductDTO> grid;
    private Binder<ProductDTO> binder;
    private TextField nameFilter;
    private TextField categoryFilter;
    private Button addProductButton;
    private Button editProductButton;
    private Button deleteProductButton;
    private Button deactivateProductButton;
    private Button activateProductButton;
    private Button adjustStockButton;
    private Button exportProductsButton;
    
    @Autowired
    public ProductListView(ProductService productService) {
        this.productService = productService;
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
        grid = new Grid<>(ProductDTO.class, false);
        binder = new Binder<>(ProductDTO.class);
        nameFilter = new TextField("Filter by name");
        categoryFilter = new TextField("Filter by category");
        addProductButton = new Button("Add Product");
        editProductButton = new Button("Edit Product");
        deleteProductButton = new Button("Delete Product");
        deactivateProductButton = new Button("Deactivate Product");
        activateProductButton = new Button("Activate Product");
        adjustStockButton = new Button("Adjust Stock");
        exportProductsButton = new Button("Export Products");
    }
    
    private void configureGrid() {
        grid.addColumn(ProductDTO::getId).setHeader("ID").setSortable(true);
        grid.addColumn(ProductDTO::getName).setHeader("Name").setSortable(true);
        grid.addColumn(ProductDTO::getDescription).setHeader("Description");
        grid.addColumn(ProductDTO::getPrice).setHeader("Price").setSortable(true);
        grid.addColumn(ProductDTO::getStockQuantity).setHeader("Stock").setSortable(true);
        grid.addColumn(ProductDTO::getCategory).setHeader("Category").setSortable(true);
        grid.addColumn(ProductDTO::getActive).setHeader("Active");
        grid.addColumn(ProductDTO::getCreatedAt).setHeader("Created");
        
        grid.addSelectionListener(event -> {
            ProductDTO selected = event.getFirstSelectedItem().orElse(null);
            if (selected != null) {
                binder.readBean(selected);
            }
        });
    }
    
    private void configureBinder() {
        binder.forField(nameFilter)
            .bind(ProductDTO::getName, null);
        binder.forField(categoryFilter)
            .bind(ProductDTO::getCategory, null);
    }
    
    private void configureLayout() {
        add(nameFilter, categoryFilter);
        add(addProductButton, editProductButton, deleteProductButton, deactivateProductButton, activateProductButton, adjustStockButton, exportProductsButton);
        add(grid);
    }
    
    private void refreshGrid() {
        grid.setItems(productService.findAll());
    }
}
