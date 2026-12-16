package com.app.listings.application.service;

import com.app.listings.domain.Category;
import com.app.listings.domain.entity.Listing;
import com.app.listings.web.dto.ListingRequestDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;

/**
 * Listing service - application port.
 * Implement the business logic:
 *   - CRUD (create, read, update, delete)
 *   - visibility rules (private fields depending on role)
 *   - activation / deactivation
 *   - ownership check (403 if not owner)
 *   - geolocation (Nominatim consumption with fallback)
 */
public interface ListingService {

    Listing create(Long ownerId, ListingRequestDto dto);

    Listing findById(Long id, Long requestingUserId);

    Page<Listing> list(Category category, BigDecimal maxPrice, Long requestingUserId, Pageable pageable);

    Page<Listing> searchAround(double lat, double lng, int radiusKm, Category category,
                              BigDecimal maxPrice, Long requestingUserId, Pageable pageable);

    Listing findOwned(Long id, Long requestingUserId);

    Listing update(Long id, Long requestingUserId, ListingRequestDto dto);

    void delete(Long id, Long requestingUserId);
}