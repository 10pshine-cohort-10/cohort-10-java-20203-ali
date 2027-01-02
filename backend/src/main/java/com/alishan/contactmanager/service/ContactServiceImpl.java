package com.alishan.contactmanager.service;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.alishan.contactmanager.dto.ContactRequest;
import com.alishan.contactmanager.dto.ContactResponse;
import com.alishan.contactmanager.dto.ContactPageResponse;
import com.alishan.contactmanager.entity.Contact;
import com.alishan.contactmanager.entity.ContactEmail;
import com.alishan.contactmanager.entity.ContactPhone;
import com.alishan.contactmanager.entity.User;
import com.alishan.contactmanager.exception.ResourceNotFoundException;
import com.alishan.contactmanager.repository.ContactRepository;
import com.alishan.contactmanager.repository.UserRepository;

@Service
@Transactional(readOnly = true)
public class ContactServiceImpl implements ContactService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_SEARCH_LENGTH = 100;

    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of("id", "firstName", "lastName", "title");

    private final ContactRepository contactRepository;
    private final UserRepository userRepository;

    public ContactServiceImpl(
            ContactRepository contactRepository,
            UserRepository userRepository) {

        this.contactRepository = contactRepository;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional
    public ContactResponse createContact(
            Long userId, ContactRequest request) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        Contact contact = new Contact();
        contact.setUser(user);

        applyRequest(contact, request);

        return toResponse(contactRepository.save(contact));
    }

    @Override
    public ContactPageResponse searchContacts(
            Long userId,
            String search,
            int page,
            int size,
            String sortBy,
            String direction) {

        if (page < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page must not be negative");
        }

        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page size must be between 1 and 100");
        }

        if (page == Integer.MAX_VALUE || (long) page * size > Integer.MAX_VALUE) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Page offset is too large");
        }

        if (search != null && search.length() > MAX_SEARCH_LENGTH) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Search must not exceed 100 characters");
        }

        if (sortBy == null || !ALLOWED_SORT_FIELDS.contains(sortBy)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid sort field");
        }

        Sort.Direction sortDirection;

        if ("asc".equalsIgnoreCase(direction)) {
            sortDirection = Sort.Direction.ASC;
        } else if ("desc".equalsIgnoreCase(direction)) {
            sortDirection = Sort.Direction.DESC;
        } else {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Sort direction must be asc or desc");
        }

        Sort sort = Sort.by(sortDirection, sortBy);

        if (!"id".equals(sortBy)) {
            sort = sort.and(Sort.by(Sort.Direction.ASC, "id"));
        }

        PageRequest pageable = PageRequest.of(page, size, sort);

        String normalizedSearch = search == null
                ? ""
                : search.strip().toLowerCase(Locale.ROOT);

        Page<Contact> result;

        if (normalizedSearch.isEmpty()) {
            result = contactRepository.findAllByUser_Id(
                    userId, pageable);
        } else {
            String pattern = "%" + escapeSearch(normalizedSearch) + "%";

            result = contactRepository.searchContacts(
                    userId, pattern, pageable);
        }

        return new ContactPageResponse(
                result.getContent().stream()
                        .map(this::toResponse)
                        .toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isFirst(),
                result.isLast()
        );
    }

    private String escapeSearch(String search) {
        return search
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");
    }

    @Override
    public ContactResponse getContactById(
            Long userId, Long contactId) {

        return toResponse(findOwnedContact(userId, contactId));
    }

    @Override
    @Transactional
    public ContactResponse updateContact(
            Long userId, Long contactId, ContactRequest request) {

        Contact contact = findOwnedContactForUpdate(userId, contactId);

        applyRequest(contact, request);

        contactRepository.flush();

        return toResponse(contact);
    }

    @Override
    @Transactional
    public void deleteContact(Long userId, Long contactId) {

        Contact contact = findOwnedContactForUpdate(userId, contactId);

        contactRepository.delete(contact);
    }

    private Contact findOwnedContact(Long userId, Long contactId) {

        return contactRepository
                .findByIdAndUser_Id(contactId, userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Contact not found"));
    }

    private Contact findOwnedContactForUpdate(
            Long userId, Long contactId) {

        return contactRepository
                .findForUpdateByIdAndUser_Id(contactId, userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Contact not found"));
    }

    private void applyRequest(Contact contact, ContactRequest request) {

        contact.setFirstName(request.firstName().strip());
        contact.setLastName(request.lastName().strip());

        contact.setTitle(
                request.title() == null
                        ? null
                        : request.title().strip()
        );

        List<ContactEmail> emails = request.emails()
                .stream()
                .map(item -> {
                    ContactEmail email = new ContactEmail();
                    email.setEmail(item.email());
                    email.setLabel(item.label());
                    return email;
                })
                .toList();

        List<ContactPhone> phones = request.phones()
                .stream()
                .map(item -> {
                    ContactPhone phone = new ContactPhone();
                    phone.setPhoneNumber(item.phoneNumber());
                    phone.setLabel(item.label());
                    return phone;
                })
                .toList();

        contact.setEmails(emails);
        contact.setPhones(phones);
    }

    private ContactResponse toResponse(Contact contact) {

        return new ContactResponse(
                contact.getId(),
                contact.getFirstName(),
                contact.getLastName(),
                contact.getTitle(),
                contact.getEmails().stream()
                        .map(email -> new ContactResponse.EmailResponse(
                                email.getId(),
                                email.getEmail(),
                                email.getLabel()
                        ))
                        .toList(),
                contact.getPhones().stream()
                        .map(phone -> new ContactResponse.PhoneResponse(
                                phone.getId(),
                                phone.getPhoneNumber(),
                                phone.getLabel()
                        ))
                        .toList()
        );
    }
}