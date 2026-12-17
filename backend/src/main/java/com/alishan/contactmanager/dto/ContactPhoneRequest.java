package com.alishan.contactmanager.dto;

import com.alishan.contactmanager.entity.ContactLabel;
import jakarta.validation.constraints.*;

public record ContactPhoneRequest(

    @NotBlank(message = "Phone number is required")
    @Pattern(
        regexp = "^\\+?[0-9]{7,15}$",
        message = "Invalid phone number format"
    )
    String phoneNumber,

    @NotNull(message = "Phone label is required")
    ContactLabel label

) {}