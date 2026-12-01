package com.studyspotfinder.studyspot.stories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.studyspotfinder.studyspot.model.Profile;
import com.studyspotfinder.studyspot.model.User;
import com.studyspotfinder.studyspot.repository.ProfileRepository;
import com.studyspotfinder.studyspot.repository.UserRepository;

// US-7 User profile
class ProfileStoriesTest extends StoryTestBase {

    @Autowired
    private UserRepository users;

    @Autowired
    private ProfileRepository profiles;

    @Test
    @DisplayName("US-7 success: a user saves name, school and major, then lands on the home page")
    void userSavesProfile() throws Exception {
        mvc.perform(post("/profile").with(asUser()).with(csrf())
                        .param("name", "Alex Kim")
                        .param("school", "SFU")
                        .param("major", "Computer Science"))
                .andExpect(redirectedUrl("/home"));

        User user = users.findByUsername("testuser").orElseThrow();
        Profile saved = profiles.findByUser(user).orElseThrow();
        assertThat(saved.getName()).isEqualTo("Alex Kim");
        assertThat(saved.getSchool()).isEqualTo("SFU");
        assertThat(saved.getMajor()).isEqualTo("Computer Science");
    }

    @Test
    @DisplayName("US-7 success: editing an existing profile saves the change and shows a confirmation")
    void userEditsProfile() throws Exception {
        mvc.perform(post("/profile").with(asUser()).with(csrf())
                .param("name", "Alex Kim").param("school", "SFU").param("major", "CS"));

        mvc.perform(post("/profile").with(asUser()).with(csrf())
                        .param("name", "Alex K.").param("school", "SFU").param("major", "CS"))
                .andExpect(redirectedUrl("/profile?saved"));

        User user = users.findByUsername("testuser").orElseThrow();
        assertThat(profiles.findByUser(user).orElseThrow().getName()).isEqualTo("Alex K.");
    }

    @Test
    @DisplayName("US-7 success: a contributor saves company and location name instead of school and major")
    void contributorSavesBusinessFields() throws Exception {
        mvc.perform(post("/profile").with(asContributor()).with(csrf())
                        .param("name", "Susie")
                        .param("company", "Starbucks")
                        .param("locationName", "Starbucks Cafe"))
                .andExpect(redirectedUrl("/home"));

        User user = users.findByUsername("testcontributor").orElseThrow();
        Profile saved = profiles.findByUser(user).orElseThrow();
        assertThat(saved.getCompany()).isEqualTo("Starbucks");
        assertThat(saved.getLocationName()).isEqualTo("Starbucks Cafe");
        assertThat(saved.getSchool()).isNull();

        String page = mvc.perform(get("/profile").with(asContributor()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(page).contains("Starbucks");
    }

    @Test
    @DisplayName("US-7 failure: a profile without a name is rejected")
    void profileNeedsName() throws Exception {
        mvc.perform(post("/profile").with(asUser()).with(csrf())
                        .param("school", "SFU"))
                .andExpect(status().isBadRequest());
        User user = users.findByUsername("testuser").orElseThrow();
        assertThat(profiles.findByUser(user)).isEmpty();
    }

    @Test
    @DisplayName("US-7 failure: the profile page needs a login")
    void profileNeedsLogin() throws Exception {
        mvc.perform(get("/profile")).andExpect(redirectedUrlPattern("**/login"));
    }
}
