package com.studyspotfinder.studyspot.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.GenerationType;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Entity 
@Table(name = "saved_spots")
public class SavedSpot {
    
    @Id 
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    protected SavedSpot() {};

    @Column(nullable = false)
    private String spotName;

    @Column(nullable = false)
    private String spotId;

    @Column(nullable = true)
    private Double latitude;

    @Column(nullable = true)
    private Double longitude;

    public SavedSpot(User user, String spotName, String spotId, Double latitude, Double longitude){
        this.user = user;
        this.spotName = spotName;
        this.spotId = spotId;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    // Getters (We don't need to ability to set these variables)
    public User getUser(){
        return user;
    }
    public String getSpotName(){
        return spotName;
    }
    public String getSpotId(){
        return spotId;
    }
    public Long getId(){
        return id;
    }
    public Double getLatitude(){
        return latitude;
    }
    public Double getLongitude(){
        return longitude;
    }

    // Link to this spot on Google Maps (exact location if coordinates were saved)
    public String getMapsUrl(){
        String query = URLEncoder.encode(spotName, StandardCharsets.UTF_8);

        if(latitude != null && longitude != null){
            query = query +"+("+ latitude+ "," + longitude + ")";
        }
        return "https://www.google.com/maps/search/?api=1&query=" + query;
    }
}