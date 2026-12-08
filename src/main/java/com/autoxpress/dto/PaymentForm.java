package com.autoxpress.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PaymentForm {

    @NotNull(message = "Enter the payment amount")
    @DecimalMin(value = "1", message = "The amount must be at least 1")
    @Digits(integer = 12, fraction = 2, message = "Enter a valid amount")
    private BigDecimal amount;

    @Pattern(regexp = "CASH|MOBILE_MONEY|BANK", message = "Choose a payment method")
    private String method = "CASH";

    @Size(max = 80, message = "Use at most 80 characters")
    private String reference;
}
