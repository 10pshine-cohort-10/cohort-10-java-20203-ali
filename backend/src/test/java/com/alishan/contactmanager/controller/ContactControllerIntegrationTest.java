package com.alishan.contactmanager.controller;

import com.alishan.contactmanager.entity.Contact;
import com.alishan.contactmanager.entity.User;
import com.alishan.contactmanager.repository.ContactRepository;
import com.alishan.contactmanager.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ContactControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static final String OWNER_EMAIL = "owner@example.com";
    private static final String OTHER_EMAIL = "other@example.com";
    private static final String PASSWORD = "IntegrationTestPassword123!";

    private User owner;
    private User otherUser;
    private Contact contact;

    private static final String VALID_REQUEST = """
            {
                "firstName": "Ahmed",
                "lastName": "Khan",
                "title": "Developer",
                "emails": [
                    {
                        "email": "ahmed@example.com",
                        "label": "WORK"
                    }
                ],
                "phones": [
                    {
                        "phoneNumber": "+923001234567",
                        "label": "PERSONAL"
                    }
                ]
            }
            """;

    @BeforeEach
    void setUp() {

        owner = createUser(OWNER_EMAIL);
        otherUser = createUser(OTHER_EMAIL);

        contact = createContact(owner);
    }

    private User createUser(String email) {

        User user = new User();
        user.setFirstName("Test");
        user.setLastName("User");
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));

        return userRepository.saveAndFlush(user);
    }

    private Contact createContact(User user) {

        Contact newContact = new Contact();
        newContact.setUser(user);
        newContact.setFirstName("Ali");
        newContact.setLastName("Arshad");
        newContact.setTitle("Engineer");

        return contactRepository.saveAndFlush(newContact);
    }

    @Test
    void createContact_returns201() throws Exception {

        mockMvc.perform(post("/api/contacts")
                        .with(httpBasic(OWNER_EMAIL, PASSWORD))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.firstName").value("Ahmed"))
                .andExpect(jsonPath("$.emails[0].id").isNumber())
                .andExpect(jsonPath("$.emails[0].email")
                        .value("ahmed@example.com"))
                .andExpect(jsonPath("$.phones[0].id").isNumber())
                .andExpect(jsonPath("$.phones[0].phoneNumber")
                        .value("+923001234567"));

        assertEquals(2,
                contactRepository.findAllByUser_Id(owner.getId()).size());
    }

    @Test
    void getAllContacts_returnsOnlyOwnedContacts() throws Exception {

        createContact(otherUser);

        mockMvc.perform(get("/api/contacts")
                        .with(httpBasic(OWNER_EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(contact.getId()));
    }

    @Test
    void getContactById_returns200() throws Exception {

        mockMvc.perform(get("/api/contacts/{id}", contact.getId())
                        .with(httpBasic(OWNER_EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Ali"));
    }

    @Test
    void updateContact_returns200() throws Exception {

        mockMvc.perform(put("/api/contacts/{id}", contact.getId())
                        .with(httpBasic(OWNER_EMAIL, PASSWORD))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Ahmed"))
                .andExpect(jsonPath("$.title").value("Developer"))
                .andExpect(jsonPath("$.emails[0].id").isNumber())
                .andExpect(jsonPath("$.phones[0].id").isNumber());

        Contact updated = contactRepository.findById(contact.getId())
                .orElseThrow();

        assertEquals("Ahmed", updated.getFirstName());
    }

    @Test
    void deleteContact_returns204() throws Exception {

        mockMvc.perform(delete("/api/contacts/{id}", contact.getId())
                        .with(httpBasic(OWNER_EMAIL, PASSWORD))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        contactRepository.flush();

        assertFalse(contactRepository.existsById(contact.getId()));
    }

    @Test
    void unauthenticatedRequest_returns401() throws Exception {

        mockMvc.perform(get("/api/contacts"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void incorrectPassword_returns401() throws Exception {

        mockMvc.perform(get("/api/contacts")
                        .with(httpBasic(OWNER_EMAIL, "wrong-password")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getOtherUsersContact_returns404() throws Exception {

        mockMvc.perform(get("/api/contacts/{id}", contact.getId())
                        .with(httpBasic(OTHER_EMAIL, PASSWORD)))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateOtherUsersContact_returns404() throws Exception {

        mockMvc.perform(put("/api/contacts/{id}", contact.getId())
                        .with(httpBasic(OTHER_EMAIL, PASSWORD))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isNotFound());

        assertEquals("Ali",
                contactRepository.findById(contact.getId())
                        .orElseThrow().getFirstName());
    }

    @Test
    void deleteOtherUsersContact_returns404() throws Exception {

        mockMvc.perform(delete("/api/contacts/{id}", contact.getId())
                        .with(httpBasic(OTHER_EMAIL, PASSWORD))
                        .with(csrf()))
                .andExpect(status().isNotFound());

        assertTrue(contactRepository.existsById(contact.getId()));
    }

    @Test
    void invalidRequest_returns400() throws Exception {

        String invalidRequest = """
                {
                    "firstName": "",
                    "lastName": "Khan",
                    "emails": [],
                    "phones": []
                }
                """;

        mockMvc.perform(post("/api/contacts")
                        .with(httpBasic(OWNER_EMAIL, PASSWORD))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.firstName").exists());
    }

    @Test
    void invalidContactId_returns400() throws Exception {

        mockMvc.perform(get("/api/contacts/abc")
                        .with(httpBasic(OWNER_EMAIL, PASSWORD)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingCsrfToken_returns403() throws Exception {

        mockMvc.perform(post("/api/contacts")
                        .with(httpBasic(OWNER_EMAIL, PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isForbidden());

        assertEquals(1,
                contactRepository.findAllByUser_Id(owner.getId()).size());
    }

    @Test
    void nonexistentContact_returns404() throws Exception {

        mockMvc.perform(get("/api/contacts/{id}", Long.MAX_VALUE)
                        .with(httpBasic(OWNER_EMAIL, PASSWORD)))
                .andExpect(status().isNotFound());
    }

    @Test
    void getCsrfToken_withoutAuthentication_returns401() throws Exception {

        mockMvc.perform(get("/api/csrf"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void retrievedCsrfToken_allowsContactWritesOnlyWithOriginalSession()
            throws Exception {

        var result = mockMvc.perform(get("/api/csrf")
                        .with(httpBasic(OWNER_EMAIL, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName")
                        .value("X-CSRF-TOKEN"))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        var session = (MockHttpSession) result.getRequest()
                .getSession(false);

        assertNotNull(session);

        mockMvc.perform(get("/api/csrf").session(session))
                .andExpect(status().isUnauthorized());

        var csrf = JsonPath.parse(
                result.getResponse().getContentAsString());

        String headerName = csrf.read("$.headerName");
        String token = csrf.read("$.token");

        // Reject a token without its original session.
        mockMvc.perform(post("/api/contacts")
                        .with(httpBasic(OWNER_EMAIL, PASSWORD))
                        .header(headerName, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isForbidden());

        // Create a contact.
        String location = mockMvc.perform(post("/api/contacts")
                        .with(httpBasic(OWNER_EMAIL, PASSWORD))
                        .session(session)
                        .header(headerName, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");

        assertNotNull(location);

        // Update using the same token.
        mockMvc.perform(put(location)
                        .with(httpBasic(OWNER_EMAIL, PASSWORD))
                        .session(session)
                        .header(headerName, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST.replace(
                                "Developer", "Engineer")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Engineer"));

        // Delete using the same token.
        mockMvc.perform(delete(location)
                        .with(httpBasic(OWNER_EMAIL, PASSWORD))
                        .session(session)
                        .header(headerName, token))
                .andExpect(status().isNoContent());

        contactRepository.flush();

        assertEquals(1,
                contactRepository.findAllByUser_Id(owner.getId()).size());
    }
}
