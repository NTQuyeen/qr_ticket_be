package com.example.qrticket.service;

import com.example.qrticket.dto.category.CategoryRequest;
import com.example.qrticket.entity.EventCategory;
import com.example.qrticket.exception.CategoryNotFoundException;
import com.example.qrticket.exception.DuplicateCategoryException;
import com.example.qrticket.repository.EventCategoryRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class CategoryService {

    private final EventCategoryRepository categoryRepository;

    public CategoryService(
            EventCategoryRepository categoryRepository
    ) {
        this.categoryRepository = categoryRepository;
    }

    public EventCategory create(CategoryRequest request) {

        if (categoryRepository.existsByName(request.getName())) {
            throw new DuplicateCategoryException(
                    "Category name already exists"
            );
        }

        EventCategory category = new EventCategory();

        category.setName(request.getName());
        category.setDescription(request.getDescription());
        category.setCreatedAt(LocalDateTime.now());

        return categoryRepository.save(category);
    }

    public List<EventCategory> findAll() {
        return categoryRepository.findAll();
    }

    public EventCategory findById(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() ->
                        new CategoryNotFoundException(
                                "Category not found with id: " + id
                        )
                );
    }

    public EventCategory update(
            Long id,
            CategoryRequest request
    ) {
        EventCategory category = findById(id);

        if (!category.getName().equals(request.getName())
                && categoryRepository.existsByName(request.getName())) {

            throw new DuplicateCategoryException(
                    "Category name already exists"
            );
        }

        category.setName(request.getName());
        category.setDescription(request.getDescription());

        return categoryRepository.save(category);
    }

    public void delete(Long id) {
        EventCategory category = findById(id);

        categoryRepository.delete(category);
    }
}