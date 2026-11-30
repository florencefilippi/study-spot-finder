package com.studyspotfinder.studyspot.service;

import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class GeocodingService {

    private final RestClient restClient;
    private final JsonMapper jsonMapper;
    private final String apiKey;
    
    
    public record Coordinates(double lat, double lon) {}

    public GeocodingService(
            RestClient.Builder builder,
            @Value("${geoapify.api-key}") String apiKey) {
        this.restClient = builder.baseUrl("https://api.geoapify.com").build();
        this.jsonMapper = JsonMapper.shared();
        this.apiKey = apiKey;
    }

    public Optional<Coordinates> geocode(String address) {
        if (address == null || address.isBlank()) {
            return Optional.empty();
        }

        String responseBody = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/v1/geocode/search")
                        .queryParam("text", address.trim())
                        .queryParam("limit", 1)
                        .queryParam("filter", "countrycode:ca")
                        .queryParam("apiKey", apiKey)
                        .build())
                .retrieve()
                .body(String.class);

        if (responseBody == null || responseBody.isBlank()) {
            return Optional.empty();
        }

        JsonNode body = jsonMapper.readTree(responseBody);
        JsonNode coords = body.path("features").path(0).path("geometry").path("coordinates");
        if (!coords.isArray() || coords.size() < 2) {
            return Optional.empty();
        }

        // GeoJSON returns [longitude, latitude]
        double lon = coords.get(0).asDouble();
        double lat = coords.get(1).asDouble();
        return Optional.of(new Coordinates(lat, lon));
    }
}
