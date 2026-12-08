package com.autoxpress.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

@Getter
@Setter
public class SaleForm {

    private Long customerId;

    @Pattern(regexp = "CASH|DEFERRED", message = "Choose cash or deferred")
    private String paymentType = "CASH";

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dueDate;

    @DecimalMin(value = "0", message = "Discount cannot be negative")
    @Digits(integer = 12, fraction = 2, message = "Enter a valid amount")
    private BigDecimal discount;

    @Pattern(regexp = "CASH|MOBILE_MONEY|BANK", message = "Choose a payment method")
    private String paymentMethod = "CASH";

    @DecimalMin(value = "0", message = "The first payment cannot be negative")
    @Digits(integer = 12, fraction = 2, message = "Enter a valid amount")
    private BigDecimal initialPayment;

    @Size(max = 500, message = "Use at most 500 characters")
    private String notes;

    @NotBlank(message = "Add at least one product to the cart")
    private String itemsJson;

    @Size(max = 64)
    private String token;
}
