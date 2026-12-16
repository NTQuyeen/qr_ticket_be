package com.example.qrticket.config;

import com.example.qrticket.entity.Role;
import com.example.qrticket.entity.User;
import com.example.qrticket.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initializeAdmin(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${admin.seed.name}") String adminName,
            @Value("${admin.seed.email}") String adminEmail,
            @Value("${admin.seed.password}") String adminPassword
    ) {
        return args -> {

            if (userRepository.existsByEmail(adminEmail)) {
                return;
            }

            User admin = new User();

            admin.setName(adminName);
            admin.setEmail(adminEmail);
            admin.setPassword(passwordEncoder.encode(adminPassword));
            admin.setRole(Role.ADMIN);

            LocalDateTime now = LocalDateTime.now();
            admin.setCreatedAt(now);
            admin.setUpdatedAt(now);

            userRepository.save(admin);

            System.out.println("========================================");
            System.out.println("Initial ADMIN account created");
            System.out.println("Email: " + adminEmail);
            System.out.println("========================================");
        };
    }
}