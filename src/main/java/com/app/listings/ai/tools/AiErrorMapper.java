package com.app.listings.ai.tools;

import com.app.listings.domain.exception.ResourceNotFoundException;
import org.springframework.security.access.AccessDeniedException;

/** Gives a tool error a message that starts with the HTTP status. */
final class AiErrorMapper {

    private AiErrorMapper() {
    }

    static RuntimeException map(RuntimeException error) {
        if (error instanceof ResourceNotFoundException) {
            return new IllegalStateException("404 " + error.getMessage());
        }
        if (error instanceof AccessDeniedException) {
            return new IllegalStateException("403 " + error.getMessage());
        }
        return error;
    }
}