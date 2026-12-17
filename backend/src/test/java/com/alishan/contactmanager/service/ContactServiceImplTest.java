package com.alishan.contactmanager.service;

import com.alishan.contactmanager.dto.ContactRequest;
import com.alishan.contactmanager.dto.ContactEmailRequest;
import com.alishan.contactmanager.dto.ContactPhoneRequest;
import com.alishan.contactmanager.entity.Contact;
import com.alishan.contactmanager.entity.ContactLabel;
import com.alishan.contactmanager.entity.User;
import com.alishan.contactmanager.exception.ResourceNotFoundException;
import com.alishan.contactmanager.repository.ContactRepository;
import com.alishan.contactmanager.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ContactServiceImplTest {

    @Mock
    private ContactRepository contactRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ContactServiceImpl contactService;

    private User user;
    private Contact contact;
    private ContactRequest request;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);

        contact = new Contact();
        contact.setId(10L);
        contact.setUser(user);
        contact.setFirstName("Ali");
        contact.setLastName("Arshad");
        contact.setTitle("Developer");

        request = new ContactRequest(
                "Ali",
                "Arshad",
                "Developer",
                List.of(new ContactEmailRequest(
                        "ali@example.com", ContactLabel.WORK)),
                List.of(new ContactPhoneRequest(
                        "+923001234567", ContactLabel.PERSONAL))
        );
    }

    @Test
    void createContact_returnsCreatedContact() {
        when(userRepository.findById(1L))
                .thenReturn(Optional.of(user));

        when(contactRepository.save(any(Contact.class)))
                .thenAnswer(invocation -> {
                    Contact saved = invocation.getArgument(0);
                    saved.setId(10L);
                    assertSame(user, saved.getUser());
                    return saved;
                });

        var response = contactService.createContact(1L, request);

        assertEquals(10L, response.id());
        assertEquals("Ali", response.firstName());
        assertEquals("Arshad", response.lastName());
        assertEquals("Developer", response.title());
        assertEquals(1, response.emails().size());
        assertEquals(1, response.phones().size());
        assertEquals("ali@example.com", response.emails().get(0).email());
        assertEquals("+923001234567", response.phones().get(0).phoneNumber());

        verify(contactRepository).save(any(Contact.class));
    }

    @Test
    void createContact_userNotFound_throwsException() {
        when(userRepository.findById(99L))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> contactService.createContact(99L, request));

        verifyNoInteractions(contactRepository);
    }

    @Test
    void getAllContacts_returnsOwnedContacts() {
        when(contactRepository.findAllByUser_Id(1L))
                .thenReturn(List.of(contact));

        var response = contactService.getAllContacts(1L);

        assertEquals(1, response.size());
        assertEquals(10L, response.get(0).id());

        verify(contactRepository).findAllByUser_Id(1L);
    }

    @Test
    void getAllContacts_noContacts_returnsEmptyList() {
        when(contactRepository.findAllByUser_Id(1L))
                .thenReturn(List.of());

        assertTrue(contactService.getAllContacts(1L).isEmpty());
    }

    @Test
    void getContactById_returnsOwnedContact() {
        when(contactRepository.findByIdAndUser_Id(10L, 1L))
                .thenReturn(Optional.of(contact));

        var response = contactService.getContactById(1L, 10L);

        assertEquals(10L, response.id());
        assertEquals("Ali", response.firstName());

        verify(contactRepository).findByIdAndUser_Id(10L, 1L);
    }

    @Test
    void getContactById_wrongOwner_throwsException() {
        when(contactRepository.findByIdAndUser_Id(10L, 2L))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> contactService.getContactById(2L, 10L));
    }

    @Test
    void updateContact_returnsUpdatedContact() {
        ContactRequest updatedRequest = new ContactRequest(
                "Ahmed",
                "Khan",
                "Engineer",
                List.of(),
                List.of()
        );

        when(contactRepository.findForUpdateByIdAndUser_Id(10L, 1L))
                .thenReturn(Optional.of(contact));

        var response = contactService.updateContact(
                1L, 10L, updatedRequest);

        assertEquals("Ahmed", response.firstName());
        assertEquals("Khan", response.lastName());
        assertEquals("Engineer", response.title());
        assertTrue(response.emails().isEmpty());
        assertTrue(response.phones().isEmpty());

        verify(contactRepository)
                .findForUpdateByIdAndUser_Id(10L, 1L);

        verify(contactRepository).flush();
    }

    @Test
    void updateContact_wrongOwner_throwsException() {
        when(contactRepository.findForUpdateByIdAndUser_Id(10L, 2L))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> contactService.updateContact(2L, 10L, request));

        verify(contactRepository, never()).flush();
    }

    @Test
    void deleteContact_deletesOwnedContact() {
        when(contactRepository.findForUpdateByIdAndUser_Id(10L, 1L))
                .thenReturn(Optional.of(contact));

        contactService.deleteContact(1L, 10L);

        verify(contactRepository)
                .findForUpdateByIdAndUser_Id(10L, 1L);

        verify(contactRepository).delete(contact);
    }

    @Test
    void deleteContact_wrongOwner_throwsException() {
        when(contactRepository.findForUpdateByIdAndUser_Id(10L, 2L))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> contactService.deleteContact(2L, 10L));

        verify(contactRepository, never())
                .delete(any(Contact.class));
    }
}