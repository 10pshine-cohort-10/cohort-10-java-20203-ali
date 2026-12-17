package com.alishan.contactmanager.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public record ContactRequest(

    @NotBlank(message = "First name is required")
    @Size(max = 100)
    String firstName,

    @NotBlank(message = "Last name is required")
    @Size(max = 100)
    String lastName,

    @Size(max = 100)
    String title,

    @NotNull
    @Size(max = 20)
    List<@NotNull @Valid ContactEmailRequest> emails,

    @NotNull
    @Size(max = 20)
    List<@NotNull @Valid ContactPhoneRequest> phones

) {}