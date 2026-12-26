package com.example.qrticket.service;

import com.example.qrticket.dto.auth.LoginRequest;
import com.example.qrticket.entity.Role;
import com.example.qrticket.entity.User;
import com.example.qrticket.exception.GlobalExceptionHandler;
import com.example.qrticket.exception.InvalidCredentialsException;
import com.example.qrticket.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthAndExceptionHandlerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthService authService;

    @Test
    void login_inactiveAccountWithWrongPassword_returnsInvalidCredentialsNotDisabled() {
        User inactiveUser = new User();
        inactiveUser.setEmail("disabled@example.com");
        inactiveUser.setPassword("hashed");
        inactiveUser.setRole(Role.PARTICIPANT);
        inactiveUser.setActive(false);

        LoginRequest request = new LoginRequest();
        request.setEmail("disabled@example.com");
        request.setPassword("wrong-pass");

        when(userRepository.findByEmail("disabled@example.com")).thenReturn(Optional.of(inactiveUser));
        when(passwordEncoder.matches("wrong-pass", "hashed")).thenReturn(false);

        assertThrows(InvalidCredentialsException.class, () -> authService.login(request));
    }

    @Test
    void login_inactiveAccountWithValidPassword_throwsDisabledException() {
        User inactiveUser = new User();
        inactiveUser.setEmail("disabled@example.com");
        inactiveUser.setPassword("hashed");
        inactiveUser.setRole(Role.PARTICIPANT);
        inactiveUser.setActive(false);

        LoginRequest request = new LoginRequest();
        request.setEmail("disabled@example.com");
        request.setPassword("correct-pass");

        when(userRepository.findByEmail("disabled@example.com")).thenReturn(Optional.of(inactiveUser));
        when(passwordEncoder.matches("correct-pass", "hashed")).thenReturn(true);

        assertThrows(DisabledException.class, () -> authService.login(request));
    }

    @Test
    void globalExceptionHandler_hidesInternalErrorDetailsOnHttp500() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        ResponseEntity<Map<String, Object>> response = handler.handleOtherExceptions(
                new RuntimeException("SQLIntegrityConstraintViolationException: secret_table.col"));

        assertEquals(500, response.getStatusCode().value());
        assertEquals("An unexpected internal error occurred", response.getBody().get("message"));
        assertFalse(response.getBody().get("message").toString().contains("secret_table"));
    }

    @Test
    void globalExceptionHandler_mapsDataIntegrityViolationTo409WithoutSqlLeak() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        ResponseEntity<Map<String, Object>> response = handler.handleDataIntegrityViolation(
                new DataIntegrityViolationException("Duplicate entry 'x' for key 'uk_internal'"));

        assertEquals(409, response.getStatusCode().value());
        assertEquals("Operation could not be completed due to a data conflict", response.getBody().get("message"));
    }
}
