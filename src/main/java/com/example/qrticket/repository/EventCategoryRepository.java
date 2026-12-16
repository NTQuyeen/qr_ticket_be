package com.example.qrticket.repository;

import com.example.qrticket.entity.EventCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EventCategoryRepository
        extends JpaRepository<EventCategory, Long> {

    boolean existsByName(String name);

    Optional<EventCategory> findByName(String name);
}