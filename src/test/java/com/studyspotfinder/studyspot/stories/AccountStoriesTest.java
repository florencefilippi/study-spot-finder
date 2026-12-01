package com.studyspotfinder.studyspot.stories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.logout;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.studyspotfinder.studyspot.model.BusinessRequest;
import com.studyspotfinder.studyspot.model.Role;
import com.studyspotfinder.studyspot.model.User;
import com.studyspotfinder.studyspot.repository.BusinessRequestRepository;
import com.studyspotfinder.studyspot.repository.UserRepository;

// US-1 Registration, US-2 Login, US-3 Logout, US-4 Role-based views, US-5 Navigation
class AccountStoriesTest extends StoryTestBase {

    @Autowired
    private UserRepository users;

    @Autowired
    private BusinessRequestRepository businessRequests;

    // ---------------- US-1 Registration ----------------

    @Test
    @DisplayName("US-1 success: a valid signup creates a USER account and goes to the profile page")
    void signupCreatesAccount() throws Exception {
        mvc.perform(post("/signup").with(csrf())
                        .param("username", "newstudent")
                        .param("password", "password123")
                        .param("confirmPassword", "password123")
                        .param("role", "USER"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"));

        User saved = users.findByUsername("newstudent").orElseThrow();
        assertThat(saved.getRole()).isEqualTo(Role.USER);
        // the password is stored encrypted, never as typed
        assertThat(saved.getPassword()).isNotEqualTo("password123");
    }

    @Test
    @DisplayName("US-1 success: a contributor signup creates a pending business request")
    void contributorSignupCreatesBusinessRequest() throws Exception {
        mvc.perform(post("/signup").with(csrf())
                        .param("username", "newcafe")
                        .param("password", "password123")
                        .param("confirmPassword", "password123")
                        .param("role", "CONTRIBUTOR")
                        .param("businessName", "Study Cafe")
                        .param("businessAddress", "8888 University Dr, Burnaby, BC")
                        .param("businessContact", "hello@studycafe.example"))
                .andExpect(redirectedUrl("/profile"));

        // stays a normal user until an admin approves the business (see US-13)
        assertThat(users.findByUsername("newcafe").orElseThrow().getRole()).isEqualTo(Role.USER);
        BusinessRequest request = businessRequests.findFirstByUsernameOrderByCreatedAtDesc("newcafe").orElseThrow();
        assertThat(request.getBusinessName()).isEqualTo("Study Cafe");
    }

    @Test
    @DisplayName("US-1 failure: a username that already exists is rejected")
    void signupRejectsTakenUsername() throws Exception {
        String page = signupAndGetPage("testuser", "password123", "password123", "USER");
        assertThat(page).contains("Username already exists.");
        assertThat(users.findAll().stream().filter(u -> u.getUsername().equals("testuser"))).hasSize(1);
    }

    @Test
    @DisplayName("US-1 failure: a password shorter than 8 characters is rejected")
    void signupRejectsShortPassword() throws Exception {
        String page = signupAndGetPage("shortpass", "abc", "abc", "USER");
        assertThat(page).contains("at least 8 characters");
        assertThat(users.existsByUsername("shortpass")).isFalse();
    }

    @Test
    @DisplayName("US-1 failure: mismatched passwords are rejected")
    void signupRejectsMismatchedPasswords() throws Exception {
        String page = signupAndGetPage("mismatch", "password123", "password124", "USER");
        assertThat(page).contains("Passwords do not match.");
        assertThat(users.existsByUsername("mismatch")).isFalse();
    }

    @Test
    @DisplayName("US-1 failure: the ADMIN role cannot be chosen at signup")
    void signupRejectsAdminRole() throws Exception {
        String page = signupAndGetPage("sneaky", "password123", "password123", "ADMIN");
        assertThat(page).contains("Invalid Role");
        assertThat(users.existsByUsername("sneaky")).isFalse();
    }

    @Test
    @DisplayName("US-1 failure: a contributor signup without business details is rejected")
    void contributorSignupNeedsBusinessDetails() throws Exception {
        String page = signupAndGetPage("nobiz", "password123", "password123", "CONTRIBUTOR");
        assertThat(page).contains("business name");
        assertThat(users.existsByUsername("nobiz")).isFalse();
    }

    private String signupAndGetPage(String username, String password, String confirm, String role) throws Exception {
        return mvc.perform(post("/signup").with(csrf())
                        .param("username", username)
                        .param("password", password)
                        .param("confirmPassword", confirm)
                        .param("role", role))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    // ---------------- US-2 Login ----------------

    @Test
    @DisplayName("US-2 success: each role lands on its own page after login")
    void loginGoesToRolePage() throws Exception {
        mvc.perform(formLogin().user("testuser").password("testuserpassword"))
                .andExpect(authenticated().withUsername("testuser"))
                .andExpect(redirectedUrl("/home"));
        mvc.perform(formLogin().user("testcontributor").password("testcontributorpassword"))
                .andExpect(authenticated())
                .andExpect(redirectedUrl("/contributor"));
        mvc.perform(formLogin().user("testadmin").password("testadminpassword"))
                .andExpect(authenticated())
                .andExpect(redirectedUrl("/admin"));
    }

    @Test
    @DisplayName("US-2 failure: a wrong password keeps me on the login page")
    void loginRejectsWrongPassword() throws Exception {
        mvc.perform(formLogin().user("testuser").password("wrongpassword"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    @DisplayName("US-2 failure: an unknown username is rejected")
    void loginRejectsUnknownUser() throws Exception {
        mvc.perform(formLogin().user("nobody123").password("password123"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    @DisplayName("US-2 failure: protected pages redirect to the login page when logged out")
    void protectedPagesNeedLogin() throws Exception {
        mvc.perform(get("/map")).andExpect(redirectedUrlPattern("**/login"));
        mvc.perform(get("/home")).andExpect(redirectedUrlPattern("**/login"));
        mvc.perform(get("/profile")).andExpect(redirectedUrlPattern("**/login"));
    }

    // ---------------- US-3 Logout ----------------

    @Test
    @DisplayName("US-3 success: logging out returns to the login page")
    void logoutGoesToLogin() throws Exception {
        mvc.perform(logout())
                .andExpect(redirectedUrl("/login?logout"));
    }

    @Test
    @DisplayName("US-3 failure: after logging out, protected pages need a login again")
    void afterLogoutPagesAreProtected() throws Exception {
        // a request with no logged in user is what the browser sends after logout
        mvc.perform(get("/home")).andExpect(redirectedUrlPattern("**/login"));
    }

    // ---------------- US-4 Role-based views ----------------

    @Test
    @DisplayName("US-4 success: each role can open its own dashboard")
    void rolesOpenOwnDashboard() throws Exception {
        mvc.perform(get("/admin").with(asAdmin())).andExpect(status().isOk());
        mvc.perform(get("/contributor").with(asContributor())).andExpect(status().isOk());
        mvc.perform(get("/home").with(asUser())).andExpect(status().isOk());
    }

    @Test
    @DisplayName("US-4 failure: a user cannot open the admin or contributor pages")
    void userCannotOpenOtherRolePages() throws Exception {
        mvc.perform(get("/admin").with(asUser())).andExpect(status().isForbidden());
        mvc.perform(get("/admin/users").with(asUser())).andExpect(status().isForbidden());
        mvc.perform(get("/contributor").with(asUser())).andExpect(status().isForbidden());
        mvc.perform(get("/contributor/spots").with(asUser())).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("US-4 failure: admin and contributor cannot open each other's pages")
    void adminAndContributorAreSeparate() throws Exception {
        mvc.perform(get("/contributor/spots").with(asAdmin())).andExpect(status().isForbidden());
        mvc.perform(get("/admin/users").with(asContributor())).andExpect(status().isForbidden());
    }

    // ---------------- US-5 Navigation ----------------

    @Test
    @DisplayName("US-5 success: the home page has the open map button")
    void homePageHasMapButton() throws Exception {
        String page = mvc.perform(get("/home").with(asUser()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(page).contains("Open the map");
    }

    @Test
    @DisplayName("US-5 success: contributors get a Contributor link in the menu, users do not")
    void contributorLinkOnlyForContributors() throws Exception {
        String contributorPage = mvc.perform(get("/home").with(asContributor()))
                .andReturn().getResponse().getContentAsString();
        String userPage = mvc.perform(get("/home").with(asUser()))
                .andReturn().getResponse().getContentAsString();
        assertThat(contributorPage).contains("href=\"/contributor\"");
        assertThat(userPage).doesNotContain("href=\"/contributor\"");
    }
}
