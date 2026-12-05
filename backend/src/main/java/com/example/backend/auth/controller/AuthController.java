package com.example.backend.auth.controller;

import com.example.backend.admin.service.LocationResolver;
import com.example.backend.auth.dto.request.LoginRequest;
import com.example.backend.auth.dto.request.SignupRequest;
import com.example.backend.auth.dto.request.UpdateProfileRequest;
import com.example.backend.auth.dto.response.AuthResponse;
import com.example.backend.auth.service.AuthService;
import com.example.backend.dto.ApiResponse;
import com.example.backend.security.RateLimiter;
import com.example.backend.user.dto.response.UserResponse;
import com.example.backend.utils.PhoneNumberNormalizer;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final RateLimiter rateLimiter;

    @PostMapping("/signup")
    public ResponseEntity<ApiResponse<AuthResponse>> signup(@Valid @RequestBody SignupRequest request,
            HttpServletRequest httpRequest) {
        rateLimiter.allowOrThrow("signup:ip:" + clientIp(httpRequest));
        AuthResponse response = authService.signup(request, LocationResolver.resolveFromHeaders(httpRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {
        rateLimiter.allowOrThrow("login:ip:" + clientIp(httpRequest));
        String normalizedPhone = PhoneNumberNormalizer.normalize(request.getPhoneNumber());
        if (normalizedPhone != null && !normalizedPhone.isEmpty()) {
            rateLimiter.allowOrThrow("login:phone:" + normalizedPhone);
        }
        AuthResponse response = authService.login(request, LocationResolver.resolveFromHeaders(httpRequest));
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> getCurrentUser(Authentication authentication) {
        UserResponse user = authService.getCurrentUser(authentication.getName());
        return ResponseEntity.ok(ApiResponse.success(user));
    }

    @PatchMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> updateProfile(@Valid @RequestBody UpdateProfileRequest request,
            Authentication authentication) {
        UserResponse user = authService.updateProfile(request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success(user));
    }

    private String clientIp(HttpServletRequest request) {
        String addr = request.getRemoteAddr();
        return (addr == null || addr.isBlank()) ? "unknown" : addr;
    }
}
