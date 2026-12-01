package com.studyspotfinder.studyspot.stories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.studyspotfinder.studyspot.model.BusinessRequest;
import com.studyspotfinder.studyspot.model.BusinessRequestStatus;
import com.studyspotfinder.studyspot.model.Profile;
import com.studyspotfinder.studyspot.model.Role;
import com.studyspotfinder.studyspot.model.User;
import com.studyspotfinder.studyspot.repository.BusinessRequestRepository;
import com.studyspotfinder.studyspot.repository.ProfileRepository;
import com.studyspotfinder.studyspot.repository.UserRepository;

// US-13 Admin manages users (and approves contributor requests)
class AdminStoriesTest extends StoryTestBase {

    @Autowired
    private UserRepository users;

    @Autowired
    private ProfileRepository profiles;

    @Autowired
    private BusinessRequestRepository businessRequests;

    private Long idOf(String username) {
        return users.findByUsername(username).orElseThrow().getId();
    }

    @Test
    @DisplayName("US-13 success: the admin sees every account in the users table")
    void adminSeesAllUsers() throws Exception {
        String page = mvc.perform(get("/admin/users").with(asAdmin()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(page).contains("testadmin").contains("testcontributor").contains("testuser");
    }

    @Test
    @DisplayName("US-13 success: the admin changes a user's role")
    void adminChangesRole() throws Exception {
        mvc.perform(post("/admin/users/" + idOf("testuser") + "/role").with(asAdmin()).with(csrf())
                        .param("role", "CONTRIBUTOR"))
                .andExpect(redirectedUrl("/admin/users"))
                .andExpect(flash().attribute("success", "Changed testuser's role to CONTRIBUTOR."));
        assertThat(users.findByUsername("testuser").orElseThrow().getRole()).isEqualTo(Role.CONTRIBUTOR);
    }

    @Test
    @DisplayName("US-13 success: the admin deletes a user, and their profile and spots go with them")
    void adminDeletesUser() throws Exception {
        User doomed = users.save(new User("doomed", "not-a-real-hash", Role.CONTRIBUTOR));
        Profile profile = new Profile(doomed);
        profile.setName("Doomed");
        profiles.save(profile);
        saveSpot("doomed", "Doomed Cafe");

        mvc.perform(post("/admin/users/" + doomed.getId() + "/delete").with(asAdmin()).with(csrf()))
                .andExpect(redirectedUrl("/admin/users"))
                .andExpect(flash().attribute("success", "Deleted user doomed."));

        assertThat(users.existsByUsername("doomed")).isFalse();
        assertThat(profiles.findAll()).noneMatch(p -> "Doomed".equals(p.getName()));
        assertThat(spots.findByOwnerUsername("doomed")).isEmpty();
    }

    @Test
    @DisplayName("US-13 failure: the admin cannot change their own role")
    void adminCannotChangeOwnRole() throws Exception {
        mvc.perform(post("/admin/users/" + idOf("testadmin") + "/role").with(asAdmin()).with(csrf())
                        .param("role", "USER"))
                .andExpect(flash().attribute("error", "You can't change your own role."));
        assertThat(users.findByUsername("testadmin").orElseThrow().getRole()).isEqualTo(Role.ADMIN);
    }

    @Test
    @DisplayName("US-13 failure: the admin cannot delete their own account")
    void adminCannotDeleteSelf() throws Exception {
        mvc.perform(post("/admin/users/" + idOf("testadmin") + "/delete").with(asAdmin()).with(csrf()))
                .andExpect(flash().attribute("error", "You can't delete your own account."));
        assertThat(users.existsByUsername("testadmin")).isTrue();
    }

    @Test
    @DisplayName("US-13 failure: deleting a user who no longer exists shows a message")
    void deleteMissingUser() throws Exception {
        mvc.perform(post("/admin/users/999999/delete").with(asAdmin()).with(csrf()))
                .andExpect(flash().attribute("error", "User not found."));
    }

    @Test
    @DisplayName("US-13 failure: contributors and users cannot use the admin actions")
    void nonAdminsCannotManageUsers() throws Exception {
        Long id = idOf("testuser");
        mvc.perform(get("/admin/users").with(asContributor())).andExpect(status().isForbidden());
        mvc.perform(post("/admin/users/" + id + "/role").with(asContributor()).with(csrf())
                        .param("role", "ADMIN"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/users/" + id + "/delete").with(asUser()).with(csrf()))
                .andExpect(status().isForbidden());
        assertThat(users.findByUsername("testuser").orElseThrow().getRole()).isEqualTo(Role.USER);
    }

    

    @Test
    @DisplayName("US-13 success: approving a business request makes the user a contributor")
    void adminApprovesBusinessRequest() throws Exception {
        users.save(new User("newcafe", "not-a-real-hash", Role.USER));
        BusinessRequest request = businessRequests.save(
                new BusinessRequest("newcafe", "Study Cafe", "8888 University Dr", "hello@studycafe.example"));

        mvc.perform(post("/admin/business-requests/" + request.getId() + "/approve").with(asAdmin()).with(csrf()))
                .andExpect(redirectedUrl("/admin/business-requests"));

        assertThat(users.findByUsername("newcafe").orElseThrow().getRole()).isEqualTo(Role.CONTRIBUTOR);
        assertThat(businessRequests.findById(request.getId()).orElseThrow().getStatus())
                .isEqualTo(BusinessRequestStatus.APPROVED);
    }

    @Test
    @DisplayName("US-13 success: rejecting a business request keeps the user a normal user")
    void adminRejectsBusinessRequest() throws Exception {
        users.save(new User("newcafe", "not-a-real-hash", Role.USER));
        BusinessRequest request = businessRequests.save(
                new BusinessRequest("newcafe", "Study Cafe", "8888 University Dr", "hello@studycafe.example"));

        mvc.perform(post("/admin/business-requests/" + request.getId() + "/reject").with(asAdmin()).with(csrf())
                        .param("reason", "Could not verify the business"))
                .andExpect(redirectedUrl("/admin/business-requests"));

        assertThat(users.findByUsername("newcafe").orElseThrow().getRole()).isEqualTo(Role.USER);
        assertThat(businessRequests.findById(request.getId()).orElseThrow().getStatus())
                .isEqualTo(BusinessRequestStatus.REJECTED);
    }

    @Test
    @DisplayName("US-13 failure: a business request cannot be approved twice")
    void requestCannotBeApprovedTwice() throws Exception {
        users.save(new User("newcafe", "not-a-real-hash", Role.USER));
        BusinessRequest request = businessRequests.save(
                new BusinessRequest("newcafe", "Study Cafe", "8888 University Dr", "hello@studycafe.example"));
        mvc.perform(post("/admin/business-requests/" + request.getId() + "/approve").with(asAdmin()).with(csrf()));

        mvc.perform(post("/admin/business-requests/" + request.getId() + "/approve").with(asAdmin()).with(csrf()))
                .andExpect(flash().attribute("error", "That request doesn't exist or was already reviewed."));
    }
}
