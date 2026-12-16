package com.app.listings.web.advice;

import com.app.listings.ai.GeminiUnavailableException;
import org.springframework.http.MediaType;
import com.app.listings.domain.exception.EmailAlreadyExistsException;
import com.app.listings.domain.exception.ResourceNotFoundException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.accept.InvalidApiVersionException;
import java.util.List;

/**
 * Global exception handler. Every error is an RFC 9457 {@link ProblemDetail}
 * ({@code application/problem+json}: type, title, status, detail, instance),
 * see exercise.md, Conventions.
 *
 * PROVIDED:
 * <ul>
 *   <li>inherited from {@link ResponseEntityExceptionHandler}: the Spring MVC
 *       exceptions (400 unreadable body, type mismatch, missing or invalid
 *       parameter, unknown API version; 404 unknown path; 405; 406; 415);</li>
 *   <li>422: bean validation of a request body, with a {@code fields} map;</li>
 *   <li>409: {@link EmailAlreadyExistsException};</li>
 *   <li>500: catch-all for any other exception.</li>
 * </ul>
 *
 * To be extended with the exceptions of your own code (exercise.md,
 * Appendix C): a domain exception needs its own handler here, otherwise it
 * reaches the catch-all and returns 500.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    /** 422 instead of Spring's default 400, plus one entry per invalid field. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNPROCESSABLE_ENTITY, "Invalid request content");
        Map<String, String> fields = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(fe ->
                fields.put(fe.getField(), fe.getDefaultMessage()));
        problem.setProperty("fields", fields);
        return handleExceptionInternal(ex, problem, headers, HttpStatus.UNPROCESSABLE_ENTITY, request);
    }
        @ExceptionHandler(InvalidApiVersionException.class)
    public ResponseEntity<ProblemDetail> handleInvalidApiVersion(InvalidApiVersionException ex) {
        ProblemDetail problem = ex.getBody();
        problem.setProperty("availableVersions", List.of("V1", "V2"));
        return asJson(problem);
    }

    @ExceptionHandler(EmailAlreadyExistsException.class)
    public ResponseEntity<ProblemDetail> handleEmailTaken(EmailAlreadyExistsException ex) {
        return asJson(ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage()));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(ResourceNotFoundException ex) {
        return asJson(ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException ex) {
        return asJson(ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, ex.getMessage()));
    }

    @ExceptionHandler(GeminiUnavailableException.class)
    public ResponseEntity<ProblemDetail> handleGeminiUnavailable(GeminiUnavailableException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
        problem.setProperty("code", "LLM_UNAVAILABLE");
        return asJson(problem);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleGeneric(Exception ex) {
        return asJson(ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, ex.getMessage()));
    }

    /** Errors stay JSON even when the client asks for XML (Step 4). */
    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        HttpHeaders copy = new HttpHeaders();
        copy.addAll(headers);
        copy.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return new ResponseEntity<>(body, copy, status);
    }

    private static ResponseEntity<ProblemDetail> asJson(ProblemDetail problem) {
        return ResponseEntity.status(problem.getStatus())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }
}
