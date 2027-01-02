package com.alishan.contactmanager.controller;

import com.alishan.contactmanager.entity.Contact;
import com.alishan.contactmanager.entity.ContactEmail;
import com.alishan.contactmanager.entity.ContactPhone;
import com.alishan.contactmanager.entity.ContactLabel;
import com.alishan.contactmanager.entity.User;
import com.alishan.contactmanager.repository.ContactRepository;
import com.alishan.contactmanager.repository.UserRepository;
import com.alishan.contactmanager.security.JwtService;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ContactSearchIntegrationTest {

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

    @Autowired
    private EntityManager entityManager;

    private User owner;
    private User otherUser;
    private String ownerToken;

    @BeforeEach
    void setUp() {

        owner = createUser("search-owner@example.com");
        otherUser = createUser("search-other@example.com");

        ownerToken = "Bearer " + jwtService
                .generateToken(owner.getEmail())
                .accessToken();
    }

    private User createUser(String email) {

        User user = new User();
        user.setFirstName("Test");
        user.setLastName("User");
        user.setEmail(email);
        user.setPasswordHash(
                passwordEncoder.encode("SearchTestPassword123!"));

        return userRepository.saveAndFlush(user);
    }

    private Contact createContact(
            User user,
            String firstName,
            String lastName,
            String email,
            String phone) {

        Contact contact = new Contact();
        contact.setUser(user);
        contact.setFirstName(firstName);
        contact.setLastName(lastName);

        if (email != null) {

            ContactEmail contactEmail = new ContactEmail();
            contactEmail.setEmail(email);
            contactEmail.setLabel(ContactLabel.WORK);

            contact.addEmail(contactEmail);
        }

        if (phone != null) {

            ContactPhone contactPhone = new ContactPhone();
            contactPhone.setPhoneNumber(phone);
            contactPhone.setLabel(ContactLabel.PERSONAL);

            contact.addPhone(contactPhone);
        }

        return contactRepository.saveAndFlush(contact);
    }

    private ResultActions search(String query) throws Exception {

        entityManager.flush();
        entityManager.clear();

        return mockMvc.perform(get("/api/contacts")
                .header(HttpHeaders.AUTHORIZATION, ownerToken)
                .param("search", query));
    }

    @Test
    void searchByFirstName_isCaseInsensitive() throws Exception {

        createContact(owner, "Ali", "Arshad", null, null);
        createContact(owner, "Ahmed", "Khan", null, null);

        search("ALI")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].firstName")
                        .value("Ali"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void searchByLastName_returnsMatchingContacts() throws Exception {

        createContact(owner, "Ali", "Arshad", null, null);
        createContact(owner, "Ahmed", "Khan", null, null);

        search("arsh")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].lastName")
                        .value("Arshad"));
    }

    @Test
    void searchByFullName_returnsMatchingContact() throws Exception {

        createContact(owner, "Ali", "Arshad", null, null);
        createContact(owner, "Ali", "Khan", null, null);

        search("  ALI ARSHAD  ")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].lastName")
                        .value("Arshad"));
    }

    @Test
    void searchByEmail_returnsMatchingContact() throws Exception {

        createContact(owner, "Ali", "Arshad",
                "ali@company.com", null);

        createContact(owner, "Ahmed", "Khan",
                "ahmed@example.com", null);

        search("COMPANY.COM")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].firstName")
                        .value("Ali"));
    }

    @Test
    void searchByPhone_returnsMatchingContact() throws Exception {

        createContact(owner, "Ali", "Arshad",
                null, "+923001234567");

        createContact(owner, "Ahmed", "Khan",
                null, "+923219876543");

        search("300123")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].firstName")
                        .value("Ali"));
    }

    @Test
    void search_excludesOtherUsersContacts() throws Exception {

        createContact(owner, "Ali", "Owner",
                "shared@example.com", "+923001234567");

        createContact(otherUser, "Ali", "Other",
                "shared@example.com", "+923001234567");

        search("ali")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].lastName")
                        .value("Owner"))
                .andExpect(jsonPath("$.totalElements").value(1));

        search("shared@example.com")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].lastName")
                        .value("Owner"));

        search("300123")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].lastName")
                        .value("Owner"));
    }

    @Test
    void search_multipleMatchingFields_returnsContactOnlyOnce()
            throws Exception {

        Contact contact = createContact(
                owner, "Ali", "Arshad",
                "ali@example.com", null);

        ContactEmail secondEmail = new ContactEmail();
        secondEmail.setEmail("ali@company.com");
        secondEmail.setLabel(ContactLabel.PERSONAL);

        contact.addEmail(secondEmail);
        contactRepository.saveAndFlush(contact);

        search("ali")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].emails.length()")
                        .value(2));
    }

    @Test
    void search_noMatches_returnsEmptyPage() throws Exception {

        createContact(owner, "Ali", "Arshad", null, null);

        search("unmatched")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.totalPages").value(0));
    }

    @Test
    void search_wildcardsAreTreatedAsLiteralCharacters()
            throws Exception {

        createContact(owner, "100%", "Percent", null, null);
        createContact(owner, "A_B", "Underscore", null, null);
        createContact(owner, "A!B", "Exclamation", null, null);
        createContact(owner, "Normal", "Contact", null, null);

        search("%")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].firstName")
                        .value("100%"));

        search("_")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].firstName")
                        .value("A_B"));

        search("!")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].firstName")
                        .value("A!B"));
    }

    @Test
    void pagination_returnsCorrectMetadata() throws Exception {

        createContact(owner, "Ahmed", "Khan", null, null);
        createContact(owner, "Ali", "Arshad", null, null);
        createContact(owner, "Zain", "Ahmed", null, null);

        mockMvc.perform(get("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.first").value(true))
                .andExpect(jsonPath("$.last").value(false));

        mockMvc.perform(get("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .param("page", "1")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].firstName")
                        .value("Zain"))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true));
    }

    @Test
    void searchPagination_countsOnlyMatchingOwnedContacts()
            throws Exception {

        createContact(owner, "Ali", "One", null, null);
        createContact(owner, "Ali", "Two", null, null);
        createContact(owner, "Ahmed", "Three", null, null);
        createContact(otherUser, "Ali", "Four", null, null);

        mockMvc.perform(get("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .param("search", "ali")
                        .param("size", "1")
                        .param("page", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

@Test
void pagination_defaultSizeIsTwenty() throws Exception {

    for (int i = 0; i < 25; i++) {
        createContact(owner, "Contact" + i,
                "Test", null, null);
    }

    entityManager.flush();
    entityManager.clear();

    mockMvc.perform(get("/api/contacts")
                    .header(HttpHeaders.AUTHORIZATION, ownerToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(20))
            .andExpect(jsonPath("$.size").value(20))
            .andExpect(jsonPath("$.totalElements").value(25))
            .andExpect(jsonPath("$.totalPages").value(2));
}

    @Test
    void pagination_outOfRange_returnsEmptyContent() throws Exception {

        createContact(owner, "Ali", "Arshad", null, null);

        mockMvc.perform(get("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .param("page", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void sorting_descendingOrderIsCorrect() throws Exception {

        createContact(owner, "Ali", "Arshad", null, null);
        createContact(owner, "Zain", "Khan", null, null);
        createContact(owner, "Ahmed", "Ahmed", null, null);

        mockMvc.perform(get("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .param("sortBy", "firstName")
                        .param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].firstName")
                        .value("Zain"))
                .andExpect(jsonPath("$.content[1].firstName")
                        .value("Ali"))
                .andExpect(jsonPath("$.content[2].firstName")
                        .value("Ahmed"));
    }

    @Test
    void sorting_equalNamesUsesIdAsTieBreaker() throws Exception {

        Contact first = createContact(
                owner, "Ali", "One", null, null);

        Contact second = createContact(
                owner, "Ali", "Two", null, null);

        mockMvc.perform(get("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .param("size", "1")
                        .param("page", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id")
                        .value(first.getId()));

        mockMvc.perform(get("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .param("size", "1")
                        .param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id")
                        .value(second.getId()));
    }

    @Test
    void invalidPage_returns400() throws Exception {

        mockMvc.perform(get("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void invalidPageSize_returns400() throws Exception {

        for (String size : new String[]{"0", "-1", "101"}) {

            mockMvc.perform(get("/api/contacts")
                            .header(HttpHeaders.AUTHORIZATION, ownerToken)
                            .param("size", size))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));
        }
    }

    @Test
    void invalidSortField_returns400() throws Exception {

        mockMvc.perform(get("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .param("sortBy", "user.passwordHash"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void invalidSortDirection_returns400() throws Exception {

        mockMvc.perform(get("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .param("direction", "invalid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void oversizedSearch_returns400() throws Exception {

        search("a".repeat(101))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void nonNumericPage_returns400() throws Exception {

        mockMvc.perform(get("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .param("page", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void unauthenticatedSearch_returns401() throws Exception {

        mockMvc.perform(get("/api/contacts")
                        .param("search", "ali"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void pagination_maxIntegerPage_returns400() throws Exception {

        mockMvc.perform(get("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .param("page", "2147483647")
                        .param("size", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void pagination_maxSafePage_returnsEmptyLastPage() throws Exception {

        createContact(owner, "Ali", "Arshad", null, null);

        mockMvc.perform(get("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .param("page", "2147483646")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.page").value(2147483646))
                .andExpect(jsonPath("$.size").value(1))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.first").value(false))
                .andExpect(jsonPath("$.last").value(true));
    }
}