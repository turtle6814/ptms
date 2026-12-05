package com.example.backend.auth.controller;

import com.example.backend.auth.dto.request.LoginRequest;
import com.example.backend.auth.dto.request.SignupRequest;
import com.example.backend.auth.dto.response.AuthResponse;
import com.example.backend.auth.service.AuthService;
import com.example.backend.security.RateLimiter;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthControllerTest {

    private final AuthService authService = mock(AuthService.class);
    private final RateLimiter rateLimiter = new RateLimiter();
    private final AuthController controller = new AuthController(authService, rateLimiter);

    @Test
    void separatesLoginAndSignupRateLimitBucketsPerIp() {
        when(authService.login(any(), any())).thenReturn(new AuthResponse());
        when(authService.signup(any(), any())).thenReturn(new AuthResponse());

        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRemoteAddr("203.0.113.10");

        for (int i = 0; i < 5; i++) {
            LoginRequest login = new LoginRequest();
            login.setPhoneNumber("090000000" + i);
            login.setPassword("secret123");
            assertDoesNotThrow(() -> controller.login(login, req));
        }

        // 6th login from same IP is rate-limited
        LoginRequest sixthLogin = new LoginRequest();
        sixthLogin.setPhoneNumber("0900000099");
        sixthLogin.setPassword("secret123");
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> controller.login(sixthLogin, req));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());

        // Signup from the same IP still has its own independent budget
        SignupRequest signup = new SignupRequest();
        signup.setUsername("newuser");
        signup.setPhoneNumber("0911111111");
        signup.setPassword("Password@1");
        assertDoesNotThrow(() -> controller.signup(signup, req));
    }

    @Test
    void rateLimitsDistributedLoginAttemptsAgainstSamePhone() {
        when(authService.login(any(), any())).thenReturn(new AuthResponse());

        for (int i = 0; i < 5; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest();
            req.setRemoteAddr("198.51.100." + (i + 1));
            LoginRequest login = new LoginRequest();
            login.setPhoneNumber(i % 2 == 0 ? "0912-345-678" : "0912345678");
            login.setPassword("wrong");
            assertDoesNotThrow(() -> controller.login(login, req));
        }

        MockHttpServletRequest sixthReq = new MockHttpServletRequest();
        sixthReq.setRemoteAddr("198.51.100.99");
        LoginRequest sixthLogin = new LoginRequest();
        sixthLogin.setPhoneNumber("0912 345 678");
        sixthLogin.setPassword("wrong");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> controller.login(sixthLogin, sixthReq));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatusCode());
    }
}
