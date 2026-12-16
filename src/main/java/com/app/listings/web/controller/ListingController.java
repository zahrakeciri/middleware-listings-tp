package com.app.listings.web.controller;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Null;
import org.springframework.web.bind.MissingServletRequestParameterException;
import com.app.listings.application.service.ListingService;
import com.app.listings.application.service.UserService;
import com.app.listings.domain.Category;
import com.app.listings.domain.entity.Listing;
import com.app.listings.web.dto.ListingRequestDto;
import com.app.listings.web.dto.ListingResponseDto;
import com.app.listings.web.dto.ListingV2RequestDto;
import com.app.listings.web.dto.ListingV2ResponseDto;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.math.BigDecimal;
import java.net.URI;

/**
 * LISTINGS controller - base version (before versioning).
 *
 * To do (exercise.md):
 *  - Step 2: wire the five endpoints, pagination (Page) + filters
 *    (category, maxPrice), 201 + Location, 204 on delete
 *  - Step 3: anonymous reads (caller = null); owner-only and hidden-listing
 *    rules are enforced in the service
 *  - Step 6: declare each endpoint for version "1" and "2" (query parameter
 *    ?version=V1|V2, configured in ApiVersioningConfig), V2 visibility
 *  - Step 9 (bonus): distance search on the V2 list
 *
 * The response DTO illustrates the domain/DTO separation.
 */
@RestController
@RequestMapping("/listings")
public class ListingController {

    private final ListingService listingService;
    private final UserService userService;

    public ListingController(ListingService listingService, UserService userService) {
        this.listingService = listingService;
        this.userService = userService;
    }

    @PostMapping(version = "1")
    public ResponseEntity<ListingResponseDto> create(@Valid @RequestBody ListingRequestDto request,
                                                     Authentication authentication) {
        Listing created = listingService.create(callerId(authentication), request);
        return ResponseEntity.created(locationOf(created)).body(ListingResponseDto.from(created));
    }

    @PostMapping(version = "2")
    public ResponseEntity<ListingV2ResponseDto> createV2(@Valid @RequestBody ListingV2RequestDto request,
                                                         Authentication authentication) {
        Long caller = callerId(authentication);
        Listing created = listingService.create(caller, request);
        return ResponseEntity.created(locationOf(created)).body(ListingV2ResponseDto.from(created, caller));
    }

    @GetMapping(version = "1")
    public Page<ListingResponseDto> list(@RequestParam(required = false) Category category,
                                         @RequestParam(required = false) BigDecimal maxPrice,
                                         // Distance search exists in V2 only: V1 rejects these parameters (400).
                                         @RequestParam(required = false) @Null Double lat,
                                         @RequestParam(required = false) @Null Double lng,
                                         @RequestParam(required = false) @Null Integer radius,
                                         @PageableDefault(size = 20, sort = "id") Pageable pageable,
                                         Authentication authentication) {
        return listingService.list(category, maxPrice, callerId(authentication), pageable)
                .map(ListingResponseDto::from);
    }

    @GetMapping(version = "2")
    public Page<ListingV2ResponseDto> listV2(@RequestParam(required = false) Category category,
                                             @RequestParam(required = false) BigDecimal maxPrice,
                                             @RequestParam(required = false) @DecimalMin("-90") @DecimalMax("90") Double lat,
                                             @RequestParam(required = false) @DecimalMin("-180") @DecimalMax("180") Double lng,
                                             @RequestParam(required = false) @Min(1) Integer radius,
                                             @PageableDefault(size = 20, sort = "id") Pageable pageable,
                                             Authentication authentication) throws MissingServletRequestParameterException {
        Long caller = callerId(authentication);
        Page<Listing> page;
        if (lat == null && lng == null && radius == null) {
            page = listingService.list(category, maxPrice, caller, pageable);
        } else {
            // All three or none.
            if (lat == null) throw new MissingServletRequestParameterException("lat", "Double");
            if (lng == null) throw new MissingServletRequestParameterException("lng", "Double");
            if (radius == null) throw new MissingServletRequestParameterException("radius", "Integer");
            page = listingService.searchAround(lat, lng, radius, category, maxPrice, caller, pageable);
        }
        return page.map(listing -> ListingV2ResponseDto.from(listing, caller));
    }

    @GetMapping(path = "/{id}", version = "1")
    public ListingResponseDto get(@PathVariable Long id, Authentication authentication) {
        return ListingResponseDto.from(listingService.findById(id, callerId(authentication)));
    }

    @GetMapping(path = "/{id}", version = "2")
    public ListingV2ResponseDto getV2(@PathVariable Long id, Authentication authentication) {
        Long caller = callerId(authentication);
        return ListingV2ResponseDto.from(listingService.findById(id, caller), caller);
    }

    @PutMapping(path = "/{id}", version = "1")
    public ListingResponseDto update(@PathVariable Long id,
                                     @Valid @RequestBody ListingRequestDto request,
                                     Authentication authentication) {
        return ListingResponseDto.from(listingService.update(id, callerId(authentication), request));
    }

    @PutMapping(path = "/{id}", version = "2")
    public ListingV2ResponseDto updateV2(@PathVariable Long id,
                                         @Valid @RequestBody ListingV2RequestDto request,
                                         Authentication authentication) {
        Long caller = callerId(authentication);
        return ListingV2ResponseDto.from(listingService.update(id, caller, request), caller);
    }

    @DeleteMapping(path = "/{id}", version = "1")
    public ResponseEntity<Void> delete(@PathVariable Long id, Authentication authentication) {
        listingService.delete(id, callerId(authentication));
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping(path = "/{id}", version = "2")
    public ResponseEntity<Void> deleteV2(@PathVariable Long id, Authentication authentication) {
        return delete(id, authentication);
    }

    private static URI locationOf(Listing listing) {
        return ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{id}")
                .buildAndExpand(listing.getId())
                .toUri();
    }

    private Long callerId(Authentication authentication) {
        if (authentication == null || authentication instanceof AnonymousAuthenticationToken) {
            return null;
        }
        return userService.findByEmail(authentication.getName()).getId();
    }
}