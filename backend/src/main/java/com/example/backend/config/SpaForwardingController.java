package com.example.backend.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Forwards React Router SPA paths to {@code /index.html} in single-container production
 * deployments where Vite's built assets are packaged into {@code classpath:/static}.
 * Must stay aligned with the SPA route matchers permitted in {@link SecurityConfig}.
 */
@Controller
public class SpaForwardingController {

    @GetMapping({
            "/login",
            "/signup",
            "/admin",
            "/admin/{*path}",
            "/organizer",
            "/organizer/{*path}",
            "/setup",
            "/setup/{*path}",
            "/tournaments",
            "/tournaments/{*path}",
            "/view/{*path}",
            "/referee",
            "/referee/{*path}"
    })
    public String forwardToIndex() {
        return "forward:/index.html";
    }
}
