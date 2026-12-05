package com.example.backend.user.service;

import com.example.backend.dto.PageResponse;
import com.example.backend.enums.Role;
import com.example.backend.user.dto.response.UserResponse;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface UserService {
    PageResponse<UserResponse> getUsers(Role role, String search, Pageable pageable, String actingUsername);

    List<UserResponse> getReferees(String actingUsername);

    UserResponse updateRole(UUID userId, Role newRole, String actingUsername);
}
