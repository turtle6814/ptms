package com.example.backend.auth.service;

import com.example.backend.admin.service.LocationResolver;
import com.example.backend.auth.dto.request.LoginRequest;
import com.example.backend.auth.dto.request.SignupRequest;
import com.example.backend.auth.dto.request.UpdateProfileRequest;
import com.example.backend.auth.dto.response.AuthResponse;
import com.example.backend.user.dto.response.UserResponse;

public interface AuthService {
    AuthResponse signup(SignupRequest request, LocationResolver.ResolvedLocation headerLocation);

    AuthResponse login(LoginRequest request, LocationResolver.ResolvedLocation headerLocation);

    UserResponse getCurrentUser(String username);

    UserResponse updateProfile(UpdateProfileRequest request, String username);
}
