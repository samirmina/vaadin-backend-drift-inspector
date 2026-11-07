package com.example.backend.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.math.BigDecimal;
import java.util.List;

@Data
public class CreateOrderRequest {
    @NotNull
    private Long userId;
    
    @NotBlank
    @Size(max = 500)
    private String shippingAddress;
    
    @Size(max = 500)
    private String billingAddress;
    
    @NotNull
    @Valid
    @Size(min = 1)
    private List<CreateOrderItemRequest> items;
}
