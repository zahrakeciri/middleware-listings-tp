package com.app.listings.infrastructure.geo;

import com.app.listings.application.port.GeocodingPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.Optional;

/** Geocoding with Nominatim (OpenStreetMap). A failure never blocks the caller. */
@Component
public class NominatimGeocodingAdapter implements GeocodingPort {

    private static final Logger log = LoggerFactory.getLogger(NominatimGeocodingAdapter.class);

    private final RestClient client;

    public NominatimGeocodingAdapter(@Value("${listings.geo.endpoint}") String endpoint,
                                     @Value("${listings.geo.timeout-ms}") int timeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(timeoutMs));
        factory.setReadTimeout(Duration.ofMillis(timeoutMs));
        this.client = RestClient.builder()
                .baseUrl(endpoint)
                .requestFactory(factory)
                .defaultHeader("User-Agent", "listings-tp/1.0")
                .build();
    }

    @Override
    public Optional<Coordinates> geocode(String address) {
        try {
            Place[] places = client.get()
                    .uri("/search?format=json&limit=1&q={address}", address)
                    .retrieve()
                    .body(Place[].class);
            if (places == null || places.length == 0) {
                log.warn("Geocoding failed for '{}': no result", address);
                return Optional.empty();
            }
            return Optional.of(new Coordinates(
                    Double.parseDouble(places[0].lat()), Double.parseDouble(places[0].lon())));
        } catch (RuntimeException e) {
            log.warn("Geocoding failed for '{}': {}", address, e.getMessage());
            return Optional.empty();
        }
    }

    /** Nominatim sends lat and lon as strings. */
    private record Place(String lat, String lon) {
    }
}
