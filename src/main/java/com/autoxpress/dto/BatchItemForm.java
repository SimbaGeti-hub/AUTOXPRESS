package com.autoxpress.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BatchItemForm {

    @NotNull(message = "Choose a product")
    private Long productId;

    @NotNull(message = "Enter the quantity")
    @Min(value = 1, message = "Quantity must be at least 1")
    @Max(value = 100000, message = "Quantity is too large")
    private Integer quantity;

    @NotNull(message = "Enter the unit cost")
    @DecimalMin(value = "0", message = "Cannot be negative")
    @Digits(integer = 12, fraction = 2, message = "Enter a valid amount")
    private BigDecimal unitCost;

    @NotNull(message = "Enter the selling price")
    @DecimalMin(value = "0", message = "Cannot be negative")
    @Digits(integer = 12, fraction = 2, message = "Enter a valid amount")
    private BigDecimal resalePrice;

    @Size(max = 10, message = "Use at most 10 characters")
    private String dotCode;
}
