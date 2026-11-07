package com.example.backend.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class CreateOrderItemRequest {
    @NotNull
    private Long productId;
    
    @Min(1)
    @Max(999)
    private Integer quantity;
}
