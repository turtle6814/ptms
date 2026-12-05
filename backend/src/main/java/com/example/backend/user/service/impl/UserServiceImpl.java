package com.example.backend.user.service.impl;

import com.example.backend.dto.PageResponse;
import com.example.backend.enums.Role;
import com.example.backend.event.repository.EventRefereeRepository;
import com.example.backend.exception.ForbiddenException;
import com.example.backend.exception.NotFoundException;
import com.example.backend.exception.ValidationException;
import com.example.backend.user.dto.response.UserResponse;
import com.example.backend.user.entity.User;
import com.example.backend.user.mapper.UserMapper;
import com.example.backend.user.repository.UserRepository;
import com.example.backend.user.service.UserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final EventRefereeRepository eventRefereeRepository;
    private final UserMapper userMapper;

    public UserServiceImpl(UserRepository userRepository, EventRefereeRepository eventRefereeRepository,
                           UserMapper userMapper) {
        this.userRepository = userRepository;
        this.eventRefereeRepository = eventRefereeRepository;
        this.userMapper = userMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> getUsers(Role role, String search, Pageable pageable, String actingUsername) {
        requireAdmin(actingUsername);
        String pattern = (search == null || search.isBlank()) ? "" : "%" + search.trim().toLowerCase() + "%";
        Page<UserResponse> page = userRepository.findFiltered(role, pattern, pageable)
                .map(userMapper::toResponse);
        return PageResponse.from(page);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> getReferees(String actingUsername) {
        User actor = findByUsername(actingUsername);
        if (actor.getRole() != Role.ORGANIZER && actor.getRole() != Role.ADMIN) {
            throw new ForbiddenException("Only organizers or admins can view referees");
        }
        return userRepository.findByRole(Role.REFEREE).stream()
                .map(userMapper::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public UserResponse updateRole(UUID userId, Role newRole, String actingUsername) {
        User actor = findByUsername(actingUsername);
        if (actor.getRole() != Role.ADMIN) {
            throw new ForbiddenException("Only admins can change a user's role");
        }
        User target = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User not found"));
        if (target.getUsername().equals(actingUsername)) {
            throw new ValidationException("Cannot change your own role");
        }
        Role previousRole = target.getRole();
        target.setRole(newRole);
        User saved = userRepository.save(target);

        if (previousRole == Role.REFEREE && newRole != Role.REFEREE) {
            eventRefereeRepository.deleteByRefereeId(userId);
        }

        return userMapper.toResponse(saved);
    }

    private void requireAdmin(String username) {
        if (findByUsername(username).getRole() != Role.ADMIN) {
            throw new ForbiddenException("Only admins can perform this action");
        }
    }

    private User findByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found"));
    }
}
