package com.example.qrticket.service;

import com.example.qrticket.dto.profile.ChangePasswordRequest;
import com.example.qrticket.dto.profile.ProfileResponse;
import com.example.qrticket.dto.profile.UpdateProfileRequest;
import com.example.qrticket.entity.User;
import com.example.qrticket.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class ProfileService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public ProfileService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public ProfileResponse getProfile(String email) {
        User user = getActiveUser(email);
        return ProfileResponse.fromEntity(user);
    }

    @Transactional
    public ProfileResponse updateProfile(String email, UpdateProfileRequest request) {
        User user = getActiveUser(email);

        String trimmedName = request.getName().trim();
        if (trimmedName.isEmpty()) {
            throw new IllegalArgumentException("Name is required");
        }

        user.setName(trimmedName);
        user.setUpdatedAt(LocalDateTime.now());

        User saved = userRepository.save(user);
        return ProfileResponse.fromEntity(saved);
    }

    @Transactional
    public void changePassword(String email, ChangePasswordRequest request) {
        User user = getActiveUser(email);

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }

        if (passwordEncoder.matches(request.getNewPassword(), user.getPassword())) {
            throw new IllegalArgumentException("New password must be different from current password");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setUpdatedAt(LocalDateTime.now());

        userRepository.save(user);
    }

    private User getActiveUser(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        if (!user.isActive()) {
            throw new AccessDeniedException("Your account is inactive");
        }

        return user;
    }
}
