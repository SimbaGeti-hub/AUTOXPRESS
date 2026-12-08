package com.autoxpress.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ClinicItemForm {

    @Pattern(regexp = "SERVICE|PART", message = "Choose a service or a part")
    private String itemType = "SERVICE";

    private Long serviceId;

    private Long productId;

    @NotNull(message = "Enter the quantity")
    @Min(value = 1, message = "Quantity must be at least 1")
    @Max(value = 1000, message = "Quantity is too large")
    private Integer quantity = 1;
}
