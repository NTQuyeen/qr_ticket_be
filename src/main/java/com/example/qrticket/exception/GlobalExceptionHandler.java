
package com.example.qrticket.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.access.AccessDeniedException;

import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

        @ExceptionHandler(IllegalArgumentException.class)
        public ResponseEntity<Map<String, Object>> handleIllegalArgument(
                        IllegalArgumentException ex) {
                Map<String, Object> response = new HashMap<>();

                response.put("status", 400);
                response.put("error", "Bad Request");
                response.put("message", ex.getMessage());

                return ResponseEntity
                                .status(HttpStatus.BAD_REQUEST)
                                .body(response);
        }

        @ExceptionHandler(TicketTypeNotFoundException.class)
        public ResponseEntity<Map<String, Object>> handleTicketTypeNotFound(
                        TicketTypeNotFoundException ex) {
                Map<String, Object> response = new HashMap<>();

                response.put("status", 404);
                response.put("error", "Not Found");
                response.put("message", ex.getMessage());

                return ResponseEntity
                                .status(HttpStatus.NOT_FOUND)
                                .body(response);
        }

        @ExceptionHandler(DuplicateEmailException.class)
        public ResponseEntity<Map<String, Object>> handleDuplicateEmail(
                        DuplicateEmailException ex) {
                Map<String, Object> response = new HashMap<>();

                response.put("status", 409);
                response.put("error", "Conflict");
                response.put("message", ex.getMessage());

                return ResponseEntity
                                .status(HttpStatus.CONFLICT)
                                .body(response);
        }

        @ExceptionHandler(InvalidCredentialsException.class)
        public ResponseEntity<Map<String, Object>> handleInvalidCredentials(
                        InvalidCredentialsException ex) {
                Map<String, Object> response = new HashMap<>();

                response.put("status", 401);
                response.put("error", "Unauthorized");
                response.put("message", ex.getMessage());

                return ResponseEntity
                                .status(HttpStatus.UNAUTHORIZED)
                                .body(response);
        }

        @ExceptionHandler(MethodArgumentNotValidException.class)
        public ResponseEntity<Map<String, Object>> handleValidation(
                        MethodArgumentNotValidException ex) {
                Map<String, String> errors = new HashMap<>();

                ex.getBindingResult()
                                .getFieldErrors()
                                .forEach(error -> errors.put(error.getField(), error.getDefaultMessage()));

                Map<String, Object> response = new HashMap<>();

                response.put("status", 400);
                response.put("error", "Bad Request");
                response.put("message", "Validation failed");
                response.put("errors", errors);

                return ResponseEntity
                                .status(HttpStatus.BAD_REQUEST)
                                .body(response);
        }

        // Booking không thể hủy do vi phạm quy tắc nghiệp vụ
        @ExceptionHandler(IllegalStateException.class)
        public ResponseEntity<Map<String, Object>> handleIllegalState(
                        IllegalStateException ex) {
                Map<String, Object> response = new HashMap<>();

                response.put("status", 409);
                response.put("error", "Conflict");
                response.put("message", ex.getMessage());

                return ResponseEntity
                                .status(HttpStatus.CONFLICT)
                                .body(response);
        }

        @ExceptionHandler(DuplicateCategoryException.class)
        public ResponseEntity<Map<String, Object>> handleDuplicateCategory(
                        DuplicateCategoryException ex) {
                Map<String, Object> response = new HashMap<>();

                response.put("status", 409);
                response.put("error", "Conflict");
                response.put("message", ex.getMessage());

                return ResponseEntity
                                .status(HttpStatus.CONFLICT)
                                .body(response);
        }

        @ExceptionHandler(EventNotFoundException.class)
        public ResponseEntity<Map<String, Object>> handleEventNotFound(
                        EventNotFoundException ex) {
                Map<String, Object> response = new HashMap<>();

                response.put("status", 404);
                response.put("error", "Not Found");
                response.put("message", ex.getMessage());

                return ResponseEntity
                                .status(HttpStatus.NOT_FOUND)
                                .body(response);
        }

        @ExceptionHandler(CategoryNotFoundException.class)
        public ResponseEntity<Map<String, Object>> handleCategoryNotFound(
                        CategoryNotFoundException ex) {
                Map<String, Object> response = new HashMap<>();

                response.put("status", 404);
                response.put("error", "Not Found");
                response.put("message", ex.getMessage());

                return ResponseEntity
                                .status(HttpStatus.NOT_FOUND)
                                .body(response);
        }

        @ExceptionHandler(ResponseStatusException.class)
        public ResponseEntity<Map<String, Object>> handleResponseStatus(
                        ResponseStatusException ex) {
                Map<String, Object> response = new HashMap<>();

                int statusValue = ex.getStatusCode().value();
                HttpStatus resolved = HttpStatus.resolve(statusValue);

                response.put("status", statusValue);
                response.put("error", resolved != null ? resolved.getReasonPhrase() : "Error");
                response.put("message", ex.getReason() != null ? ex.getReason() : ex.getMessage());

                return ResponseEntity
                                .status(ex.getStatusCode())
                                .body(response);
        }

        @ExceptionHandler(MaxUploadSizeExceededException.class)
        public ResponseEntity<Map<String, Object>> handleMaxUploadSize(
                        MaxUploadSizeExceededException ex) {
                Map<String, Object> response = new HashMap<>();

                response.put("status", 400);
                response.put("error", "Bad Request");
                response.put("message", "File size exceeds the maximum allowed limit (5MB)");

                return ResponseEntity
                                .status(HttpStatus.BAD_REQUEST)
                                .body(response);
        }

        @ExceptionHandler(Exception.class)
        public ResponseEntity<Map<String, Object>> handleOtherExceptions(
                        Exception ex) {
                Map<String, Object> response = new HashMap<>();

                response.put("status", 500);
                response.put("error", "Internal Server Error");
                response.put("message", ex.getMessage());

                return ResponseEntity
                                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                                .body(response);
        }

        @ExceptionHandler(AccessDeniedException.class)
        public ResponseEntity<Map<String, Object>> handleAccessDenied(
                        AccessDeniedException ex) {
                Map<String, Object> response = new HashMap<>();

                response.put("status", 403);
                response.put("error", "Forbidden");
                response.put("message", ex.getMessage());

                return ResponseEntity
                                .status(HttpStatus.FORBIDDEN)
                                .body(response);
        }
}
