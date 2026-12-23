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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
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
    void searchContacts_blankSearch_returnsOwnedPage() {

        Pageable pageable = PageRequest.of(
                0, 20,
                Sort.by("firstName").and(Sort.by("id")));

        when(contactRepository.findAllByUser_Id(1L, pageable))
                .thenReturn(new PageImpl<>(
                        List.of(contact), pageable, 1));

        var response = contactService.searchContacts(
                1L, "", 0, 20, "firstName", "asc");

        assertEquals(1, response.content().size());
        assertEquals(10L, response.content().get(0).id());
        assertEquals(1L, response.totalElements());
        assertEquals(1, response.totalPages());
        assertEquals(0, response.page());
        assertEquals(20, response.size());
        assertTrue(response.first());
        assertTrue(response.last());

        verify(contactRepository)
                .findAllByUser_Id(1L, pageable);
    }

    @Test
    void searchContacts_noContacts_returnsEmptyPage() {

        when(contactRepository.findAllByUser_Id(
                eq(1L), any(Pageable.class)))
                .thenAnswer(invocation ->
                        Page.empty(invocation.getArgument(1, Pageable.class)));

        var response = contactService.searchContacts(
                1L, "", 0, 20, "firstName", "asc");

        assertTrue(response.content().isEmpty());
        assertEquals(0L, response.totalElements());
        assertEquals(0, response.totalPages());
    }

    @Test
    void searchContacts_normalizesSearch() {

        when(contactRepository.searchContacts(
                eq(1L), eq("%ali%"), any(Pageable.class)))
                .thenAnswer(invocation ->
                        new PageImpl<>(
                                List.of(contact),
                                invocation.getArgument(2, Pageable.class),
                                1));

        var response = contactService.searchContacts(
                1L, "  ALI  ", 0, 20, "firstName", "asc");

        assertEquals(1, response.content().size());

        verify(contactRepository).searchContacts(
                eq(1L), eq("%ali%"), any(Pageable.class));
    }

    @Test
    void searchContacts_escapesWildcards() {

        when(contactRepository.searchContacts(
                eq(1L), eq("%!%!_!!%"), any(Pageable.class)))
                .thenAnswer(invocation ->
                        Page.empty(invocation.getArgument(2, Pageable.class)));

        contactService.searchContacts(
                1L, "%_!", 0, 20, "firstName", "asc");

        verify(contactRepository).searchContacts(
                eq(1L), eq("%!%!_!!%"), any(Pageable.class));
    }

    @Test
    void searchContacts_descendingSort_isDeterministic() {

        Pageable pageable = PageRequest.of(
                1, 10,
                Sort.by(Sort.Direction.DESC, "lastName")
                        .and(Sort.by(Sort.Direction.ASC, "id")));

        when(contactRepository.findAllByUser_Id(1L, pageable))
                .thenReturn(Page.empty(pageable));

        contactService.searchContacts(
                1L, "", 1, 10, "lastName", "desc");

        verify(contactRepository)
                .findAllByUser_Id(1L, pageable);
    }

    @Test
    void searchContacts_negativePage_returns400() {

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> contactService.searchContacts(
                        1L, "", -1, 20, "firstName", "asc"));

        assertEquals(400, exception.getStatusCode().value());

        verifyNoInteractions(contactRepository);
    }

    @Test
    void searchContacts_invalidPageSize_returns400() {

        for (int size : new int[]{0, -1, 101}) {

            var exception = assertThrows(
                    ResponseStatusException.class,
                    () -> contactService.searchContacts(
                            1L, "", 0, size, "firstName", "asc"));

            assertEquals(400, exception.getStatusCode().value());
        }

        verifyNoInteractions(contactRepository);
    }

    @Test
    void searchContacts_excessiveOffset_returns400() {

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> contactService.searchContacts(
                        1L, "", Integer.MAX_VALUE,
                        100, "firstName", "asc"));

        assertEquals(400, exception.getStatusCode().value());

        verifyNoInteractions(contactRepository);
    }

    @Test
    void searchContacts_oversizedSearch_returns400() {

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> contactService.searchContacts(
                        1L, "a".repeat(101),
                        0, 20, "firstName", "asc"));

        assertEquals(400, exception.getStatusCode().value());

        verifyNoInteractions(contactRepository);
    }

    @Test
    void searchContacts_invalidSortField_returns400() {

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> contactService.searchContacts(
                        1L, "", 0, 20, "user.passwordHash", "asc"));

        assertEquals(400, exception.getStatusCode().value());

        verifyNoInteractions(contactRepository);
    }

    @Test
    void searchContacts_invalidDirection_returns400() {

        var exception = assertThrows(
                ResponseStatusException.class,
                () -> contactService.searchContacts(
                        1L, "", 0, 20, "firstName", "invalid"));

        assertEquals(400, exception.getStatusCode().value());

        verifyNoInteractions(contactRepository);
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