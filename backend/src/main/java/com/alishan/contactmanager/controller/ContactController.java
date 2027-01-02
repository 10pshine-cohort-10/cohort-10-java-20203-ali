package com.alishan.contactmanager.controller;

import com.alishan.contactmanager.dto.ContactRequest;
import com.alishan.contactmanager.dto.ContactResponse;
import com.alishan.contactmanager.dto.ContactPageResponse;
import com.alishan.contactmanager.exception.ResourceNotFoundException;
import com.alishan.contactmanager.repository.UserRepository;
import com.alishan.contactmanager.service.ContactService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.security.Principal;

@RestController
@RequestMapping("/api/contacts")
public class ContactController {

    private final ContactService contactService;
    private final UserRepository userRepository;

    public ContactController(
            ContactService contactService,
            UserRepository userRepository) {

        this.contactService = contactService;
        this.userRepository = userRepository;
    }

    @PostMapping
    public ResponseEntity<ContactResponse> createContact(
            @Valid @RequestBody ContactRequest request,
            Principal principal) {

        ContactResponse response = contactService.createContact(
                getUserId(principal), request);

        return ResponseEntity
                .created(URI.create("/api/contacts/" + response.id()))
                .body(response);
    }

    @GetMapping
    public ResponseEntity<ContactPageResponse> getAllContacts(
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "firstName") String sortBy,
            @RequestParam(defaultValue = "asc") String direction,
            Principal principal) {

        return ResponseEntity.ok(
                contactService.searchContacts(
                        getUserId(principal),
                        search,
                        page,
                        size,
                        sortBy,
                        direction));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ContactResponse> getContactById(
            @PathVariable Long id,
            Principal principal) {

        return ResponseEntity.ok(
                contactService.getContactById(getUserId(principal), id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ContactResponse> updateContact(
            @PathVariable Long id,
            @Valid @RequestBody ContactRequest request,
            Principal principal) {

        return ResponseEntity.ok(
                contactService.updateContact(
                        getUserId(principal), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteContact(
            @PathVariable Long id,
            Principal principal) {

        contactService.deleteContact(getUserId(principal), id);

        return ResponseEntity.noContent().build();
    }

    private Long getUserId(Principal principal) {

        return userRepository.findByEmail(principal.getName())
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"))
                .getId();
    }
}