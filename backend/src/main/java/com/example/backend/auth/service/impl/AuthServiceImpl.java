package com.example.backend.auth.service.impl;

import com.example.backend.admin.service.LocationResolver;
import com.example.backend.auth.dto.request.LoginRequest;
import com.example.backend.auth.dto.request.SignupRequest;
import com.example.backend.auth.dto.request.UpdateProfileRequest;
import com.example.backend.auth.dto.response.AuthResponse;
import com.example.backend.auth.service.AuthService;
import com.example.backend.exception.UnauthorizedException;
import com.example.backend.exception.UserAlreadyExistsException;
import com.example.backend.security.JwtUtils;
import com.example.backend.user.dto.response.UserResponse;
import com.example.backend.user.entity.User;
import com.example.backend.user.mapper.UserMapper;
import com.example.backend.user.repository.UserRepository;
import com.example.backend.utils.PhoneNumberNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final UserMapper userMapper;

    @Override
    @Transactional
    public AuthResponse signup(SignupRequest request, LocationResolver.ResolvedLocation headerLocation) {
        String username = request.getUsername().trim();
        String phoneNumber = PhoneNumberNormalizer.normalize(request.getPhoneNumber());

        if (userRepository.existsByUsername(username)
                || userRepository.existsByPhoneNumber(phoneNumber)) {
            throw new UserAlreadyExistsException("Username or phone number is already registered");
        }

        String country = normalizeOptional(request.getCountry());
        String city = normalizeOptional(request.getCity());
        if (country == null && headerLocation != null) {
            country = headerLocation.country();
            if (city == null) {
                city = headerLocation.city();
            }
        }

        User user = new User();
        user.setUsername(username);
        user.setPhoneNumber(phoneNumber);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setCountry(country);
        user.setCity(city);
        user.setLastActiveAt(LocalDateTime.now());

        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new UserAlreadyExistsException("Username or phone number is already registered");
        }

        return authenticate(user, request.getPassword());
    }

    @Override
    @Transactional
    public AuthResponse login(LoginRequest request, LocationResolver.ResolvedLocation headerLocation) {
        String phoneNumber = PhoneNumberNormalizer.normalize(request.getPhoneNumber());

        // Phone-number lookup first because AuthenticationManager authenticates by username
        User user = userRepository.findByPhoneNumber(phoneNumber)
                .orElseThrow(() -> new BadCredentialsException("Invalid phone number or password"));

        AuthResponse response = authenticate(user, request.getPassword());

        user.setLastActiveAt(LocalDateTime.now());
        if (user.getCountry() == null && headerLocation != null) {
            user.setCountry(headerLocation.country());
            if (user.getCity() == null) {
                user.setCity(headerLocation.city());
            }
        }
        userRepository.save(user);
        response.setUser(userMapper.toResponse(user));

        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UnauthorizedException("User not found"));
        return userMapper.toResponse(user);
    }

    @Override
    @Transactional
    public UserResponse updateProfile(UpdateProfileRequest request, String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UnauthorizedException("User not found"));

        if (request.getCountry() != null) {
            user.setCountry(normalizeOptional(request.getCountry()));
        }
        if (request.getCity() != null) {
            user.setCity(normalizeOptional(request.getCity()));
        }
        user.setLastActiveAt(LocalDateTime.now());
        return userMapper.toResponse(userRepository.save(user));
    }

    private AuthResponse authenticate(User user, String rawPassword) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(user.getUsername(), rawPassword));

            String jwt = jwtUtils.generateJwtToken(authentication);

            AuthResponse response = new AuthResponse();
            response.setToken(jwt);
            response.setUser(userMapper.toResponse(user));

            return response;
        } catch (AuthenticationException ex) {
            throw new BadCredentialsException("Invalid phone number or password");
        }
    }

    private String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}