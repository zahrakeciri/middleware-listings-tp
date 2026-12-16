package com.app.listings.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import tools.jackson.dataformat.xml.annotation.JacksonXmlRootElement;
import com.app.listings.domain.Category;
import com.app.listings.domain.entity.Listing;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * RESPONSE (output) DTO for a listing.
 * To be completed: fields, getters and fluent setters (returning `this`).
 *
 * Recall:
 *  - a V1 DTO (public fields only, never the private fields)
 *  - a V2 DTO (V1 + negotiable; the private fields - active, address, geo -
 *    included only for the owner)
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JacksonXmlRootElement(localName = "listing")
public class ListingResponseDto {

    private Long id;
    private String title;
    private String description;
    private BigDecimal price;
    private Category category;
    private Instant creationDate;

    public static ListingResponseDto from(Listing listing) {
        if (listing == null) {
            return null;
        }
        return new ListingResponseDto().fill(listing);
    }

    protected ListingResponseDto() {
    }

    protected ListingResponseDto fill(Listing listing) {
        this.id = listing.getId();
        this.title = listing.getTitle();
        this.description = listing.getDescription();
        this.price = listing.getPrice();
        this.category = listing.getCategory();
        this.creationDate = listing.getCreationDate();
        return this;
    }

    public Long getId() {
        return id;
    }

    public ListingResponseDto withId(Long id) {
        this.id = id;
        return this;
    }

    public String getTitle() {
        return title;
    }

    public ListingResponseDto withTitle(String title) {
        this.title = title;
        return this;
    }

    public String getDescription() {
        return description;
    }

    public ListingResponseDto withDescription(String description) {
        this.description = description;
        return this;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public ListingResponseDto withPrice(BigDecimal price) {
        this.price = price;
        return this;
    }

    public Category getCategory() {
        return category;
    }

    public ListingResponseDto withCategory(Category category) {
        this.category = category;
        return this;
    }

    public Instant getCreationDate() {
        return creationDate;
    }

    public ListingResponseDto withCreationDate(Instant creationDate) {
        this.creationDate = creationDate;
        return this;
    }
}