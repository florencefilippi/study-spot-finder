package com.studyspotfinder.studyspot.stories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.studyspotfinder.studyspot.model.Spot;

// US-8 Contributor adds a spot, US-9 edits a spot, US-10 deletes a spot,
// US-15 Tags on contributor spots
class ContributorSpotStoriesTest extends StoryTestBase {

    // replace one field of validForm
    private RequestPostProcessor replace(String name, String value) {
        return request -> {
            request.setParameter(name, value);
            return request;
        };
    }
    
    private MockHttpServletRequestBuilder validForm(MockHttpServletRequestBuilder request) {
        return request.with(asContributor()).with(csrf())
                .param("name", "Study Nook")
                .param("type", "Academic & Study Space")
                .param("address", "8888 University Dr, Burnaby, BC")
                .param("openingHours", "8am-10pm")
                .param("description", "Quiet room with outlets");
    }

    private String page(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andReturn().getResponse().getContentAsString();
    }

    // ---------------- US-8 add ----------------

    @Test
    @DisplayName("US-8 success: a contributor adds a spot and it appears in their list")
    void contributorAddsSpot() throws Exception {
        mvc.perform(validForm(post("/contributor/spots")))
                .andExpect(redirectedUrl("/contributor/spots"));

        List<Spot> mine = spots.findByOwnerUsername("testcontributor");
        assertThat(mine).hasSize(1);
        Spot saved = mine.get(0);
        assertThat(saved.getName()).isEqualTo("Study Nook");
        assertThat(saved.getOwnerUsername()).isEqualTo("testcontributor");
        // the address was turned into coordinates
        assertThat(saved.getLatitude()).isEqualTo(LAT);
        assertThat(saved.getLongitude()).isEqualTo(LON);

        String list = page(get("/contributor/spots").with(asContributor()));
        assertThat(list).contains("Study Nook");
    }

    @Test
    @DisplayName("US-8 failure: an empty name is rejected")
    void addNeedsName() throws Exception {
        String result = page(validForm(post("/contributor/spots")).with(replace("name", "")));
        assertThat(result).contains("Name is required");
        assertThat(spots.findByOwnerUsername("testcontributor")).isEmpty();
    }

    @Test
    @DisplayName("US-8 failure: a name over 100 characters is rejected")
    void addRejectsLongName() throws Exception {
        String result = page(validForm(post("/contributor/spots")).with(replace("name", "x".repeat(101))));
        assertThat(result).contains("100 characters or less");
        assertThat(spots.findByOwnerUsername("testcontributor")).isEmpty();
    }

    @Test
    @DisplayName("US-8 failure: no type, or a type that is not in the list, is rejected")
    void addRejectsBadType() throws Exception {
        assertThat(page(validForm(post("/contributor/spots")).with(replace("type", "")))).contains("Pick a type");
        assertThat(page(validForm(post("/contributor/spots")).with(replace("type", "Spaceship"))))
                .contains("Pick a type from the list");
        assertThat(spots.findByOwnerUsername("testcontributor")).isEmpty();
    }

    @Test
    @DisplayName("US-8 failure: an empty address is rejected")
    void addNeedsAddress() throws Exception {
        String result = page(validForm(post("/contributor/spots")).with(replace("address", "")));
        assertThat(result).contains("Address is required");
        assertThat(spots.findByOwnerUsername("testcontributor")).isEmpty();
    }

    @Test
    @DisplayName("US-8 failure: an address that cannot be found is rejected")
    void addRejectsUnknownAddress() throws Exception {
        when(geocodingService.geocode(anyString())).thenReturn(Optional.empty());
        String result = page(validForm(post("/contributor/spots")));
        assertThat(result).contains("Could not find coordinates");
        assertThat(spots.findByOwnerUsername("testcontributor")).isEmpty();
    }

    @Test
    @DisplayName("US-8 failure: a regular user cannot open the add page or post a spot")
    void userCannotAddSpot() throws Exception {
        mvc.perform(get("/contributor/spots/new").with(asUser())).andExpect(status().isForbidden());
        mvc.perform(post("/contributor/spots").with(asUser()).with(csrf())
                        .param("name", "Sneaky").param("type", "Cafe").param("address", "1 Main St"))
                .andExpect(status().isForbidden());
        assertThat(spots.findByOwnerUsername("testuser")).isEmpty();
    }

    // ---------------- US-9 edit ----------------

    @Test
    @DisplayName("US-9 success: the owner edits a spot and the changes are saved")
    void ownerEditsSpot() throws Exception {
        Spot spot = saveSpot("testcontributor", "Study Nook");

        String form = page(get("/contributor/spots/" + spot.getId() + "/edit").with(asContributor()));
        assertThat(form).contains("Study Nook");

        mvc.perform(validForm(post("/contributor/spots/" + spot.getId()))
                        .with(replace("name", "Study Nook 2"))
                        .with(replace("openingHours", "9am-9pm")))
                .andExpect(redirectedUrl("/contributor/spots"));

        Spot changed = spots.findById(spot.getId()).orElseThrow();
        assertThat(changed.getName()).isEqualTo("Study Nook 2");
        assertThat(changed.getOpeningHours()).isEqualTo("9am-9pm");
    }

    @Test
    @DisplayName("US-9 failure: invalid changes are rejected and the old values stay")
    void invalidEditKeepsOldValues() throws Exception {
        Spot spot = saveSpot("testcontributor", "Study Nook");
        String result = page(validForm(post("/contributor/spots/" + spot.getId())).with(replace("name", "")));
        assertThat(result).contains("Name is required");
        assertThat(spots.findById(spot.getId()).orElseThrow().getName()).isEqualTo("Study Nook");
    }

    @Test
    @DisplayName("US-9 failure: another contributor cannot edit my spot")
    void otherContributorCannotEdit() throws Exception {
        Spot spot = saveSpot("testcontributor", "Study Nook");
        mvc.perform(get("/contributor/spots/" + spot.getId() + "/edit").with(asOtherContributor()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/contributor/spots/" + spot.getId()).with(asOtherContributor()).with(csrf())
                        .param("name", "Hijacked").param("type", "Cafe").param("address", "1 Main St"))
                .andExpect(status().isForbidden());
        assertThat(spots.findById(spot.getId()).orElseThrow().getName()).isEqualTo("Study Nook");
    }

    @Test
    @DisplayName("US-9 failure: editing a spot that does not exist gives not found")
    void editMissingSpot() throws Exception {
        mvc.perform(get("/contributor/spots/999999/edit").with(asContributor()))
                .andExpect(status().isNotFound());
    }

    // ---------------- US-10 delete ----------------

    @Test
    @DisplayName("US-10 success: the owner deletes a spot")
    void ownerDeletesSpot() throws Exception {
        Spot spot = saveSpot("testcontributor", "Study Nook");
        mvc.perform(post("/contributor/spots/" + spot.getId() + "/delete").with(asContributor()).with(csrf()))
                .andExpect(redirectedUrl("/contributor/spots"));
        assertThat(spots.findById(spot.getId())).isEmpty();

        String list = page(get("/contributor/spots").with(asContributor()));
        assertThat(list).contains("You have not added any study spots yet.");
    }

    @Test
    @DisplayName("US-10 failure: another contributor cannot delete my spot")
    void otherContributorCannotDelete() throws Exception {
        Spot spot = saveSpot("testcontributor", "Study Nook");
        mvc.perform(post("/contributor/spots/" + spot.getId() + "/delete").with(asOtherContributor()).with(csrf()))
                .andExpect(status().isForbidden());
        assertThat(spots.findById(spot.getId())).isPresent();
    }

    @Test
    @DisplayName("US-10 failure: a delete without the CSRF token is refused")
    void deleteNeedsCsrfToken() throws Exception {
        Spot spot = saveSpot("testcontributor", "Study Nook");
        mvc.perform(post("/contributor/spots/" + spot.getId() + "/delete").with(asContributor()))
                .andExpect(status().isForbidden());
        assertThat(spots.findById(spot.getId())).isPresent();
    }

    // ---------------- US-15 tags ----------------

    @Test
    @DisplayName("US-15 success: tags are cleaned up, saved and shown in the list")
    void tagsAreSaved() throws Exception {
        mvc.perform(validForm(post("/contributor/spots")).param("tags", "Quiet, WiFi ,quiet"))
                .andExpect(redirectedUrl("/contributor/spots"));

        Spot saved = spots.findByOwnerUsername("testcontributor").get(0);
        assertThat(saved.getTags()).isEqualTo("quiet,wifi");
        assertThat(saved.getTagList()).containsExactly("quiet", "wifi");

        String list = page(get("/contributor/spots").with(asContributor()));
        assertThat(list).contains(">quiet<").contains(">wifi<");
    }

    @Test
    @DisplayName("US-15 success: tags are optional")
    void tagsAreOptional() throws Exception {
        mvc.perform(validForm(post("/contributor/spots")))
                .andExpect(redirectedUrl("/contributor/spots"));
        assertThat(spots.findByOwnerUsername("testcontributor").get(0).getTagList()).isEmpty();
    }

    @Test
    @DisplayName("US-15 success: the edit form shows the saved tags and they can be changed")
    void tagsCanBeEdited() throws Exception {
        Spot spot = saveSpot("testcontributor", "Study Nook"); // saved with quiet,outlets
        String form = page(get("/contributor/spots/" + spot.getId() + "/edit").with(asContributor()));
        assertThat(form).contains("quiet, outlets");

        mvc.perform(validForm(post("/contributor/spots/" + spot.getId())).param("tags", "group study"))
                .andExpect(redirectedUrl("/contributor/spots"));
        assertThat(spots.findById(spot.getId()).orElseThrow().getTagList()).containsExactly("group study");
    }

    @Test
    @DisplayName("US-15 failure: more than 5 tags are rejected")
    void tooManyTags() throws Exception {
        String result = page(validForm(post("/contributor/spots")).param("tags", "a,b,c,d,e,f"));
        assertThat(result).contains("at most 5 tags");
        assertThat(spots.findByOwnerUsername("testcontributor")).isEmpty();
    }

    @Test
    @DisplayName("US-15 failure: a tag over 20 characters is rejected")
    void tagTooLong() throws Exception {
        String result = page(validForm(post("/contributor/spots")).param("tags", "x".repeat(21)));
        assertThat(result).contains("20 characters or less");
        assertThat(spots.findByOwnerUsername("testcontributor")).isEmpty();
    }

    @Test
    @DisplayName("US-15 failure: tags with symbols or HTML are rejected")
    void tagWithSymbols() throws Exception {
        String result = page(validForm(post("/contributor/spots")).param("tags", "<script>alert(1)</script>"));
        assertThat(result).contains("letters, numbers, spaces and hyphens");
        assertThat(spots.findByOwnerUsername("testcontributor")).isEmpty();
    }
}
