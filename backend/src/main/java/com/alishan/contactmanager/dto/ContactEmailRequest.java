package com.alishan.contactmanager.dto;

import com.alishan.contactmanager.entity.ContactLabel;
import jakarta.validation.constraints.*;

public record ContactEmailRequest(

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    @Size(max = 254)
    String email,

    @NotNull(message = "Email label is required")
    ContactLabel label

) {}