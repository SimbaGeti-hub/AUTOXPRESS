package com.autoxpress.dto;

import com.autoxpress.entity.Product;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProductForm {

    private Long id;

    @NotBlank(message = "Enter a SKU or barcode")
    @Size(max = 40, message = "Use at most 40 characters")
    @Pattern(regexp = "^[A-Za-z0-9._\\-]*$", message = "Use letters, digits, dot, dash and underscore only")
    private String sku;

    @NotBlank(message = "Enter the product name")
    @Size(max = 150, message = "Use at most 150 characters")
    private String name;

    @NotNull(message = "Choose a category")
    private Short categoryId;

    @Size(max = 80, message = "Use at most 80 characters")
    private String brand;

    @Pattern(regexp = "NEW|USED", message = "Choose new or used")
    private String itemCondition = "NEW";

    @Size(max = 20, message = "Use at most 20 characters")
    private String tireSize;

    @Size(max = 1000, message = "Use at most 1000 characters")
    private String specs;

    @NotNull(message = "Enter the reorder level")
    @Min(value = 0, message = "Cannot be negative")
    private Integer reorderLevel = 5;

    @NotNull(message = "Enter the selling price")
    @DecimalMin(value = "0", message = "Price cannot be negative")
    @Digits(integer = 12, fraction = 2, message = "Enter a valid amount")
    private BigDecimal resalePrice;

    @NotNull(message = "Enter the warranty in months (0 for none)")
    @Min(value = 0, message = "Cannot be negative")
    @Max(value = 120, message = "At most 120 months")
    private Short warrantyMonths = 0;

    public static ProductForm from(Product p) {
        ProductForm f = new ProductForm();
        f.setId(p.getId());
        f.setSku(p.getSku());
        f.setName(p.getName());
        f.setCategoryId(p.getCategory().getId());
        f.setBrand(p.getBrand());
        f.setItemCondition(p.getItemCondition());
        f.setTireSize(p.getTireSize());
        f.setSpecs(p.getSpecs());
        f.setReorderLevel(p.getReorderLevel());
        f.setResalePrice(p.getResalePrice());
        f.setWarrantyMonths(p.getWarrantyMonths());
        return f;
    }
}
