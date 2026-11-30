package com.studyspotfinder.studyspot.model;

// Basic info about one location so the rest of the app never touches GeoJSON
// id and name are never null
public record LocationSummary(
    String id,
    String name,
    String type,
    String description,
    String ownerUsername
) {
    // fix for EL1008E bug in the location-details html
    public String getId() { return id; }
    public String getName() { return name; }
    public String getType() { return type; }
    public String getDescription() { return description; }    
    public String getOwnerUsername() { return ownerUsername; }

    // true if this user added the spot
    // false for GeoJSON spots
    public boolean isOwnedBy(String username) {
        return ownerUsername != null && ownerUsername.equals(username);
    }
}