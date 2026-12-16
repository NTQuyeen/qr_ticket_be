package com.example.qrticket.service;

import com.example.qrticket.dto.admin.AdminUserResponse;
import com.example.qrticket.dto.admin.UpdateParticipantRequest;
import com.example.qrticket.entity.Role;
import com.example.qrticket.entity.User;
import com.example.qrticket.exception.DuplicateEmailException;
import com.example.qrticket.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AdminParticipantService {

    private final UserRepository userRepository;

    public AdminParticipantService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public List<AdminUserResponse> findAll() {
        return userRepository.findAll().stream()
                .filter(user -> user.getRole() == Role.PARTICIPANT)
                .map(AdminUserResponse::fromEntity)
                .toList();
    }

    public AdminUserResponse findById(Long id) {
        return AdminUserResponse.fromEntity(getParticipant(id));
    }

    @Transactional
    public AdminUserResponse update(
            Long id, UpdateParticipantRequest request) {

        User user = getParticipant(id);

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
        User user = getParticipant(id);

        if (!user.isActive()) {
            throw new IllegalArgumentException("Participant is already inactive");
        }

        user.setActive(false);
        user.setUpdatedAt(LocalDateTime.now());
        userRepository.save(user);
    }

    private User getParticipant(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Participant not found"));

        if (user.getRole() != Role.PARTICIPANT) {
            throw new IllegalArgumentException("User is not a participant");
        }

        return user;
    }
}