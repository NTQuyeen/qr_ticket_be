package com.example.qrticket.repository;

import com.example.qrticket.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import com.example.qrticket.entity.Role;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    long countByRole(Role role);

    long countByRoleAndActiveTrue(Role role);
}