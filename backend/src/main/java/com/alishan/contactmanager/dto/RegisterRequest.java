package com.alishan.contactmanager.dto;

import jakarta.validation.constraints.*;

public record RegisterRequest(

        @NotBlank
        @Size(max = 100)
        String firstName,

        @NotBlank
        @Size(max = 100)
        String lastName,

        @NotBlank
        @Email
        @Size(max = 254)
        String email,

        @Pattern(regexp = "^\\+?[0-9]{7,15}$")
        String phone,

        @NotBlank
        @Size(min = 8, max = 72)
        String password

) {}