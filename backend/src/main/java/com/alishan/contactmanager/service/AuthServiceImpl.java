package com.alishan.contactmanager.service;

import com.alishan.contactmanager.dto.AuthResponse;
import com.alishan.contactmanager.dto.LoginRequest;
import com.alishan.contactmanager.dto.RegisterRequest;
import com.alishan.contactmanager.entity.User;
import com.alishan.contactmanager.exception.DuplicateResourceException;
import com.alishan.contactmanager.repository.UserRepository;
import com.alishan.contactmanager.security.JwtService;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthServiceImpl(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Override
    @Transactional
    public void register(RegisterRequest request) {

        validatePasswordLength(request.password());

        String email = normalizeEmail(request.email());
        String phone = normalizePhone(request.phone());

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException(
                    "Account already exists");
        }

        if (phone != null
                && (userRepository.existsByPhone(phone)
                || userRepository.existsByPhone(phone.substring(1)))) {

            throw new DuplicateResourceException(
                    "Account already exists");
        }

        User user = new User();

        user.setFirstName(request.firstName().strip());
        user.setLastName(request.lastName().strip());
        user.setEmail(email);
        user.setPhone(phone);
        user.setPasswordHash(
                passwordEncoder.encode(request.password()));

        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateResourceException(
                    "Account could not be registered");
        }
    }

    @Override
    public AuthResponse login(LoginRequest request) {

        validatePasswordLength(request.password());

        var authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        request.email(), request.password()));

        return jwtService.generateToken(authentication.getName());
    }

    private String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private String normalizePhone(String phone) {

        if (phone == null) {
            return null;
        }

        return phone.startsWith("+")
                ? phone
                : "+" + phone;
    }

    private void validatePasswordLength(String password) {

        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password must not exceed 72 bytes");
        }
    }
}