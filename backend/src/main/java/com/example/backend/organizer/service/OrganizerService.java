package com.example.backend.organizer.service;

import com.example.backend.organizer.dto.response.OrganizerDashboardResponse;

public interface OrganizerService {
    OrganizerDashboardResponse getDashboard(String actingUsername);
}
