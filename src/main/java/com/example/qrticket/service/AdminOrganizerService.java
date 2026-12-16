package com.example.qrticket.service;

import com.example.qrticket.dto.admin.AdminUserResponse;
import com.example.qrticket.dto.admin.CreateOrganizerRequest;
import com.example.qrticket.dto.admin.UpdateOrganizerRequest;
import com.example.qrticket.entity.Role;
import com.example.qrticket.entity.User;
import com.example.qrticket.exception.DuplicateEmailException;
import com.example.qrticket.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AdminOrganizerService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminOrganizerService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User create(CreateOrganizerRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateEmailException("Email already exists");
        }

        User organizer = new User();
        organizer.setName(request.getName());
        organizer.setEmail(request.getEmail());
        organizer.setPassword(passwordEncoder.encode(request.getPassword()));
        organizer.setRole(Role.ORGANIZER);
        organizer.setActive(true);

        LocalDateTime now = LocalDateTime.now();
        organizer.setCreatedAt(now);
        organizer.setUpdatedAt(now);

        return userRepository.save(organizer);
    }

    public List<AdminUserResponse> findAll() {
        return userRepository.findAll().stream()
                .filter(user -> user.getRole() == Role.ORGANIZER)
                .map(AdminUserResponse::fromEntity)
                .toList();
    }

    public AdminUserResponse findById(Long id) {
        return AdminUserResponse.fromEntity(getOrganizer(id));
    }

    @Transactional
    public AdminUserResponse update(
            Long id, UpdateOrganizerRequest request) {

        User user = getOrganizer(id);

        userRepository.findByEmail(request.getEmail())
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new DuplicateEmailException("Email already exists");
                });

        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setUpdatedAt(LocalDateTime.now());

        return AdminUserResponse.fromEntity(userRepository.save(user));
    }

    @Transactional
    public void deactivate(Long id) {
        User user = getOrganizer(id);

        if (!user.isActive()) {
            throw new IllegalArgumentException("Organizer is already inactive");
        }

        user.setActive(false);
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
    }

    private User getOrganizer(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Organizer not found"));

        if (user.getRole() != Role.ORGANIZER) {
            throw new IllegalArgumentException("User is not an organizer");
        }

        return user;
    }
}   