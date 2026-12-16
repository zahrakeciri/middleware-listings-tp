package com.app.listings.application.service;

import com.app.listings.application.port.GeocodingPort;
import com.app.listings.application.port.GeocodingPort.Coordinates;
import org.springframework.data.domain.PageImpl;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import com.app.listings.domain.Category;
import com.app.listings.domain.entity.Listing;
import com.app.listings.domain.entity.User;
import com.app.listings.domain.exception.ResourceNotFoundException;
import com.app.listings.domain.repository.ListingRepository;
import com.app.listings.domain.repository.UserRepository;
import com.app.listings.web.dto.ListingRequestDto;
import com.app.listings.web.dto.ListingV2RequestDto;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * ListingService implementation.
 * To be completed according to exercise.md (Steps 2-3 - CRUD & security,
 * Step 6 - versioning, Step 7 - geolocation).
 */
@Service
@Transactional
public class ListingServiceImpl implements ListingService {

    public static final String CREATIONS_METRIC = "listings.creations";

    private final ListingRepository listingRepository;
    private final UserRepository userRepository;
    private final Counter creations;
    private final GeocodingPort geocoding;

    public ListingServiceImpl(ListingRepository listingRepository, UserRepository userRepository,
                              MeterRegistry meterRegistry, GeocodingPort geocoding) {
        this.geocoding = geocoding;
        this.listingRepository = listingRepository;
        this.userRepository = userRepository;
        this.creations = Counter.builder(CREATIONS_METRIC)
                .description("Number of listings successfully created")
                .register(meterRegistry);
    }

    @Override
    public Listing create(Long ownerId, ListingRequestDto dto) {
        User owner = userRepository.getReferenceById(ownerId);
        Listing listing = new Listing()
                .withTitle(dto.getTitle())
                .withDescription(dto.getDescription())
                .withPrice(normalize(dto.getPrice()))
                .withCategory(dto.getCategory())
                .withCreationDate(Instant.now().truncatedTo(ChronoUnit.MICROS))
                .withActive(true)
                .withOwner(owner);
        if (dto instanceof ListingV2RequestDto v2) {
            applyV2Fields(listing, v2);
            locate(listing, v2);
        }
        Listing saved = listingRepository.save(listing);
        creations.increment();
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public Listing findById(Long id, Long requestingUserId) {
        Listing listing = listingRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.listing(id));
        if (!listing.isActive() && !isOwner(listing, requestingUserId)) {
            throw ResourceNotFoundException.listing(id);
        }
        return listing;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Listing> list(Category category, BigDecimal maxPrice, Long requestingUserId, Pageable pageable) {
        return listingRepository.search(category, maxPrice, requestingUserId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Listing> searchAround(double lat, double lng, int radiusKm, Category category,
                                      BigDecimal maxPrice, Long requestingUserId, Pageable pageable) {
        List<Listing> found = listingRepository.searchLocated(category, maxPrice, requestingUserId).stream()
                .filter(l -> distanceKm(lat, lng, l) <= radiusKm)
                .sorted(Comparator.comparingDouble(l -> distanceKm(lat, lng, l)))
                .toList();
        int from = (int) Math.min(pageable.getOffset(), found.size());
        int to = Math.min(from + pageable.getPageSize(), found.size());
        return new PageImpl<>(found.subList(from, to), pageable, found.size());
    }

    /** Haversine formula: distance on a sphere of radius 6371 km. */
    private static double distanceKm(double lat, double lng, Listing listing) {
        double dLat = Math.toRadians(listing.getLatitude() - lat);
        double dLng = Math.toRadians(listing.getLongitude() - lng);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(listing.getLatitude()))
                * Math.pow(Math.sin(dLng / 2), 2);
        return 2 * 6371 * Math.asin(Math.sqrt(a));
    }

    @Override
    @Transactional(readOnly = true)
    public Listing findOwned(Long id, Long requestingUserId) {
        Listing listing = findById(id, requestingUserId);
        requireOwner(listing, requestingUserId);
        return listing;
    }

    @Override
    public Listing update(Long id, Long requestingUserId, ListingRequestDto dto) {
        Listing listing = findById(id, requestingUserId);
        requireOwner(listing, requestingUserId);
        listing.withTitle(dto.getTitle())
                .withDescription(dto.getDescription())
                .withPrice(normalize(dto.getPrice()))
                .withCategory(dto.getCategory());
        if (dto.getActive() != null) {
            listing.withActive(dto.getActive());
        }
        if (dto instanceof ListingV2RequestDto v2) {
            applyV2Fields(listing, v2);
            locate(listing, v2);
        }
        return listing;
    }

    @Override
    public void delete(Long id, Long requestingUserId) {
        Listing listing = findById(id, requestingUserId);
        requireOwner(listing, requestingUserId);
        listingRepository.delete(listing);
    }

    /** A new street address replaces the coordinates; null if the geocoder fails. */
    private void locate(Listing listing, ListingV2RequestDto v2) {
        if (v2.getStreetAddress() == null || v2.getStreetAddress().isBlank()) {
            return;
        }
        String address = Stream.of(listing.getStreetAddress(), listing.getPostalCode(),
                        listing.getCity(), listing.getCountry())
                .filter(part -> part != null && !part.isBlank())
                .collect(Collectors.joining(", "));
        Coordinates found = geocoding.geocode(address).orElse(null);
        listing.withLatitude(found == null ? null : found.latitude())
                .withLongitude(found == null ? null : found.longitude());
    }

    private static void applyV2Fields(Listing listing, ListingV2RequestDto v2) {
        if (v2.getNegotiable() != null) listing.withNegotiable(v2.getNegotiable());
        if (v2.getStreetAddress() != null) listing.withStreetAddress(v2.getStreetAddress());
        if (v2.getCity() != null) listing.withCity(v2.getCity());
        if (v2.getPostalCode() != null) listing.withPostalCode(v2.getPostalCode());
        if (v2.getCountry() != null) listing.withCountry(v2.getCountry());
        if (v2.getLatitude() != null) listing.withLatitude(v2.getLatitude());
        if (v2.getLongitude() != null) listing.withLongitude(v2.getLongitude());
    }

    private static boolean isOwner(Listing listing, Long userId) {
        return userId != null && userId.equals(listing.getOwner().getId());
    }

    private static void requireOwner(Listing listing, Long userId) {
        if (!isOwner(listing, userId)) {
            throw new AccessDeniedException("Only the owner may modify listing " + listing.getId());
        }
    }

    private static BigDecimal normalize(BigDecimal price) {
        return price.setScale(2, RoundingMode.HALF_UP);
    }
}