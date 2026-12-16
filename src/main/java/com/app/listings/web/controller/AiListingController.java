package com.app.listings.web.controller;

import com.app.listings.ai.GeminiClient;
import com.app.listings.application.service.ListingService;
import com.app.listings.application.service.UserService;
import com.app.listings.domain.entity.Listing;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AiListingController {

    private final ListingService listingService;
    private final UserService userService;
    private final GeminiClient geminiClient;

    public AiListingController(ListingService listingService, UserService userService, GeminiClient geminiClient) {
        this.listingService = listingService;
        this.userService = userService;
        this.geminiClient = geminiClient;
    }

    public record Description(Long listingId, String description) {
    }

    @PostMapping("/listings/{id}/ai-description")
    public Description describe(@PathVariable Long id, Authentication authentication) {
        Long caller = userService.findByEmail(authentication.getName()).getId();
        Listing listing = listingService.findOwned(id, caller);
        String prompt = "Write a 2-sentence, friendly listing description. Use exactly these facts: "
                + "title=\"" + listing.getTitle() + "\", category=" + listing.getCategory()
                + ", price=" + listing.getPrice() + " EUR. Do not invent another price or category.";
        return new Description(id, geminiClient.describe(prompt));
    }
}
