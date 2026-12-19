package com.example.qrticket.controller;

import com.example.qrticket.dto.upload.ImageUploadResponse;
import com.example.qrticket.service.FileStorageService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/organizer/uploads")
@SecurityRequirement(name = "bearerAuth")
public class OrganizerUploadController {

    private final FileStorageService fileStorageService;

    public OrganizerUploadController(FileStorageService fileStorageService) {
        this.fileStorageService = fileStorageService;
    }

    @PostMapping(value = "/event-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ImageUploadResponse> uploadEventImage(
            @RequestParam("file") MultipartFile file) {
        String imageUrl = fileStorageService.storeEventImage(file);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ImageUploadResponse(imageUrl));
    }
}
