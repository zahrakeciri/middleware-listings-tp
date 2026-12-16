package com.app.listings.web.dto;

import com.app.listings.domain.entity.Listing;

public class ListingV2ResponseDto extends ListingResponseDto {

    private Boolean negotiable;
    private Boolean active;
    private String streetAddress;
    private String city;
    private String postalCode;
    private String country;
    private Double latitude;
    private Double longitude;

    public static ListingV2ResponseDto from(Listing listing, Long callerId) {
        if (listing == null) {
            return null;
        }
        ListingV2ResponseDto dto = new ListingV2ResponseDto();
        dto.fill(listing);
        dto.negotiable = listing.getNegotiable();
        boolean owner = callerId != null && callerId.equals(listing.getOwner().getId());
        if (owner) {
            dto.active = listing.isActive();
            dto.streetAddress = listing.getStreetAddress();
            dto.city = listing.getCity();
            dto.postalCode = listing.getPostalCode();
            dto.country = listing.getCountry();
            dto.latitude = listing.getLatitude();
            dto.longitude = listing.getLongitude();
        }
        return dto;
    }

    protected ListingV2ResponseDto() {
    }

    public Boolean getNegotiable() {
        return negotiable;
    }

    public Boolean getActive() {
        return active;
    }

    public String getStreetAddress() {
        return streetAddress;
    }

    public String getCity() {
        return city;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public String getCountry() {
        return country;
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }
}