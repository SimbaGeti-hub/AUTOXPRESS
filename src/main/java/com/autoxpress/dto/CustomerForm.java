package com.autoxpress.dto;

import com.autoxpress.entity.Customer;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CustomerForm {

    private Long id;

    @Pattern(regexp = "INDIVIDUAL|ORGANIZATION", message = "Choose the customer type")
    private String customerType = "INDIVIDUAL";

    @NotBlank(message = "Enter the customer name")
    @Size(max = 150, message = "Use at most 150 characters")
    private String name;

    @Size(max = 120, message = "Use at most 120 characters")
    private String contactPerson;

    @NotBlank(message = "Enter a phone number")
    @Size(max = 30, message = "Use at most 30 characters")
    @Pattern(regexp = "^[0-9+()\\-\\s]*$", message = "Use digits, spaces, + ( ) and - only")
    private String phone;

    @Email(message = "Enter a valid email address")
    @Size(max = 120, message = "Use at most 120 characters")
    private String email;

    @Size(max = 250, message = "Use at most 250 characters")
    private String address;

    @DecimalMin(value = "0", message = "Credit limit cannot be negative")
    @Digits(integer = 12, fraction = 2, message = "Enter a valid amount")
    private BigDecimal creditLimit;

    public static CustomerForm from(Customer c) {
        CustomerForm f = new CustomerForm();
        f.setId(c.getId());
        f.setCustomerType(c.getCustomerType());
        f.setName(c.getName());
        f.setContactPerson(c.getContactPerson());
        f.setPhone(c.getPhone());
        f.setEmail(c.getEmail());
        f.setAddress(c.getAddress());
        f.setCreditLimit(c.getCreditLimit());
        return f;
    }
}
