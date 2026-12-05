package com.example.backend.config;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SpaForwardingControllerTest {

    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new SpaForwardingController()).build();

    @ParameterizedTest
    @ValueSource(strings = {
            "/login",
            "/signup",
            "/admin",
            "/admin/users",
            "/organizer",
            "/organizer/details",
            "/setup",
            "/tournaments",
            "/tournaments/123e4567-e89b-12d3-a456-426614174000",
            "/view/tournament/123e4567-e89b-12d3-a456-426614174000",
            "/referee"
    })
    void spaRoutesForwardToIndexHtml(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void apiRoutesAreNotForwardedToIndexHtml() throws Exception {
        mockMvc.perform(get("/api/v1/tournaments"))
                .andExpect(status().isNotFound());
    }
}
