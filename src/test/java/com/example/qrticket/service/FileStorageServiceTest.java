package com.example.qrticket.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    private FileStorageService fileStorageService;

    @BeforeEach
    void setUp() {
        fileStorageService = new FileStorageService(tempDir.toString());
    }

    @Test
    void storeEventImage_savesValidPngAndReturnsRelativeUrl() {
        byte[] pngBytes = new byte[] {
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
                0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52
        };
        MockMultipartFile file = new MockMultipartFile(
                "file", "cover.png", "image/png", pngBytes);

        String url = fileStorageService.storeEventImage(file);

        assertTrue(url.startsWith("/uploads/events/"));
        assertTrue(url.endsWith(".png"));
        String fileName = url.substring("/uploads/events/".length());
        assertTrue(Files.exists(tempDir.resolve("events").resolve(fileName)));
    }

    @Test
    void storeEventImage_savesValidJpegAndReturnsRelativeUrl() {
        byte[] jpegBytes = new byte[] {
                (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0,
                0x00, 0x10, 0x4A, 0x46, 0x49, 0x46, 0x00, 0x01
        };
        MockMultipartFile file = new MockMultipartFile(
                "file", "cover.jpg", "image/jpeg", jpegBytes);

        String url = fileStorageService.storeEventImage(file);

        assertTrue(url.startsWith("/uploads/events/"));
        assertTrue(url.endsWith(".jpg"));
        String fileName = url.substring("/uploads/events/".length());
        assertTrue(Files.exists(tempDir.resolve("events").resolve(fileName)));
    }

    @Test
    void storeEventImage_savesValidWebpAndReturnsRelativeUrl() {
        byte[] webpBytes = "RIFF1234WEBPxxxx".getBytes(StandardCharsets.US_ASCII);
        MockMultipartFile file = new MockMultipartFile(
                "file", "cover.webp", "image/webp", webpBytes);

        String url = fileStorageService.storeEventImage(file);

        assertTrue(url.startsWith("/uploads/events/"));
        assertTrue(url.endsWith(".webp"));
        String fileName = url.substring("/uploads/events/".length());
        assertTrue(Files.exists(tempDir.resolve("events").resolve(fileName)));
    }

    @Test
    void storeEventImage_throwsForEmptyFile() {
        MockMultipartFile emptyFile = new MockMultipartFile(
                "file", "empty.jpg", "image/jpeg", new byte[0]);

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> fileStorageService.storeEventImage(emptyFile));

        assertEquals("Image file is required", ex.getMessage());
    }

    @Test
    void storeEventImage_throwsForUnsupportedContent() {
        byte[] textBytes = "not-a-real-image-file-content".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile fakeImage = new MockMultipartFile(
                "file", "fake.jpg", "image/jpeg", textBytes);

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> fileStorageService.storeEventImage(fakeImage));

        assertEquals("Only JPEG, PNG, and WEBP image files are supported", ex.getMessage());
    }

    @Test
    void storeEventImage_throwsWhenExceedingMaxSize() {
        byte[] hugeBytes = new byte[(int) FileStorageService.MAX_FILE_SIZE_BYTES + 1];
        hugeBytes[0] = (byte) 0xFF;
        hugeBytes[1] = (byte) 0xD8;
        hugeBytes[2] = (byte) 0xFF;

        MockMultipartFile hugeFile = new MockMultipartFile(
                "file", "huge.jpg", "image/jpeg", hugeBytes);

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> fileStorageService.storeEventImage(hugeFile));

        assertEquals("File size exceeds the maximum allowed limit (5MB)", ex.getMessage());
    }
}
