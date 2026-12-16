package com.app.listings.domain.exception;

public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    public static ResourceNotFoundException listing(Long id) {
        return new ResourceNotFoundException("Listing " + id + " not found");
    }
}