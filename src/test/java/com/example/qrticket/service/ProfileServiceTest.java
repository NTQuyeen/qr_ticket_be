package com.example.qrticket.service;

import com.example.qrticket.dto.profile.ChangePasswordRequest;
import com.example.qrticket.dto.profile.ProfileResponse;
import com.example.qrticket.dto.profile.UpdateProfileRequest;
import com.example.qrticket.entity.Role;
import com.example.qrticket.entity.User;
import com.example.qrticket.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private ProfileService profileService;

    private User activeUser;

    @BeforeEach
    void setUp() {
        activeUser = new User();
        activeUser.setId(1L);
        activeUser.setName("Nguyen Van A");
        activeUser.setEmail("user@example.com");
        activeUser.setPassword("encoded-old-password");
        activeUser.setRole(Role.PARTICIPANT);
        activeUser.setActive(true);
        activeUser.setCreatedAt(LocalDateTime.of(2026, 1, 1, 10, 0));
        activeUser.setUpdatedAt(LocalDateTime.of(2026, 1, 1, 10, 0));
    }

    @Test
    void getProfile_returnsProfileForActiveUser() {
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(activeUser));

        ProfileResponse response = profileService.getProfile("user@example.com");

        assertEquals(1L, response.getId());
        assertEquals("Nguyen Van A", response.getName());
        assertEquals("user@example.com", response.getEmail());
        assertEquals("PARTICIPANT", response.getRole());
        assertTrue(response.isActive());
    }

    @Test
    void getProfile_throwsAccessDeniedForInactiveUser() {
        activeUser.setActive(false);
        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(activeUser));

        assertThrows(AccessDeniedException.class, () -> profileService.getProfile("user@example.com"));
    }

    @Test
    void updateProfile_trimsNameAndSaves() {
        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setName("  Tran Thi B  ");

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(activeUser));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProfileResponse response = profileService.updateProfile("user@example.com", request);

        assertEquals("Tran Thi B", response.getName());
        verify(userRepository).save(activeUser);
    }

    @Test
    void changePassword_succeedsWhenCurrentPasswordMatchesAndNewPasswordDiffers() {
        ChangePasswordRequest request = new ChangePasswordRequest();
        request.setCurrentPassword("old123");
        request.setNewPassword("new456");

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(activeUser));
        when(passwordEncoder.matches("old123", "encoded-old-password")).thenReturn(true);
        when(passwordEncoder.matches("new456", "encoded-old-password")).thenReturn(false);
        when(passwordEncoder.encode("new456")).thenReturn("encoded-new-password");

        profileService.changePassword("user@example.com", request);

        assertEquals("encoded-new-password", activeUser.getPassword());
        verify(userRepository).save(activeUser);
    }

    @Test
    void changePassword_throwsWhenCurrentPasswordIsIncorrect() {
        ChangePasswordRequest request = new ChangePasswordRequest();
        request.setCurrentPassword("wrong");
        request.setNewPassword("new456");

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(activeUser));
        when(passwordEncoder.matches("wrong", "encoded-old-password")).thenReturn(false);

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> profileService.changePassword("user@example.com", request));

        assertEquals("Current password is incorrect", ex.getMessage());
        verify(userRepository, never()).save(any());
    }

    @Test
    void changePassword_throwsWhenNewPasswordEqualsCurrentPassword() {
        ChangePasswordRequest request = new ChangePasswordRequest();
        request.setCurrentPassword("old123");
        request.setNewPassword("old123");

        when(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(activeUser));
        when(passwordEncoder.matches("old123", "encoded-old-password")).thenReturn(true);

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> profileService.changePassword("user@example.com", request));

        assertEquals("New password must be different from current password", ex.getMessage());
        verify(userRepository, never()).save(any());
    }
}
