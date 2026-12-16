package com.example.qrticket.controller;

import com.example.qrticket.dto.category.CategoryRequest;
import com.example.qrticket.dto.category.CategoryResponse;
import com.example.qrticket.entity.EventCategory;
import com.example.qrticket.service.CategoryService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/categories")
@SecurityRequirement(name = "bearerAuth")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(
            CategoryService categoryService
    ) {
        this.categoryService = categoryService;
    }

    @PostMapping
    public ResponseEntity<CategoryResponse> create(
            @Valid @RequestBody CategoryRequest request
    ) {
        EventCategory category =
                categoryService.create(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(CategoryResponse.fromEntity(category));
    }

    @GetMapping
    public ResponseEntity<List<CategoryResponse>> findAll() {

        List<CategoryResponse> categories =
                categoryService.findAll()
                        .stream()
                        .map(CategoryResponse::fromEntity)
                        .toList();

        return ResponseEntity.ok(categories);
    }

    @GetMapping("/{id}")
    public ResponseEntity<CategoryResponse> findById(
            @PathVariable Long id
    ) {
        EventCategory category =
                categoryService.findById(id);

        return ResponseEntity.ok(
                CategoryResponse.fromEntity(category)
        );
    }

    @PutMapping("/{id}")
    public ResponseEntity<CategoryResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody CategoryRequest request
    ) {
        EventCategory category =
                categoryService.update(id, request);

        return ResponseEntity.ok(
                CategoryResponse.fromEntity(category)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id
    ) {
        categoryService.delete(id);

        return ResponseEntity.noContent().build();
    }
}