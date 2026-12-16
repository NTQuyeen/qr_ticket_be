package com.example.qrticket.dto.event;

import com.example.qrticket.entity.Event;

import java.time.LocalDateTime;

public class EventResponse {

    private Long id;
    private Long organizerId;
    private String organizerName;

    private Long categoryId;
    private String categoryName;

    private String title;
    private String description;
    private String location;

    private LocalDateTime startTime;
    private LocalDateTime endTime;

    private String imageUrl;
    private String status;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public EventResponse() {
    }

    public static EventResponse fromEntity(Event event) {

        EventResponse response = new EventResponse();

        response.id = event.getId();

        if (event.getOrganizer() != null) {
            response.organizerId = event.getOrganizer().getId();
            response.organizerName = event.getOrganizer().getName();
        }

        if (event.getCategory() != null) {
            response.categoryId = event.getCategory().getId();
            response.categoryName = event.getCategory().getName();
        }

        response.title = event.getTitle();
        response.description = event.getDescription();
        response.location = event.getLocation();
        response.startTime = event.getStartTime();
        response.endTime = event.getEndTime();
        response.imageUrl = event.getImageUrl();

        if (event.getStatus() != null) {
            response.status = event.getStatus().name();
        }

        response.createdAt = event.getCreatedAt();
        response.updatedAt = event.getUpdatedAt();

        return response;
    }

    public Long getId() {
        return id;
    }

    public Long getOrganizerId() {
        return organizerId;
    }

    public String getOrganizerName() {
        return organizerName;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getLocation() {
        return location;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}