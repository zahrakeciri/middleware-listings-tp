package com.app.listings.domain.repository;

import java.util.List;
import com.app.listings.domain.Category;
import com.app.listings.domain.entity.Listing;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;

/**
 * Listing repository. Only JpaRepository is exposed by the skeleton.
 * Add your domain-specific queries here (e.g. findByCategory,
 * findByOwner, geo search by lat/lng, pagination, filters,
 * active=false visibility, etc.) as needed by exercise.md Steps 2, 6 and 9.
 */
public interface ListingRepository extends JpaRepository<Listing, Long> {

    @Query("""
            SELECT l FROM Listing l
            WHERE (:category IS NULL OR l.category = :category)
              AND (:maxPrice IS NULL OR l.price <= :maxPrice)
              AND (l.active = true OR l.owner.id = :callerId)
            """)
    Page<Listing> search(@Param("category") Category category,
                         @Param("maxPrice") BigDecimal maxPrice,
                         @Param("callerId") Long callerId,
                         Pageable pageable);

    /** Listings with coordinates, same filters and visibility as {@link #search}. */
    @Query("""
            SELECT l FROM Listing l
            WHERE l.latitude IS NOT NULL AND l.longitude IS NOT NULL
              AND (:category IS NULL OR l.category = :category)
              AND (:maxPrice IS NULL OR l.price <= :maxPrice)
              AND (l.active = true OR l.owner.id = :callerId)
            """)
    List<Listing> searchLocated(@Param("category") Category category,
                                @Param("maxPrice") BigDecimal maxPrice,
                                @Param("callerId") Long callerId);
}
