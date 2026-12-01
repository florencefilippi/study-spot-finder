package com.studyspotfinder.studyspot.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "spots")
public class Spot {

    // location ids for contributor spots look like spot spot/5
    // GeoJSON spots use sfu/... and node/.. so thest cant clash
    public static final String LOCATION_PREFIX = "spot/";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) 
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String type;

    private String address;
    
    private double latitude;
    private double longitude;

    @Column(length = 1000)
    private String description;

    private String openingHours;

    // comma separated, lowercase, for example "quiet,outlets" (see SpotTags)
    @Column(length = 255)
    private String tags;

    // Username of the contributor who created the spot 
    @Column(nullable = false)
    private String ownerUsername;

    protected Spot() { } 

    public Spot(String ownerUsername) {
        this.ownerUsername = ownerUsername;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }
    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getOpeningHours() { return openingHours; }
    public void setOpeningHours(String openingHours) { this.openingHours = openingHours; }
    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }
    // the tags as a list, used by the tables and the map API
    public java.util.List<String> getTagList() { return SpotTags.toList(tags); }
    public String getOwnerUsername() { return ownerUsername; }

    // the id reviews and details page use for this spot
    public String getLocationId() {return LOCATION_PREFIX + id;}
}
