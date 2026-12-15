package com.alishan.contactmanager.service;

import com.alishan.contactmanager.dto.ContactRequest;
import com.alishan.contactmanager.dto.ContactResponse;

import java.util.List;

public interface ContactService {

    ContactResponse createContact(Long userId, ContactRequest request);

    List<ContactResponse> getAllContacts(Long userId);

    ContactResponse getContactById(Long userId, Long contactId);

    ContactResponse updateContact(Long userId, Long contactId, ContactRequest request);

    void deleteContact(Long userId, Long contactId);
}