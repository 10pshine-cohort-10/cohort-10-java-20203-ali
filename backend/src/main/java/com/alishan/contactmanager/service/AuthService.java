package com.alishan.contactmanager.service;

import com.alishan.contactmanager.dto.AuthResponse;
import com.alishan.contactmanager.dto.LoginRequest;
import com.alishan.contactmanager.dto.RegisterRequest;

public interface AuthService {

    void register(RegisterRequest request);

    AuthResponse login(LoginRequest request);
}