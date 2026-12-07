package com.autoxpress.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class VehicleForm {

    @NotBlank(message = "Enter the plate number")
    @Size(max = 15, message = "Use at most 15 characters")
    private String plateNo;

    @Size(max = 60, message = "Use at most 60 characters")
    private String make;

    @Size(max = 60, message = "Use at most 60 characters")
    private String model;

    @Min(value = 1950, message = "Year must be 1950 or later")
    @Max(value = 2100, message = "Year must be 2100 or earlier")
    private Short year;
}
