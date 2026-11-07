package com.example.frontend.component;

import com.example.backend.dto.ProductDTO;
import com.example.backend.service.ProductService;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.data.binder.Binder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class ProductCard extends VerticalLayout {
    
    private final ProductService productService;
    private Binder<ProductDTO> binder;
    private H3 nameLabel;
    private Span priceLabel;
    private Span stockLabel;
    private Span categoryLabel;
    private Button editButton;
    private Button deleteButton;
    private Button addToCartButton;
    private Button adjustStockButton;
    
    @Autowired
    public ProductCard(ProductService productService) {
        this.productService = productService;
        setSpacing(true);
        setPadding(true);
        
        initializeComponents();
        configureBinder();
        configureLayout();
    }
    
    private void initializeComponents() {
        binder = new Binder<>(ProductDTO.class);
        nameLabel = new H3();
        priceLabel = new Span();
        stockLabel = new Span();
        categoryLabel = new Span();
        editButton = new Button("Edit");
        deleteButton = new Button("Delete");
        addToCartButton = new Button("Add to Cart");
        adjustStockButton = new Button("Adjust Stock");
    }
    
    private void configureBinder() {
        binder.forField(nameLabel)
            .bind(ProductDTO::getName, null);
        binder.forField(priceLabel)
            .bind(product -> product.getPrice().toString(), null);
        binder.forField(stockLabel)
            .bind(product -> "Stock: " + product.getStockQuantity(), null);
        binder.forField(categoryLabel)
            .bind(ProductDTO::getCategory, null);
    }
    
    private void configureLayout() {
        add(nameLabel, priceLabel, stockLabel, categoryLabel);
        add(editButton, deleteButton, addToCartButton, adjustStockButton);
    }
    
    public void setProduct(ProductDTO product) {
        if (product != null) {
            binder.readBean(product);
        }
    }
}
