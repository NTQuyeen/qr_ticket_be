package com.example.qrticket.service;

import com.example.qrticket.dto.auth.LoginRequest;
import com.example.qrticket.dto.auth.RegisterRequest;
import com.example.qrticket.entity.Role;
import com.example.qrticket.entity.User;
import com.example.qrticket.exception.DuplicateEmailException;
import com.example.qrticket.exception.InvalidCredentialsException;
import com.example.qrticket.repository.UserRepository;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class AuthService {

        private final UserRepository userRepository;
        private final PasswordEncoder passwordEncoder;

        public AuthService(
                        UserRepository userRepository,
                        PasswordEncoder passwordEncoder) {
                this.userRepository = userRepository;
                this.passwordEncoder = passwordEncoder;
        }

        public User register(RegisterRequest request) {

                if (userRepository.existsByEmail(request.getEmail())) {
                        throw new DuplicateEmailException(
                                        "Email already exists");
                }

                User user = new User();

                user.setName(request.getName());
                user.setEmail(request.getEmail());
                user.setPassword(
                                passwordEncoder.encode(request.getPassword()));

                // Public registration can only create PARTICIPANT
                user.setRole(Role.PARTICIPANT);

                LocalDateTime now = LocalDateTime.now();

                user.setCreatedAt(now);
                user.setUpdatedAt(now);

                return userRepository.save(user);
        }

        public User login(LoginRequest request) {

                User user = userRepository.findByEmail(request.getEmail())
                                .orElseThrow(() -> new InvalidCredentialsException(
                                                "Invalid email or password"));

                // Verify password BEFORE checking active status to prevent account-status enumeration
                if (!passwordEncoder.matches(
                                request.getPassword(),
                                user.getPassword())) {
                        throw new InvalidCredentialsException(
                                        "Invalid email or password");
                }

                if (!user.isActive()) {
                        throw new DisabledException("User account is inactive");
                }

                return user;
        }
}