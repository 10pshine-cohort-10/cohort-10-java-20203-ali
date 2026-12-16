package com.alishan.contactmanager.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alishan.contactmanager.dto.ContactRequest;
import com.alishan.contactmanager.dto.ContactResponse;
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
                                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

                Contact contact = new Contact();
                contact.setUser(user);

                applyRequest(contact, request);

                return toResponse(contactRepository.save(contact));
        }

        @Override
        public List<ContactResponse> getAllContacts(Long userId) {

                return contactRepository.findAllByUser_Id(userId)
                                .stream()
                                .map(this::toResponse)
                                .toList();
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

                Contact contact = findOwnedContact(userId, contactId);

                applyRequest(contact, request);

                contactRepository.flush();
                return toResponse(contact);
        }

        @Override
        @Transactional
        public void deleteContact(Long userId, Long contactId) {

                Contact contact = findOwnedContact(userId, contactId);

                contactRepository.delete(contact);
        }

        private Contact findOwnedContact(Long userId, Long contactId) {

                return contactRepository
                                .findByIdAndUser_Id(contactId, userId)
                                .orElseThrow(() -> new ResourceNotFoundException("Contact not found"));
        }

        private void applyRequest(Contact contact, ContactRequest request) {

                contact.setFirstName(request.firstName().strip());
                contact.setLastName(request.lastName().strip());
                contact.setTitle(
                                request.title() == null ? null : request.title().strip());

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
                                                                email.getLabel()))
                                                .toList(),
                                contact.getPhones().stream()
                                                .map(phone -> new ContactResponse.PhoneResponse(
                                                                phone.getId(),
                                                                phone.getPhoneNumber(),
                                                                phone.getLabel()))
                                                .toList());
        }
}