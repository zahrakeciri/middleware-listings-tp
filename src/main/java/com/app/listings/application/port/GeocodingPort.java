package com.app.listings.application.port;

import java.util.Optional;

/** Turns a postal address into GPS coordinates. */
public interface GeocodingPort {

    /** Empty when the address is not found or the geocoder fails. */
    Optional<Coordinates> geocode(String address);

    record Coordinates(double latitude, double longitude) {
    }
}
