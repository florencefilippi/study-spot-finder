package com.studyspotfinder.studyspot.controller;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.studyspotfinder.studyspot.model.SavedSpot;
import com.studyspotfinder.studyspot.model.Spot;
import com.studyspotfinder.studyspot.repository.SpotRepository;
import com.studyspotfinder.studyspot.repository.SavedSpotRepository;
import org.springframework.web.bind.annotation.ResponseBody;


@RestController
public class SpotApiController {

    private final SavedSpotRepository savedSpotRepository;
    private final SpotRepository spots;

    public SpotApiController(SpotRepository spots, SavedSpotRepository savedSpotRepository) {
        this.spots = spots;
        this.savedSpotRepository = savedSpotRepository;
    }

    @GetMapping("/api/spots")
    public Map<String, Object> allSpots() {
        List<Map<String, Object>> features = new ArrayList<>();

        for (Spot s : spots.findAll()) {
            Map<String, Object> geometry = new LinkedHashMap<>();
            geometry.put("type", "Point");
            geometry.put("coordinates", List.of(s.getLongitude(), s.getLatitude()));

            Map<String, Object> props = new LinkedHashMap<>();
            props.put("name", s.getName());
            props.put("type", s.getType());
            props.put("description", s.getDescription());
            props.put("opening_hours", s.getOpeningHours());
            props.put("owner", s.getOwnerUsername());

            Map<String, Object> feature = new LinkedHashMap<>();
            feature.put("type", "Feature");
            // spot/<id> so popup shows view details and reviews
            feature.put("id", s.getLocationId());
            feature.put("geometry", geometry);
            feature.put("properties", props);
            features.add(feature);
        }

        Map<String, Object> collection = new LinkedHashMap<>();
        collection.put("type", "FeatureCollection");
        collection.put("features", features);
        return collection;
    }

    // This mapping is used to know how many people saved each location (cafes, sfu spots and 
    // contributor spots)
    @GetMapping("/api/saved/counts")
    @ResponseBody 
    public Map<String, Long> getSaveCounts() {
        List<SavedSpot> allSaves = savedSpotRepository.findAll();

        Map<String, Long> counts = new HashMap<>();
        for(SavedSpot s : allSaves){
            String id = s.getSpotId();
            counts.put(id, counts.getOrDefault(id, 0L) + 1);
        }
    
        return counts;
    }
    
}