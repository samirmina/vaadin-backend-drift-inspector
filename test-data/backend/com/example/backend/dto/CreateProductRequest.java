package com.example.backend.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class CreateProductRequest {
    @NotBlank
    @Size(max = 200)
    private String name;
    
    @Size(max = 2000)
    private String description;
    
    @NotNull
    @DecimalMin("0.01")
    private BigDecimal price;
    
    @Min(0)
    private Integer stockQuantity = 0;
    
    @NotBlank
    @Size(max = 100)
    private String category;
}
