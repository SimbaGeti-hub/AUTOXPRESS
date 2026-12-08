package com.autoxpress.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ClinicJobForm {

    private Long customerId;

    private Long vehicleId;

    @NotNull(message = "Choose a mechanic")
    private Long mechanicId;

    @NotBlank(message = "Describe the problem or the work to do")
    @Size(max = 1000, message = "Use at most 1000 characters")
    private String problemDescription;
}
