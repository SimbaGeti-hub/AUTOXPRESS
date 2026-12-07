package com.autoxpress.dto;

import com.autoxpress.entity.Supplier;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SupplierForm {

    private Long id;

    @NotBlank(message = "Enter the supplier name")
    @Size(max = 150, message = "Use at most 150 characters")
    private String name;

    @NotBlank(message = "Choose the country")
    @Size(max = 60, message = "Use at most 60 characters")
    private String country;

    @Size(max = 120, message = "Use at most 120 characters")
    private String contactPerson;

    @Size(max = 30, message = "Use at most 30 characters")
    @Pattern(regexp = "^[0-9+()\\-\\s]*$", message = "Use digits, spaces, + ( ) and - only")
    private String phone;

    @Email(message = "Enter a valid email address")
    @Size(max = 120, message = "Use at most 120 characters")
    private String email;

    @Size(max = 250, message = "Use at most 250 characters")
    private String address;

    public static SupplierForm from(Supplier s) {
        SupplierForm f = new SupplierForm();
        f.setId(s.getId());
        f.setName(s.getName());
        f.setCountry(s.getCountry());
        f.setContactPerson(s.getContactPerson());
        f.setPhone(s.getPhone());
        f.setEmail(s.getEmail());
        f.setAddress(s.getAddress());
        return f;
    }
}
