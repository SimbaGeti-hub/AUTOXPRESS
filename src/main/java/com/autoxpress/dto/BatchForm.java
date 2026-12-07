package com.autoxpress.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

@Getter
@Setter
public class BatchForm {

    private Long id;

    @NotNull(message = "Choose a supplier")
    private Long supplierId;

    @NotBlank(message = "Enter the country of origin")
    @Size(max = 60, message = "Use at most 60 characters")
    private String countryOfOrigin;

    @NotNull(message = "Choose the import date")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate importDate = LocalDate.now();

    @Size(max = 60, message = "Use at most 60 characters")
    private String invoiceNo;

    @NotNull(message = "Enter the freight cost (0 if none)")
    @DecimalMin(value = "0", message = "Cannot be negative")
    @Digits(integer = 12, fraction = 2, message = "Enter a valid amount")
    private BigDecimal freightCost = BigDecimal.ZERO;

    @NotNull(message = "Enter the customs cost (0 if none)")
    @DecimalMin(value = "0", message = "Cannot be negative")
    @Digits(integer = 12, fraction = 2, message = "Enter a valid amount")
    private BigDecimal customsCost = BigDecimal.ZERO;

    @NotNull(message = "Enter the other costs (0 if none)")
    @DecimalMin(value = "0", message = "Cannot be negative")
    @Digits(integer = 12, fraction = 2, message = "Enter a valid amount")
    private BigDecimal otherCosts = BigDecimal.ZERO;

    @Size(max = 1000, message = "Use at most 1000 characters")
    private String notes;
}
