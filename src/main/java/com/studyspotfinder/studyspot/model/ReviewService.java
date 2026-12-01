package com.studyspotfinder.studyspot.model;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.studyspotfinder.studyspot.repository.ReviewRepository;
import com.studyspotfinder.studyspot.repository.UserRepository;
import com.studyspotfinder.studyspot.service.LocationLookup;
import com.studyspotfinder.studyspot.service.LocationNotFoundException;
import com.studyspotfinder.studyspot.service.ReviewValidationException;



// all reviews here so the controller share them
@Service 
public class ReviewService {
    
    private static final String ALREADY_REVIEWED = "You've already reviewed this spot.";
    private static final String OWN_SPOT = "You can't review your own spot.";

    // dates are shown at b.c. time
    private static final DateTimeFormatter DATE_FORMAT = 
        DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH).withZone(ZoneId.of("America/Vancouver"));

    private final ReviewRepository reviewRepository;
    private final UserRepository userRepository;
    private final LocationLookup locationLookup;

    // constructor
    public ReviewService(ReviewRepository reviewRepository, UserRepository userRepository, LocationLookup locationLookup) {
        this.reviewRepository = reviewRepository;
        this.userRepository = userRepository;
        this.locationLookup = locationLookup;
    }

    // newest first
    // mine is set for current users review
    @Transactional(readOnly = true)
    public List<ReviewView> getReviewsForLocation(String locationId, String currentUsername) {
        // convert list into a stream
        return reviewRepository.findByLocationIdOrderByCreatedAtDesc(locationId).stream()
            .map(review -> toView(review, currentUsername)).toList();
    }

    public boolean hasReviewed(String username, String locationId) {
        return reviewRepository.existsByAuthor_UsernameAndLocationId(username, locationId);
    }

    // null if no reviews
    public Double getAverageRating(String locationId) {
        return reviewRepository.findAverageRating(locationId);
    }

    public long countRatings(String locationId) {
        return reviewRepository.countByLocationIdAndRatingIsNotNull(locationId);
    }

    // username always comes from the logged in user
    public Review addReview(String locationId, String username, String rawText, Integer rating) {
        // location must exist
        LocationSummary location = locationLookup.findById(locationId).orElseThrow(() -> new LocationNotFoundException(locationId));

        // contributors can review own spot
        if (location.isOwnedBy(username)) {
            throw new ReviewValidationException(OWN_SPOT);
        }

        String text = cleanText(rawText);
        checkRating(rating);

        // one review per user per location
        if (hasReviewed(username, locationId)) {
            throw new ReviewValidationException(ALREADY_REVIEWED);
        }

        // load logged in user
        User author = userRepository.findByUsername(username).orElseThrow(() -> new IllegalStateException("Logged in user not found: " + username));
        
        // save
        // if two submits arrive at same moment both could pass step 3 might need fix
        Review review = new Review(locationId, author, text, Instant.now());
        review.setRating(rating);
        return reviewRepository.saveAndFlush(review);
    }

    // returns the review only if it belongs to this user
    // 404 if doesnt exist, 403 if someone else wrote it
    @Transactional(readOnly = true)
    public Review findOwnedReview(Long id, String username) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (!review.getAuthor().getUsername().equals(username)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN); // not your review
        }

        return review;
    }

    // deletes users own review and returns location id for redirect
    @Transactional
    public String deleteReview(Long id, String username) {
        Review review = findOwnedReview(id, username);
        reviewRepository.delete(review);
        return review.getLocationId();
    }

    // changes the text of users own review
    @Transactional
    public Review updateReview(Long id, String username, String rawText, Integer rating) {
        Review review = findOwnedReview(id, username);

        // check first so review isnt half changed
        String text = cleanText(rawText);
        checkRating(rating);

        review.setText(text);
        review.setRating(rating);
        return  reviewRepository.save(review);
    }

    // deletes any review with no ownership check
    // only call from admin only URLs /admin/**
    @Transactional
    public String deleteAnyReview(Long id) {
        Review review = reviewRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        reviewRepository.delete(review);

        return review.getLocationId();
    }

    // deletes every review on one location
    // used when contributor spot is deleted
    @Transactional
    public void deleteReviewsForLocation(String locationId) {
        reviewRepository.deleteByLocationId(locationId);
    }

    // helper to map into ReviewView
    private ReviewView toView(Review review, String currentUsername) {
        String authorName = review.getAuthor().getUsername();
        boolean mine = currentUsername != null && currentUsername.equals(authorName);

        return new ReviewView(
            review.getId(),
            authorName, 
            review.getText(), 
            review.getRating(),
            DATE_FORMAT.format(review.getCreatedAt()),
            mine
        );
    }

    // Shared by add and edit
    // convert \r\n to \n before submitting
    private String cleanText(String rawText) {
        // Text. trim so surrounding spaces dont count
        String normalized = (rawText == null) ? "" : rawText.replace("\r\n", "\n");
        String cleaned = normalized.strip();

        if (cleaned.isEmpty()) {
            throw new ReviewValidationException("Review can't be empty.");
        }
        if (cleaned.length() > Review.MAX_TEXT_LENGTH) {
            throw new ReviewValidationException("Review must be " + Review.MAX_TEXT_LENGTH + " characters or fewer.");
        }

        return cleaned;
    }

    // shared by add and edit
    // select on page can be bypassed so check here
    private void checkRating(Integer rating) {
        if (rating == null) {
            throw new ReviewValidationException("Please choose a rating.");
        }
        if (rating < Review.MIN_RATING || rating > Review.MAX_RATING) {
            throw new ReviewValidationException("Rating must be between " + Review.MIN_RATING + " and " + Review.MAX_RATING + ".");
        }
    }
}
