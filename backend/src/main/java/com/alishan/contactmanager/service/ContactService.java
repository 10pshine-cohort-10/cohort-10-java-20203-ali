package com.alishan.contactmanager.service;

import com.alishan.contactmanager.dto.ContactRequest;
import com.alishan.contactmanager.dto.ContactResponse;
import com.alishan.contactmanager.dto.ContactPageResponse;

public interface ContactService {

    ContactResponse createContact(
            Long userId, ContactRequest request);

    ContactPageResponse searchContacts(
            Long userId,
            String search,
            int page,
            int size,
            String sortBy,
            String direction);

    ContactResponse getContactById(
            Long userId, Long contactId);

    ContactResponse updateContact(
            Long userId, Long contactId, ContactRequest request);

    void deleteContact(
            Long userId, Long contactId);
}