package com.app.listings.web.dto;

import com.app.listings.domain.Category;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * REQUEST (input) DTO for creating / updating a listing.
 * To be completed: fields, validation annotations (@Valid, @NotBlank,
 * @Positive, ...) and fluent setters (returning `this`).
 *
 * Recall:
 *  - a V1 DTO (public fields) and a V2 DTO (V1 + negotiable + address/geo)
 *  - request DTO separate from the response DTO
 */
public class ListingRequestDto {

    @NotBlank(message = "title is required")
    @Size(max = 120, message = "title must be at most 120 characters")
    private String title;

    @Size(max = 2000, message = "description must be at most 2000 characters")
    private String description;

    @NotNull(message = "price is required")
    @Positive(message = "price must be greater than 0")
    private BigDecimal price;

    @NotNull(message = "category is required")
    private Category category;

    private Boolean active;

    public ListingRequestDto() {
    }

    public String getTitle() {
        return title;
    }

    public ListingRequestDto withTitle(String title) {
        this.title = title;
        return this;
    }

    public String getDescription() {
        return description;
    }

    public ListingRequestDto withDescription(String description) {
        this.description = description;
        return this;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public ListingRequestDto withPrice(BigDecimal price) {
        this.price = price;
        return this;
    }

    public Category getCategory() {
        return category;
    }

    public ListingRequestDto withCategory(Category category) {
        this.category = category;
        return this;
    }

    public Boolean getActive() {
        return active;
    }

    public ListingRequestDto withActive(Boolean active) {
        this.active = active;
        return this;
    }
}