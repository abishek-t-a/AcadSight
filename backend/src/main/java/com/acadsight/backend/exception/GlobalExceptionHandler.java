package com.acadsight.backend.exception;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every error is an RFC 9457 ProblemDetail (application/problem+json).
 * ResponseEntityExceptionHandler already maps malformed JSON, type mismatches,
 * missing parameters, unsupported methods etc. to ProblemDetail with 4xx statuses.
 * Nothing here exposes SQL, constraint names or stack traces.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleResourceNotFound(ResourceNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "Resource not found", exception.getMessage());
    }

    @ExceptionHandler(InvalidRequestException.class)
    public ProblemDetail handleInvalidRequest(InvalidRequestException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", exception.getMessage());
    }

    @ExceptionHandler(DuplicateResourceException.class)
    public ProblemDetail handleDuplicateResource(DuplicateResourceException exception) {
        return problem(HttpStatus.CONFLICT, "Conflict", exception.getMessage());
    }

    // Optimistic locking, deadlocks and serialization failures: the caller may retry.
    @ExceptionHandler(ConcurrencyFailureException.class)
    public ProblemDetail handleConcurrencyFailure(ConcurrencyFailureException exception) {
        log.warn("Concurrent modification: {}", exception.getClass().getSimpleName());
        return problem(HttpStatus.CONFLICT, "Conflict",
                "The resource was modified by another request. Please retry.");
    }

    // Constraint violations that slipped past the service pre-checks (e.g. races).
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrityViolation(DataIntegrityViolationException exception) {

        String sqlState = findSqlState(exception);

        if (sqlState != null) {
            switch (sqlState) {
                case "23505": // unique_violation
                    return problem(HttpStatus.CONFLICT, "Conflict",
                            "A record with the same unique value already exists.");
                case "23P01": // exclusion_violation (assignment overlap)
                    return problem(HttpStatus.CONFLICT, "Conflict",
                            "The request conflicts with an existing record for the same period.");
                case "23503": // foreign_key_violation
                    return problem(HttpStatus.CONFLICT, "Conflict",
                            "The request conflicts with related records.");
                case "22001": // string_data_right_truncation
                    return problem(HttpStatus.BAD_REQUEST, "Invalid request",
                            "A value is longer than allowed.");
                case "23502": // not_null_violation
                case "23514": // check_violation
                    return problem(HttpStatus.BAD_REQUEST, "Invalid request",
                            "A value is missing or not allowed.");
                default:
                    break;
            }
        }

        log.error("Unmapped data integrity violation (SQLState {})", sqlState, exception);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error",
                "An unexpected error occurred.");
    }

    // Bean validation: all violations are listed, including several per field.
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        List<Map<String, String>> errors = new ArrayList<>();
        exception.getBindingResult().getFieldErrors().forEach(error -> {
            Map<String, String> entry = new LinkedHashMap<>();
            entry.put("field", error.getField());
            entry.put("message", error.getDefaultMessage());
            errors.add(entry);
        });
        exception.getBindingResult().getGlobalErrors().forEach(error -> {
            Map<String, String> entry = new LinkedHashMap<>();
            entry.put("field", error.getObjectName());
            entry.put("message", error.getDefaultMessage());
            errors.add(entry);
        });

        ProblemDetail detail = problem(HttpStatus.BAD_REQUEST, "Validation failed",
                "One or more fields are invalid.");
        detail.setProperty("errors", errors);

        return ResponseEntity.badRequest().headers(headers).body(detail);
    }

    // Method-security denials surface inside MVC; without this they would become 500s.
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException exception) {
        return problem(HttpStatus.FORBIDDEN, "Forbidden", "You do not have permission to perform this action.");
    }

    // Unknown email, wrong password and inactive account are deliberately indistinguishable.
    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail handleAuthentication(AuthenticationException exception) {
        if (exception instanceof InternalAuthenticationServiceException) {
            return handleUnexpected(exception);
        }
        return problem(HttpStatus.UNAUTHORIZED, "Unauthorized", "Invalid email or password.");
    }

    // Last resort: log the details, return nothing internal.
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception exception) {
        log.error("Unexpected error", exception);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error",
                "An unexpected error occurred.");
    }

    private ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }

    private String findSqlState(Throwable throwable) {
        Throwable current = throwable;
        int depth = 0;
        while (current != null && depth++ < 20) {
            if (current instanceof SQLException sqlException && sqlException.getSQLState() != null) {
                return sqlException.getSQLState();
            }
            current = current.getCause();
        }
        return null;
    }
}
