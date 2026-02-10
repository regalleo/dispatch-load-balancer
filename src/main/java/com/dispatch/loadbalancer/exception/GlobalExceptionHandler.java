package com.dispatch.loadbalancer.exception;

import com.dispatch.loadbalancer.dto.DispatchDTOs.ErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Handle bean validation errors (@Valid failures).
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationErrors(MethodArgumentNotValidException ex) {
        List<String> errors = ex.getBindingResult().getFieldErrors()
                .stream()
                .map(FieldError::getDefaultMessage)
                .sorted()
                .collect(Collectors.toList());

        return ResponseEntity.badRequest().body(
                ErrorResponse.builder()
                        .message("Validation failed")
                        .status("error")
                        .errors(errors)
                        .build()
        );
    }

    /**
     * Handle malformed JSON or unrecognized enum values in request body.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableMessage(HttpMessageNotReadableException ex) {
        String detail = ex.getMessage() != null ? ex.getMessage() : "Malformed request body";
        // Provide a clean message for invalid enum values
        if (detail.contains("Priority")) {
            detail = "Invalid priority value. Allowed values: HIGH, MEDIUM, LOW";
        }
        return ResponseEntity.badRequest().body(
                ErrorResponse.builder()
                        .message(detail)
                        .status("error")
                        .errors(List.of(detail))
                        .build()
        );
    }

    /**
     * Handle type mismatch (e.g., string where number is expected).
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        String msg = String.format("Parameter '%s' has invalid value: '%s'", ex.getName(), ex.getValue());
        return ResponseEntity.badRequest().body(
                ErrorResponse.builder()
                        .message(msg)
                        .status("error")
                        .errors(List.of(msg))
                        .build()
        );
    }

    /**
     * Handle application-level dispatch errors.
     */
    @ExceptionHandler(DispatchException.class)
    public ResponseEntity<ErrorResponse> handleDispatchException(DispatchException ex) {
        return ResponseEntity.unprocessableEntity().body(
                ErrorResponse.builder()
                        .message(ex.getMessage())
                        .status("error")
                        .errors(List.of(ex.getMessage()))
                        .build()
        );
    }

    /**
     * Handle resource not found errors.
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                ErrorResponse.builder()
                        .message(ex.getMessage())
                        .status("error")
                        .errors(List.of(ex.getMessage()))
                        .build()
        );
    }

    /**
     * Catch-all handler for unexpected errors.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGenericException(Exception ex) {
        return ResponseEntity.internalServerError().body(
                ErrorResponse.builder()
                        .message("An unexpected error occurred: " + ex.getMessage())
                        .status("error")
                        .errors(List.of(ex.getMessage()))
                        .build()
        );
    }
}
