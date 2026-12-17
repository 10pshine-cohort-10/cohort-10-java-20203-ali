package com.alishan.contactmanager.dto;

import com.alishan.contactmanager.entity.ContactLabel;
import java.util.List;

public record ContactResponse(
    Long id,
    String firstName,
    String lastName,
    String title,
    List<EmailResponse> emails,
    List<PhoneResponse> phones
) {

    public record EmailResponse(
        Long id,
        String email,
        ContactLabel label
    ) {}

    public record PhoneResponse(
        Long id,
        String phoneNumber,
        ContactLabel label
    ) {}
}