package com.example.frontend.view;

import com.example.backend.dto.CreateProductRequest;
import com.example.backend.dto.ProductDTO;
import com.example.backend.service.ProductService;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.binder.Binder;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.spring.annotation.SpringComponent;
import jakarta.annotation.security.RolesAllowed;
import org.springframework.beans.factory.annotation.Autowired;

@Route("products/new")
@PageTitle("New Product")
@SpringComponent
@RolesAllowed({"ADMIN", "MANAGER"})
public class ProductFormView extends VerticalLayout {
    
    private final ProductService productService;
    private Binder<CreateProductRequest> binder;
    private TextField nameField;
    private TextArea descriptionField;
    private TextField priceField;
    private TextField stockField;
    private TextField categoryField;
    private Button saveButton;
    private Button cancelButton;
    private Button deleteButton;
    
    @Autowired
    public ProductFormView(ProductService productService) {
        this.productService = productService;
        setSizeFull();
        setPadding(true);
        setSpacing(true);
        
        initializeComponents();
        configureBinder();
        configureLayout();
    }
    
    private void initializeComponents() {
        binder = new Binder<>(CreateProductRequest.class);
        nameField = new TextField("Name");
        descriptionField = new TextArea("Description");
        priceField = new TextField("Price");
        stockField = new TextField("Stock Quantity");
        categoryField = new TextField("Category");
        saveButton = new Button("Save");
        cancelButton = new Button("Cancel");
        deleteButton = new Button("Delete");
    }
    
    private void configureBinder() {
        binder.forField(nameField)
            .asRequired("Name is required")
            .bind(CreateProductRequest::getName, CreateProductRequest::setName);
        binder.forField(descriptionField)
            .bind(CreateProductRequest::getDescription, CreateProductRequest::setDescription);
        binder.forField(priceField)
            .asRequired("Price is required")
            .withConverter(value -> new java.math.BigDecimal(value), value -> value.toString())
            .bind(CreateProductRequest::getPrice, CreateProductRequest::setPrice);
        binder.forField(stockField)
            .withConverter(value -> Integer.parseInt(value), value -> value.toString())
            .bind(CreateProductRequest::getStockQuantity, CreateProductRequest::setStockQuantity);
        binder.forField(categoryField)
            .asRequired("Category is required")
            .bind(CreateProductRequest::getCategory, CreateProductRequest::setCategory);
    }
    
    private void configureLayout() {
        FormLayout form = new FormLayout();
        form.add(nameField, descriptionField, priceField, stockField, categoryField);
        form.setResponsiveSteps(
            new FormLayout.ResponsiveStep("0", 1),
            new FormLayout.ResponsiveStep("600px", 2)
        );
        
        HorizontalLayout buttons = new HorizontalLayout(saveButton, cancelButton, deleteButton);
        buttons.setSpacing(true);
        
        add(form, buttons);
    }
    
    public void setProduct(ProductDTO product) {
        CreateProductRequest request = new CreateProductRequest();
        request.setName(product.getName());
        request.setDescription(product.getDescription());
        request.setPrice(product.getPrice());
        request.setStockQuantity(product.getStockQuantity());
        request.setCategory(product.getCategory());
        binder.readBean(request);
    }
    
    public void clearForm() {
        binder.readBean(new CreateProductRequest());
    }
}
