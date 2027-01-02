package com.alishan.contactmanager.controller;

import com.alishan.contactmanager.entity.Contact;
import com.alishan.contactmanager.entity.User;
import com.alishan.contactmanager.repository.ContactRepository;
import com.alishan.contactmanager.repository.UserRepository;
import com.alishan.contactmanager.security.JwtService;
import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthControllerIntegrationTest {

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
    private JwtEncoder jwtEncoder;

    @Autowired
    private JwtDecoder jwtDecoder;

    private static final AtomicInteger IP_SEQUENCE =
            new AtomicInteger();

    private String clientIp;

    private static final String EMAIL = "auth@example.com";
    private static final String PASSWORD = "SecurePassword123!";

    private static final String REGISTER_REQUEST = """
            {
                "firstName": "Ali",
                "lastName": "Arshad",
                "email": "auth@example.com",
                "phone": "+923001234567",
                "password": "SecurePassword123!"
            }
            """;

    private static final String LOGIN_REQUEST = """
            {
                "email": "auth@example.com",
                "password": "SecurePassword123!"
            }
            """;

    @BeforeEach
    void setUp() {
        clientIp = "192.0.2." + IP_SEQUENCE.incrementAndGet();
    }

    private MockHttpServletRequestBuilder authPost(
            String path, String body) {

        return post(path)
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    request.setServletPath(path);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
    }

    private void registerUser() throws Exception {

        mockMvc.perform(authPost(
                        "/api/auth/register", REGISTER_REQUEST))
                .andExpect(status().isCreated());
    }

    private String encodeToken(JwtClaimsSet claims) {

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims))
                .getTokenValue();
    }

    private void assertRejectedToken(String token)
            throws Exception {

        mockMvc.perform(get("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void register_returns201AndHashesPassword() throws Exception {

        registerUser();

        User user = userRepository.findByEmail(EMAIL)
                .orElseThrow();

        assertEquals("Ali", user.getFirstName());
        assertNotEquals(PASSWORD, user.getPasswordHash());

        assertTrue(passwordEncoder.matches(
                PASSWORD, user.getPasswordHash()));
    }

    @Test
    void duplicateEmail_returns409() throws Exception {

        registerUser();

        mockMvc.perform(authPost(
                        "/api/auth/register",
                        REGISTER_REQUEST.replace(
                                "+923001234567",
                                "+923009876543")))
                .andExpect(status().isConflict());
    }

    @Test
    void duplicatePhone_returns409() throws Exception {

        registerUser();

        mockMvc.perform(authPost(
                        "/api/auth/register",
                        REGISTER_REQUEST.replace(
                                EMAIL, "another@example.com")))
                .andExpect(status().isConflict());
    }

    @Test
    void invalidEmail_returns400() throws Exception {

        mockMvc.perform(authPost(
                        "/api/auth/register",
                        REGISTER_REQUEST.replace(
                                EMAIL, "invalid-email")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    @Test
    void weakPassword_returns400() throws Exception {

        mockMvc.perform(authPost(
                        "/api/auth/register",
                        REGISTER_REQUEST.replace(
                                PASSWORD, "123")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void oversizedPasswordInBytes_returns400() throws Exception {

        String oversizedPassword = "\u00E9".repeat(40);

        mockMvc.perform(authPost(
                        "/api/auth/register",
                        REGISTER_REQUEST.replace(
                                PASSWORD, oversizedPassword)))
                .andExpect(status().isBadRequest());

        assertFalse(userRepository.existsByEmail(EMAIL));
    }

    @Test
    void registrationNormalizesEmail() throws Exception {

        mockMvc.perform(authPost(
                        "/api/auth/register",
                        REGISTER_REQUEST.replace(
                                EMAIL, "AUTH@EXAMPLE.COM")))
                .andExpect(status().isCreated());

        assertTrue(userRepository.existsByEmail(EMAIL));
    }

    @Test
    void login_returnsValidJwt() throws Exception {

        registerUser();

        var result = mockMvc.perform(authPost(
                        "/api/auth/login", LOGIN_REQUEST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(1800))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(header().string(
                        HttpHeaders.CACHE_CONTROL,
                        containsString("no-store")))
                .andExpect(header().string(
                        "Pragma", "no-cache"))
                .andReturn();

        String token = JsonPath.read(
                result.getResponse().getContentAsString(),
                "$.accessToken");

        assertNull(result.getRequest().getSession(false));

        mockMvc.perform(get("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0));
    }

    @Test
    void loginNormalizesEmail() throws Exception {

        registerUser();

        mockMvc.perform(authPost(
                        "/api/auth/login",
                        LOGIN_REQUEST.replace(
                                EMAIL, "AUTH@EXAMPLE.COM")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
    }

    @Test
    void incorrectPassword_returns401() throws Exception {

        registerUser();

        mockMvc.perform(authPost(
                        "/api/auth/login",
                        LOGIN_REQUEST.replace(
                                PASSWORD, "WrongPassword123!")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message")
                        .value("Invalid credentials"))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @Test
    void unknownAccount_returns401() throws Exception {

        mockMvc.perform(authPost(
                        "/api/auth/login", LOGIN_REQUEST))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message")
                        .value("Invalid credentials"))
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @Test
    void expiredToken_returns401() throws Exception {

        registerUser();

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("contact-manager")
                .subject(EMAIL)
                .issuedAt(now.minusSeconds(3600))
                .expiresAt(now.minusSeconds(300))
                .build();

        assertRejectedToken(encodeToken(claims));
    }

    @Test
    void tamperedToken_returns401() throws Exception {

        registerUser();

        String token = jwtService.generateToken(EMAIL)
                .accessToken();

        String[] parts = token.split("\\.");

        String signature = parts[2];

        char replacement = signature.charAt(0) == 'A'
                ? 'B' : 'A';

        String tamperedToken = parts[0] + "." + parts[1] + "."
                + replacement + signature.substring(1);

        assertRejectedToken(tamperedToken);
    }

    @Test
    void wrongIssuerToken_returns401() throws Exception {

        registerUser();

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("untrusted-issuer")
                .subject(EMAIL)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(1800))
                .build();

        assertRejectedToken(encodeToken(claims));
    }

    @Test
    void missingExpiration_returns401() throws Exception {

        registerUser();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("contact-manager")
                .subject(EMAIL)
                .issuedAt(Instant.now())
                .build();

        assertRejectedToken(encodeToken(claims));
    }

    @Test
    void missingSubject_returns401() throws Exception {

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("contact-manager")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(1800))
                .build();

        assertRejectedToken(encodeToken(claims));
    }

    @Test
    void blankSubject_returns401() throws Exception {

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("contact-manager")
                .subject(" ")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(1800))
                .build();

        assertRejectedToken(encodeToken(claims));
    }

    @Test
    void loginRateLimit_returns429AfterFiveRequests()
            throws Exception {

        registerUser();

        String invalidLogin = LOGIN_REQUEST.replace(
                PASSWORD, "WrongPassword123!");

        for (int i = 0; i < 5; i++) {

            mockMvc.perform(authPost(
                            "/api/auth/login", invalidLogin))
                    .andExpect(status().isUnauthorized());
        }

        mockMvc.perform(authPost(
                        "/api/auth/login", invalidLogin))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(
                        HttpHeaders.RETRY_AFTER, "60"))
                .andExpect(jsonPath("$.status").value(429));

        // Another IP must not inherit the blocked IP's limit.
        clientIp = "192.0.2." + IP_SEQUENCE.incrementAndGet();

        mockMvc.perform(authPost(
                        "/api/auth/login", LOGIN_REQUEST))
                .andExpect(status().isOk());
    }

    @Test
    void registrationRateLimit_returns429AfterThreeRequests()
            throws Exception {

        String invalidRequest = REGISTER_REQUEST.replace(
                EMAIL, "invalid-email");

        for (int i = 0; i < 3; i++) {

            mockMvc.perform(authPost(
                            "/api/auth/register", invalidRequest))
                    .andExpect(status().isBadRequest());
        }

        mockMvc.perform(authPost(
                        "/api/auth/register", REGISTER_REQUEST))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(
                        HttpHeaders.RETRY_AFTER, "60"))
                .andExpect(jsonPath("$.status").value(429));

        assertFalse(userRepository.existsByEmail(EMAIL));

        clientIp = "192.0.2." + IP_SEQUENCE.incrementAndGet();

        registerUser();

        assertTrue(userRepository.existsByEmail(EMAIL));
    }

    private User saveLegacyUser(String email, String phone) {

        User user = new User();
        user.setFirstName("Legacy");
        user.setLastName("Owner");
        user.setEmail(email);
        user.setPhone(phone);
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));

        return userRepository.saveAndFlush(user);
    }

    private String loginAndGetToken(String email) throws Exception {

        var result = mockMvc.perform(authPost(
                        "/api/auth/login",
                        LOGIN_REQUEST.replace(EMAIL, email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();

        return JsonPath.read(
                result.getResponse().getContentAsString(),
                "$.accessToken");
    }

    @Test
    void legacyMixedCaseAccountRetainsContactOwnership()
            throws Exception {

        String storedEmail = "Owner@Example.com";
        User owner = saveLegacyUser(storedEmail, null);

        Contact contact = new Contact();
        contact.setUser(owner);
        contact.setFirstName("Existing");
        contact.setLastName("Contact");
        contact = contactRepository.saveAndFlush(contact);

        String token = loginAndGetToken("owner@example.com");

        assertEquals(storedEmail, jwtDecoder.decode(token).getSubject());

        mockMvc.perform(get("/api/contacts/" + contact.getId())
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Existing"))
                .andExpect(jsonPath("$.lastName").value("Contact"));

        assertEquals(owner.getId(),
                userRepository.findByEmail(storedEmail)
                        .orElseThrow().getId());
    }

    @Test
    void legacyEmailSyntaxCanStillAuthenticate() throws Exception {

        String legacyEmail = "legacy-owner";
        saveLegacyUser(legacyEmail, null);

        String token = loginAndGetToken(legacyEmail);

        assertEquals(legacyEmail, jwtDecoder.decode(token).getSubject());

        mockMvc.perform(get("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void legacyMixedCaseEmailCannotBeRegisteredAgain()
            throws Exception {

        saveLegacyUser("AUTH@EXAMPLE.COM", null);

        mockMvc.perform(authPost(
                        "/api/auth/register", REGISTER_REQUEST))
                .andExpect(status().isConflict());
    }

    @Test
    void registrationWithoutPlusStoresCanonicalPhone()
            throws Exception {

        mockMvc.perform(authPost(
                        "/api/auth/register",
                        REGISTER_REQUEST.replace(
                                "+923001234567", "923001234567")))
                .andExpect(status().isCreated());

        User user = userRepository.findByEmail(EMAIL).orElseThrow();

        assertEquals("+923001234567", user.getPhone());

        mockMvc.perform(authPost(
                        "/api/auth/register",
                        REGISTER_REQUEST.replace(
                                EMAIL, "another@example.com")))
                .andExpect(status().isConflict());
    }

    @Test
    void canonicalPhoneRejectsRegistrationWithoutPlus()
            throws Exception {

        registerUser();

        mockMvc.perform(authPost(
                        "/api/auth/register",
                        REGISTER_REQUEST
                                .replace(EMAIL, "another@example.com")
                                .replace("+923001234567", "923001234567")))
                .andExpect(status().isConflict());
    }

    @Test
    void legacyPhoneWithoutPlusRejectsCanonicalDuplicate()
            throws Exception {

        saveLegacyUser("legacy@example.com", "923001234567");

        mockMvc.perform(authPost(
                        "/api/auth/register", REGISTER_REQUEST))
                .andExpect(status().isConflict());
    }
}