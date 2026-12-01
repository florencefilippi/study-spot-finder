package com.studyspotfinder.studyspot.stories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.studyspotfinder.studyspot.model.Spot;

// US-6 Study spot map, US-11 Contributor spots on the map, US-12 Map search
class MapStoriesTest extends StoryTestBase {

    private String body(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request)
            throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    

    @Test
    @DisplayName("US-6 success: the map page opens with the filter box and the map")
    void mapPageOpens() throws Exception {
        String page = body(get("/map").with(asUser()));
        assertThat(page).contains("id=\"map\"").contains("id=\"cafeToggle\"");
    }

    @Test
    @DisplayName("US-6 failure: the map needs a login")
    void mapNeedsLogin() throws Exception {
        mvc.perform(get("/map")).andExpect(redirectedUrlPattern("**/login"));
    }



    @Test
    @DisplayName("US-11 success: the map has a Contributor spots toggle")
    void mapHasContributorToggle() throws Exception {
        assertThat(body(get("/map").with(asUser()))).contains("id=\"contributorToggle\"");
    }

    @Test
    @DisplayName("US-11 success: /api/spots lists contributor spots as GeoJSON for any role")
    void apiListsContributorSpots() throws Exception {
        Spot spot = saveSpot("testcontributor", "Study Nook");

        for (var viewer : new org.springframework.test.web.servlet.request.RequestPostProcessor[] {
                asUser(), asContributor(), asAdmin() }) {
            String json = body(get("/api/spots").with(viewer));
            assertThat(json).contains("\"type\":\"FeatureCollection\"");
            assertThat(json).contains("\"id\":\"spot/" + spot.getId() + "\"");
            assertThat(json).contains("\"name\":\"Study Nook\"");
            assertThat(json).contains("\"owner\":\"testcontributor\"");
           
            assertThat(json).contains("\"coordinates\":[" + LON + "," + LAT + "]");
        }
    }

    @Test
    @DisplayName("US-11 success: the API includes each spot's tags")
    void apiIncludesTags() throws Exception {
        saveSpot("testcontributor", "Study Nook"); // tags quiet,outlets
        assertThat(body(get("/api/spots").with(asUser()))).contains("\"tags\":[\"quiet\",\"outlets\"]");
    }

    @Test
    @DisplayName("US-11 success: a deleted spot disappears from the API")
    void deletedSpotLeavesApi() throws Exception {
        Spot spot = saveSpot("testcontributor", "Study Nook");
        spots.delete(spot);
        assertThat(body(get("/api/spots").with(asUser()))).doesNotContain("Study Nook");
    }

    @Test
    @DisplayName("US-11 failure: the spot data needs a login")
    void apiNeedsLogin() throws Exception {
        saveSpot("testcontributor", "Study Nook");
        mvc.perform(get("/api/spots")).andExpect(redirectedUrlPattern("**/login"));
    }

    

    @Test
    @DisplayName("US-12 success: the map page loads the search control")
    void mapLoadsSearchControl() throws Exception {
        assertThat(body(get("/map").with(asUser()))).contains("leaflet-search");
    }
}
