package com.studyspotfinder.studyspot.controller;
import com.studyspotfinder.studyspot.model.BusinessRequest;
import com.studyspotfinder.studyspot.model.BusinessRequestStatus;
import com.studyspotfinder.studyspot.model.Suggestion;
import com.studyspotfinder.studyspot.model.SuggestionStatus;
import com.studyspotfinder.studyspot.repository.BusinessRequestRepository;
import com.studyspotfinder.studyspot.repository.ReviewRepository;
import com.studyspotfinder.studyspot.repository.SavedSpotRepository;
import com.studyspotfinder.studyspot.repository.SpotRepository;                
import com.studyspotfinder.studyspot.repository.SuggestionRepository;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import com.studyspotfinder.studyspot.repository.ProfileRepository;
import com.studyspotfinder.studyspot.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;             
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import com.studyspotfinder.studyspot.model.Role;
import com.studyspotfinder.studyspot.model.Spot;
import com.studyspotfinder.studyspot.model.User;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.Optional;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;
    private final SuggestionRepository suggestionRepository;
    private final BusinessRequestRepository businessRequestRepository;
    private final ReviewRepository reviewRepository;   
    private final SpotRepository spotRepository;
    private final SavedSpotRepository savedSpotRepository;

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH).withZone(ZoneId.of("America/Vancouver"));

    public AdminController(UserRepository userRepository, ProfileRepository profileRepository,
                           SuggestionRepository suggestionRepository,
                           BusinessRequestRepository businessRequestRepository,
                           ReviewRepository reviewRepository,     
                           SpotRepository spotRepository,
                           SavedSpotRepository savedSpotRepository) {        
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.suggestionRepository = suggestionRepository;
        this.businessRequestRepository = businessRequestRepository;
        this.reviewRepository = reviewRepository;   
        this.spotRepository = spotRepository;   
        this.savedSpotRepository = savedSpotRepository;     
    }

    @GetMapping("/users")
    public String listUsers(Model model, Principal principal) {
        model.addAttribute("users", userRepository.findAll(Sort.by("username")));
        model.addAttribute("roles", Role.values());
        model.addAttribute("currentUsername", principal.getName());
        return "admin-users";
    }

    @PostMapping("/users/{id}/role")
    public String changeRole(@PathVariable Long id, @RequestParam Role role, Principal principal, RedirectAttributes redirect) {
        Optional<User> found = userRepository.findById(id);
        if (found.isEmpty()) {
            redirect.addFlashAttribute("error", "User not found.");
            return "redirect:/admin/users";
        }

        User user = found.get();
        if (user.getUsername().equals(principal.getName())) {
            redirect.addFlashAttribute("error", "You can't change your own role.");
            return "redirect:/admin/users";
        }

        user.setRole(role);
        userRepository.save(user);
        redirect.addFlashAttribute("success", "Changed " + user.getUsername() + "'s role to " + role + ".");
        return "redirect:/admin/users";
    }

    @Transactional   
    @PostMapping("/users/{id}/delete")
    public String deleteUser(@PathVariable Long id,
                         Principal principal,
                         RedirectAttributes redirect) {

        Optional<User> found = userRepository.findById(id);
        if (found.isEmpty()) {
            redirect.addFlashAttribute("error", "User not found.");
            return "redirect:/admin/users";
        }

        User user = found.get();
        if (user.getUsername().equals(principal.getName())) {
            redirect.addFlashAttribute("error", "You can't delete your own account.");
            return "redirect:/admin/users";
        }

        reviewRepository.deleteByAuthor(user);

        // saves point at user so they must go before user does
        savedSpotRepository.deleteByUser(user);

        // reviews other people wrote on this users spots before spots are deleted
        for (Spot spot : spotRepository.findByOwnerUsername(user.getUsername())) {
            reviewRepository.deleteByLocationId(spot.getLocationId());
            savedSpotRepository.deleteBySpotId(spot.getLocationId());
        }

        spotRepository.deleteByOwnerUsername(user.getUsername());
        profileRepository.findByUser(user).ifPresent(profileRepository::delete);
        userRepository.delete(user);

        redirect.addFlashAttribute("success", "Deleted user " + user.getUsername() + ".");
        return "redirect:/admin/users";
    }

    @GetMapping("/suggestions")
    public String listSuggestions(Model model) {
        model.addAttribute("suggestions",
                suggestionRepository.findByStatusOrderByCreatedAtAsc(SuggestionStatus.PENDING));
        model.addAttribute("dateFormat", DATE_FORMAT);
        return "admin-suggestions";
    }

    @PostMapping("/suggestions/{id}/approve")
    public String approveSuggestion(@PathVariable Long id, RedirectAttributes redirect) {
        Optional<Suggestion> found = findPending(id);
        if (found.isEmpty()) {
            redirect.addFlashAttribute("error", "That suggestion doesn't exist or was already reviewed.");
            return "redirect:/admin/suggestions";
        }

        Suggestion suggestion = found.get();
        suggestion.setStatus(SuggestionStatus.APPROVED);
        suggestionRepository.save(suggestion);
        redirect.addFlashAttribute("success", "Approved \"" + suggestion.getName() + "\".");
        return "redirect:/admin/suggestions";
    }

    @PostMapping("/suggestions/{id}/reject")
    public String rejectSuggestion(@PathVariable Long id,
                                   @RequestParam(defaultValue = "") String reason,
                                   RedirectAttributes redirect) {
        Optional<Suggestion> found = findPending(id);
        if (found.isEmpty()) {
            redirect.addFlashAttribute("error", "That suggestion doesn't exist or was already reviewed.");
            return "redirect:/admin/suggestions";
        }

        String trimmed = reason.trim();
        if (trimmed.length() > 500) {
            redirect.addFlashAttribute("error", "The reason must be 500 characters or less.");
            return "redirect:/admin/suggestions";
        }

        Suggestion suggestion = found.get();
        suggestion.setStatus(SuggestionStatus.REJECTED);
        suggestion.setRejectionReason(trimmed.isEmpty() ? null : trimmed);
        suggestionRepository.save(suggestion);
        redirect.addFlashAttribute("success", "Rejected \"" + suggestion.getName() + "\".");
        return "redirect:/admin/suggestions";
    }

    // only PENDING suggestions can be approved or rejected
    private Optional<Suggestion> findPending(Long id) {
        return suggestionRepository.findById(id)
                .filter(s -> s.getStatus() == SuggestionStatus.PENDING);
    }

    @GetMapping("/business-requests")
    public String listBusinessRequests(Model model) {
        model.addAttribute("requests",
                businessRequestRepository.findByStatusOrderByCreatedAtAsc(BusinessRequestStatus.PENDING));
        model.addAttribute("dateFormat", DATE_FORMAT);
        return "admin-business-requests";
    }

    @PostMapping("/business-requests/{id}/approve")
    public String approveBusinessRequest(@PathVariable Long id, RedirectAttributes redirect) {
        Optional<BusinessRequest> found = findPendingRequest(id);
        if (found.isEmpty()) {
            redirect.addFlashAttribute("error", "That request doesn't exist or was already reviewed.");
            return "redirect:/admin/business-requests";
        }

        BusinessRequest req = found.get();
        Optional<User> user = userRepository.findByUsername(req.getUsername());
        if (user.isEmpty()) {
            // the account was deleted after asking
            req.setStatus(BusinessRequestStatus.REJECTED);
            req.setRejectionReason("Account no longer exists.");
            businessRequestRepository.save(req);
            redirect.addFlashAttribute("error", "That account no longer exists, so the request was closed.");
            return "redirect:/admin/business-requests";
        }

        // promote them to contributor (takes effect at their next login)
        user.get().setRole(Role.CONTRIBUTOR);
        userRepository.save(user.get());
        req.setStatus(BusinessRequestStatus.APPROVED);
        businessRequestRepository.save(req);

        redirect.addFlashAttribute("success",
                "Approved " + req.getUsername() + " as a business owner for \"" + req.getBusinessName() + "\".");
        return "redirect:/admin/business-requests";
    }

    @PostMapping("/business-requests/{id}/reject")
    public String rejectBusinessRequest(@PathVariable Long id,
                                        @RequestParam(defaultValue = "") String reason,
                                        RedirectAttributes redirect) {
        Optional<BusinessRequest> found = findPendingRequest(id);
        if (found.isEmpty()) {
            redirect.addFlashAttribute("error", "That request doesn't exist or was already reviewed.");
            return "redirect:/admin/business-requests";
        }

        String trimmed = reason.trim();
        if (trimmed.length() > 500) {
            redirect.addFlashAttribute("error", "The reason must be 500 characters or less.");
            return "redirect:/admin/business-requests";
        }

        BusinessRequest req = found.get();
        req.setStatus(BusinessRequestStatus.REJECTED);
        req.setRejectionReason(trimmed.isEmpty() ? null : trimmed);
        businessRequestRepository.save(req);

        redirect.addFlashAttribute("success", "Rejected the request from " + req.getUsername() + ".");
        return "redirect:/admin/business-requests";
    }

    // only PENDING requests can be approved or rejected
    private Optional<BusinessRequest> findPendingRequest(Long id) {
        return businessRequestRepository.findById(id)
                .filter(r -> r.getStatus() == BusinessRequestStatus.PENDING);
    }
}