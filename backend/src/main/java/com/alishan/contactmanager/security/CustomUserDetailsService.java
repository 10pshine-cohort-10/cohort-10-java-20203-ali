package com.alishan.contactmanager.security;

import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.alishan.contactmanager.repository.UserRepository;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {

        try {
            var user = userRepository.findByEmail(email)
                    .or(() -> userRepository.findByEmailIgnoreCase(email))
                    .orElseThrow(() ->
                            new UsernameNotFoundException("Invalid credentials"));

            return User.withUsername(user.getEmail())
                    .password(user.getPasswordHash())
                    .roles("USER")
                    .build();

        } catch (IncorrectResultSizeDataAccessException exception) {
            throw new UsernameNotFoundException("Invalid credentials");
        }
    }
}