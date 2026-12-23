package com.alishan.contactmanager.controller;

import com.alishan.contactmanager.entity.Contact;
import com.alishan.contactmanager.entity.User;
import com.alishan.contactmanager.repository.ContactRepository;
import com.alishan.contactmanager.repository.UserRepository;
import com.alishan.contactmanager.security.JwtService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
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

    @Autowired
    private JwtService jwtService;

    private static final String OWNER_EMAIL = "owner@example.com";
    private static final String OTHER_EMAIL = "other@example.com";
    private static final String PASSWORD = "IntegrationTestPassword123!";

    private User owner;
    private User otherUser;
    private Contact contact;

    private String ownerToken;
    private String otherToken;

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

        ownerToken = "Bearer " + jwtService
                .generateToken(OWNER_EMAIL).accessToken();

        otherToken = "Bearer " + jwtService
                .generateToken(OTHER_EMAIL).accessToken();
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
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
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
                        .header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(contact.getId()));
    }

    @Test
    void getContactById_returns200() throws Exception {

        mockMvc.perform(get("/api/contacts/{id}", contact.getId())
                        .header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Ali"));
    }

    @Test
    void updateContact_returns200() throws Exception {

        mockMvc.perform(put("/api/contacts/{id}", contact.getId())
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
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
                        .header(HttpHeaders.AUTHORIZATION, ownerToken))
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
    void invalidToken_returns401() throws Exception {

        mockMvc.perform(get("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getOtherUsersContact_returns404() throws Exception {

        mockMvc.perform(get("/api/contacts/{id}", contact.getId())
                        .header(HttpHeaders.AUTHORIZATION, otherToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateOtherUsersContact_returns404() throws Exception {

        mockMvc.perform(put("/api/contacts/{id}", contact.getId())
                        .header(HttpHeaders.AUTHORIZATION, otherToken)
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
                        .header(HttpHeaders.AUTHORIZATION, otherToken))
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
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidRequest))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.firstName").exists());
    }

    @Test
    void invalidContactId_returns400() throws Exception {

        mockMvc.perform(get("/api/contacts/abc")
                        .header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unauthenticatedWrite_returns401() throws Exception {

        mockMvc.perform(post("/api/contacts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isUnauthorized());

        assertEquals(1,
                contactRepository.findAllByUser_Id(owner.getId()).size());
    }

    @Test
    void nonexistentContact_returns404() throws Exception {

        mockMvc.perform(get("/api/contacts/{id}", Long.MAX_VALUE)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void basicAuthentication_isRejected() throws Exception {

        mockMvc.perform(get("/api/contacts")
                        .with(httpBasic(OWNER_EMAIL, PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void jwtAllowsContactWritesWithoutSession() throws Exception {

        var result = mockMvc.perform(post("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST))
                .andExpect(status().isCreated())
                .andReturn();

        assertNull(result.getRequest().getSession(false));

        String location = result.getResponse().getHeader("Location");

        assertNotNull(location);

        mockMvc.perform(get(location))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put(location)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST.replace(
                                "Developer", "Engineer")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Engineer"));

        mockMvc.perform(delete(location)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isNoContent());

        contactRepository.flush();

        assertEquals(1,
                contactRepository.findAllByUser_Id(owner.getId()).size());
    }
}