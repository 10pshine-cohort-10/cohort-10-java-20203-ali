package com.alishan.contactmanager.security;

import com.alishan.contactmanager.entity.User;
import com.alishan.contactmanager.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CustomUserDetailsServiceTest {

    private UserRepository userRepository;
    private CustomUserDetailsService service;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        service = new CustomUserDetailsService(userRepository);
    }

    private User createUser(String email, String passwordHash) {
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordHash);
        return user;
    }

    @Test
    void exactMatch_preservesOriginalAccountIdentity() {

        User first = createUser("Legacy@example.com", "hash-one");
        User second = createUser("legacy@example.com", "hash-two");

        when(userRepository.findByEmail("Legacy@example.com"))
                .thenReturn(Optional.of(first));

        when(userRepository.findByEmail("legacy@example.com"))
                .thenReturn(Optional.of(second));

        var firstResult = service.loadUserByUsername("Legacy@example.com");
        var secondResult = service.loadUserByUsername("legacy@example.com");

        assertEquals("Legacy@example.com", firstResult.getUsername());
        assertEquals("hash-one", firstResult.getPassword());

        assertEquals("legacy@example.com", secondResult.getUsername());
        assertEquals("hash-two", secondResult.getPassword());

        verify(userRepository, never()).findByEmailIgnoreCase(anyString());
    }

    @Test
    void uniqueCaseInsensitiveMatch_preservesStoredEmail() {

        User user = createUser("Legacy@example.com", "hash");

        when(userRepository.findByEmail("LEGACY@example.com"))
                .thenReturn(Optional.empty());

        when(userRepository.findByEmailIgnoreCase("LEGACY@example.com"))
                .thenReturn(Optional.of(user));

        var result = service.loadUserByUsername("LEGACY@example.com");

        assertEquals("Legacy@example.com", result.getUsername());
        assertEquals("hash", result.getPassword());
    }

    @Test
    void ambiguousCaseInsensitiveMatch_rejectsLogin() {

        String email = "LEGACY@example.com";

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.empty());

        when(userRepository.findByEmailIgnoreCase(email))
                .thenThrow(new IncorrectResultSizeDataAccessException(1, 2));

        var exception = assertThrows(
                UsernameNotFoundException.class,
                () -> service.loadUserByUsername(email));

        assertEquals("Invalid credentials", exception.getMessage());
    }

    @Test
    void unknownEmail_rejectsLogin() {

        String email = "unknown@example.com";

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.empty());

        when(userRepository.findByEmailIgnoreCase(email))
                .thenReturn(Optional.empty());

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.loadUserByUsername(email));
    }

    @Test
    void ambiguousOriginalLookup_rejectsLogin() {

        String email = "legacy@example.com";

        when(userRepository.findByEmail(email))
                .thenThrow(new IncorrectResultSizeDataAccessException(1, 2));

        assertThrows(
                UsernameNotFoundException.class,
                () -> service.loadUserByUsername(email));

        verify(userRepository, never()).findByEmailIgnoreCase(anyString());
    }
}