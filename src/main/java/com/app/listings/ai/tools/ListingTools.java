package com.app.listings.ai.tools;

import com.app.listings.application.service.ListingService;
import com.app.listings.application.service.UserService;
import com.app.listings.domain.Category;
import com.app.listings.web.dto.ListingResponseDto;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import com.app.listings.domain.exception.ResourceNotFoundException;
import com.app.listings.web.dto.ListingRequestDto;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.util.List;

@Component
public class ListingTools {

    private final ListingService listingService;
    private final UserService userService;

    public ListingTools(ListingService listingService, UserService userService) {
        this.listingService = listingService;
        this.userService = userService;
    }

    @Tool(name = "get_listing", description = "Look up one listing by its id.")
    public ListingResponseDto getListing(@ToolParam(description = "Id of the listing") Long id) {
        return ListingResponseDto.from(listingService.findById(id, callerId()));
    }

    @Tool(name = "list_listings", description = "List listings for sale, optionally filtered by category and maximum price.")
    public List<ListingResponseDto> listListings(
            @ToolParam(required = false, description = "ELECTRONICS, FURNITURE, CLOTHING, BOOKS, VEHICLES, SPORTS, HOUSEHOLD, GARDEN or OTHER") String category,
            @ToolParam(required = false, description = "Maximum price, inclusive") BigDecimal maxPrice) {
        Category filter = category == null || category.isBlank() ? null : Category.valueOf(category.toUpperCase());
        return listingService.list(filter, maxPrice, callerId(), PageRequest.of(0, 100, Sort.by("id")))
                .map(ListingResponseDto::from)
                .getContent();
    }

    @Tool(name = "change_listing_price", description = "Change the price of one of your own listings.")
    public String changeListingPrice(
            @ToolParam(description = "Id of the listing") Long id,
            @ToolParam(description = "New price, greater than 0") BigDecimal newPrice) {
        if (newPrice == null || newPrice.signum() <= 0) {
            throw new IllegalArgumentException("422 newPrice must be greater than 0");
        }
        try {
            Long caller = callerId();
            var listing = listingService.findById(id, caller);
            // Same title, description and category: only the price changes.
            listingService.update(id, caller, new ListingRequestDto()
                    .withTitle(listing.getTitle())
                    .withDescription(listing.getDescription())
                    .withCategory(listing.getCategory())
                    .withPrice(newPrice));
            return "OK new price " + newPrice.setScale(2, java.math.RoundingMode.HALF_UP);
        } catch (ResourceNotFoundException | AccessDeniedException e) {
            throw AiErrorMapper.map(e);
        }
    }

    /** The seller who sent the request (HTTP Basic). */
    private Long callerId() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userService.findByEmail(email).getId();
    }
}
