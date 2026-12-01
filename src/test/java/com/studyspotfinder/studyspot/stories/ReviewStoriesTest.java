package com.studyspotfinder.studyspot.stories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;

import com.studyspotfinder.studyspot.repository.ReviewRepository;

// US-14 Reviews of study spots
class ReviewStoriesTest extends StoryTestBase {

    private static final String LOCATION = "node/338846654";

    @Autowired
    private ReviewRepository reviews;

    private RequestPostProcessor asSecondUser() {
        return SecurityMockMvcRequestPostProcessors.user("testcontributor").roles("CONTRIBUTOR");
    }

    private MvcResult postReview(RequestPostProcessor who, String text, String rating) throws Exception {
        return mvc.perform(post("/locations/reviews").with(who).with(csrf())
                        .param("locationId", LOCATION)
                        .param("text", text)
                        .param("rating", rating))
                .andReturn();
    }

    private String detailsPage(RequestPostProcessor who) throws Exception {
        return mvc.perform(get("/locations/details").param("id", LOCATION).with(who))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    @DisplayName("US-14 success: a review is saved and shown to other users with the author's name")
    void reviewIsSavedAndShown() throws Exception {
        MvcResult result = postReview(asUser(), "Quiet and has outlets", "4");
        assertThat(result.getResponse().getStatus()).isEqualTo(302);
        assertThat(result.getResponse().getRedirectedUrl()).startsWith("/locations/details");
        assertThat(reviews.existsByAuthor_UsernameAndLocationId("testuser", LOCATION)).isTrue();

        String page = detailsPage(asSecondUser());
        assertThat(page).contains("Quiet and has outlets").contains("testuser");
    }

    @Test
    @DisplayName("US-14 success: the details page shows the average rating")
    void averageRatingIsShown() throws Exception {
        postReview(asUser(), "Great", "5");
        postReview(asSecondUser(), "Okay", "3");
        assertThat(detailsPage(asUser())).contains("2 ratings");
    }

    @Test
    @DisplayName("US-14 failure: an empty review is rejected")
    void emptyReviewRejected() throws Exception {
        String page = postReview(asUser(), "   ", "4").getResponse().getContentAsString();
        assertThat(page).contains("be empty");
        assertThat(reviews.existsByAuthor_UsernameAndLocationId("testuser", LOCATION)).isFalse();
    }

    @Test
    @DisplayName("US-14 failure: a review without a rating is rejected")
    void ratingRequired() throws Exception {
        MvcResult result = mvc.perform(post("/locations/reviews").with(asUser()).with(csrf())
                        .param("locationId", LOCATION).param("text", "Nice place"))
                .andReturn();
        assertThat(result.getResponse().getContentAsString()).contains("choose a rating");
        assertThat(reviews.existsByAuthor_UsernameAndLocationId("testuser", LOCATION)).isFalse();
    }

    @Test
    @DisplayName("US-14 failure: a rating outside 1 to 5 is rejected")
    void ratingOutOfRange() throws Exception {
        String page = postReview(asUser(), "Nice place", "9").getResponse().getContentAsString();
        assertThat(page).contains("between 1 and 5");
        assertThat(reviews.existsByAuthor_UsernameAndLocationId("testuser", LOCATION)).isFalse();
    }

    @Test
    @DisplayName("US-14 failure: a review over 1000 characters is rejected")
    void reviewTooLong() throws Exception {
        String page = postReview(asUser(), "x".repeat(1001), "4").getResponse().getContentAsString();
        assertThat(page).contains("1000 characters");
        assertThat(reviews.existsByAuthor_UsernameAndLocationId("testuser", LOCATION)).isFalse();
    }

    @Test
    @DisplayName("US-14 failure: only one review per user per spot")
    void onlyOneReviewPerSpot() throws Exception {
        postReview(asUser(), "First review", "4");
        String page = postReview(asUser(), "Second review", "5").getResponse().getContentAsString();
        assertThat(page).contains("already reviewed");
        assertThat(reviews.findByLocationIdOrderByCreatedAtDesc(LOCATION)).hasSize(1);
    }

    @Test
    @DisplayName("US-14 failure: review text with HTML is shown as plain text")
    void htmlInReviewIsEscaped() throws Exception {
        postReview(asUser(), "<b>bold</b>", "4");
        String page = detailsPage(asSecondUser());
        assertThat(page).doesNotContain("<b>bold</b>").contains("&lt;b&gt;bold&lt;/b&gt;");
    }

    @Test
    @DisplayName("US-14 failure: reviews need a login")
    void reviewsNeedLogin() throws Exception {
        mvc.perform(post("/locations/reviews").with(csrf())
                        .param("locationId", LOCATION).param("text", "Hi").param("rating", "4"))
                .andExpect(redirectedUrlPattern("**/login"));
        mvc.perform(get("/locations/details").param("id", LOCATION))
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @DisplayName("US-14 failure: a spot that does not exist gives not found")
    void unknownSpot() throws Exception {
        mvc.perform(get("/locations/details").param("id", "node/0").with(asUser()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("US-14 failure: a user cannot edit or delete someone else's review")
    void cannotTouchOthersReview() throws Exception {
        postReview(asUser(), "My review", "4");
        Long id = reviews.findByLocationIdOrderByCreatedAtDesc(LOCATION).get(0).getId();

        mvc.perform(get("/locations/reviews/" + id + "/edit").with(asSecondUser()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/locations/reviews/" + id + "/delete").with(asSecondUser()).with(csrf()))
                .andExpect(status().isForbidden());
        assertThat(reviews.existsByAuthor_UsernameAndLocationId("testuser", LOCATION)).isTrue();
    }

    @Test
    @DisplayName("US-14 success: the author can delete their own review")
    void authorDeletesReview() throws Exception {
        postReview(asUser(), "My review", "4");
        Long id = reviews.findByLocationIdOrderByCreatedAtDesc(LOCATION).get(0).getId();

        mvc.perform(post("/locations/reviews/" + id + "/delete").with(asUser()).with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(reviews.existsByAuthor_UsernameAndLocationId("testuser", LOCATION)).isFalse();
    }
}
