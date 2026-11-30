package com.studyspotfinder.studyspot.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.studyspotfinder.studyspot.model.Review;
import com.studyspotfinder.studyspot.model.User;

public interface ReviewRepository extends JpaRepository<Review, Long>{
    
    // all reviews for a location with newest first
    // loads each reviews in same query
    @EntityGraph(attributePaths = "author")
    List<Review> findByLocationIdOrderByCreatedAtDesc(String locationId);

    // has the user reviewed this location
    boolean existsByAuthor_UsernameAndLocationId(String username, String locationId);

    // average of the 1 to 5 ratings for a location, null if none rated
    // skips null ratings
    @Query("select avg(r.rating) from Review r where r.locationId = :locationId")
    Double findAverageRating(@Param("locationId") String locationId);

    // how many reviews at this location have rating
    long countByLocationIdAndRatingIsNotNull(String locationId);
    // delete every review a user wrote (used when an admin deletes the user)
    void deleteByAuthor(User author);

    // delete every review on one location for when a contributor spot is deleted
    void deleteByLocationId(String locationId);
}
