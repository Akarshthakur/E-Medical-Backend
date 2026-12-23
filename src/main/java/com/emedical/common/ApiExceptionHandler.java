package com.emedical.common;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> handleApiException(ApiException exception) {
        return ResponseEntity.status(exception.getStatus())
                .body(new ApiError(exception.getCode(), exception.getMessage(), exception.getDetails()));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, ConstraintViolationException.class,
            HttpMessageNotReadableException.class})
    ResponseEntity<ApiError> handleInvalidInput(Exception exception) {
        String message = exception instanceof MethodArgumentNotValidException validation
                ? validation.getBindingResult().getFieldErrors().stream()
                        .findFirst()
                        .map(error -> error.getField() + ": " + error.getDefaultMessage())
                        .orElse("Request is invalid.")
                : "Request is invalid.";
        return ResponseEntity.badRequest().body(new ApiError("BAD_REQUEST", message, null));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> handleConstraintConflict(DataIntegrityViolationException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiError("CONFLICT", "The request conflicts with existing data.", null));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ApiError> handleLargeFile(MaxUploadSizeExceededException exception) {
        return ResponseEntity.badRequest().body(new ApiError("BAD_REQUEST",
                "The file is bigger than 5 MB. Choose a smaller one.", null));
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, MultipartException.class})
    ResponseEntity<ApiError> handleWrongType(Exception exception) {
        return ResponseEntity.badRequest().body(new ApiError("BAD_REQUEST", "Request is invalid.", null));
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiError> handleWrongRole(AccessDeniedException exception) {
        return handleApiException(ApiException.forbidden());
    }

    /** Everything else: Spring's own errors keep their status, real faults are logged and hidden. */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> handleOther(Exception exception) {
        if (exception instanceof ErrorResponse known) {
            boolean missing = known.getStatusCode().value() == HttpStatus.NOT_FOUND.value();
            return ResponseEntity.status(known.getStatusCode()).body(missing
                    ? new ApiError("NOT_FOUND", "Page not found.", null)
                    : new ApiError("BAD_REQUEST", "Request is invalid.", null));
        }
        LOG.error("Unexpected error", exception);
        return ResponseEntity.internalServerError()
                .body(new ApiError("ERROR", "Something went wrong. Try again.", null));
    }
}
