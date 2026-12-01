package com.studyspotfinder.studyspot.controller;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;

import com.studyspotfinder.studyspot.model.Review;
import com.studyspotfinder.studyspot.model.ReviewService;
import com.studyspotfinder.studyspot.model.Spot;
import com.studyspotfinder.studyspot.model.SpotForm;
import com.studyspotfinder.studyspot.model.SpotTags;
import com.studyspotfinder.studyspot.repository.SavedSpotRepository;
import com.studyspotfinder.studyspot.repository.SpotRepository;
import com.studyspotfinder.studyspot.service.GeocodingService;

import jakarta.transaction.Transactional;
import jakarta.validation.Valid;

@Controller
@RequestMapping("/contributor/spots")
public class ContributorSpotController {

    private static final List<String> TYPES = List.of(
            "Cafe", "Library", "Academic & Study Space",
            "Indoor Seating", "Technical Seating", "Social Lounge");

    private final SpotRepository spots;
    private final GeocodingService geocodingService;
    private final ReviewService reviewService;
    private final SavedSpotRepository savedSpotRepository;

    public ContributorSpotController(
        SpotRepository spots,
        GeocodingService geocodingService,
        ReviewService reviewService,
        SavedSpotRepository savedSpotRepository
    ) {
        this.spots = spots;
        this.geocodingService = geocodingService;
        this.reviewService = reviewService;
        this.savedSpotRepository = savedSpotRepository;
    }

    @GetMapping
    public String list(Principal principal, Model model) {
        model.addAttribute("spots", spots.findByOwnerUsername(principal.getName()));
        return "contributor-spots";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        showForm(model, new SpotForm(), "/contributor/spots", "Add a study spot");
        return "spot-form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("spotForm") SpotForm form, BindingResult result,
                         Principal principal, Model model) {
        checkType(form, result);
        checkTags(form, result);
        if (result.hasErrors()) {
            showForm(model, form, "/contributor/spots", "Add a study spot");
            return "spot-form";
        }
        Spot spot = new Spot(principal.getName()); // the logged-in user becomes the owner
        try {
            copyInto(form, spot);
        } catch (IllegalArgumentException ex) {
            result.rejectValue("address", "address.notFound", ex.getMessage());
            showForm(model, form, "/contributor/spots", "Add a study spot");
            return "spot-form";
        }
        spots.save(spot);
        return "redirect:/contributor/spots";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Principal principal, Model model) {
        Spot spot = ownedSpot(id, principal);
        SpotForm form = new SpotForm();
        form.setName(spot.getName());
        form.setType(spot.getType());
        form.setAddress(spot.getAddress());
        form.setDescription(spot.getDescription());
        form.setOpeningHours(spot.getOpeningHours());
        form.setTags(SpotTags.toDisplay(spot.getTags()));
        showForm(model, form, "/contributor/spots/" + id, "Edit study spot");
        return "spot-form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("spotForm") SpotForm form,
                         BindingResult result, Principal principal, Model model) {
        Spot spot = ownedSpot(id, principal);
        checkType(form, result);
        checkTags(form, result);
        if (result.hasErrors()) {
            showForm(model, form, "/contributor/spots/" + id, "Edit study spot");
            return "spot-form";
        }
        try {
            copyInto(form, spot);
        } catch (IllegalArgumentException ex) {
            result.rejectValue("address", "address.notFound", ex.getMessage());
            showForm(model, form, "/contributor/spots/" + id, "Edit study spot");
            return "spot-form";
        }
        spots.save(spot);
        return "redirect:/contributor/spots";
    }
    
    @PostMapping("/{id}/delete")
    @Transactional
    public String delete(@PathVariable Long id, Principal principal) {
        Spot spot = ownedSpot(id, principal);

        // reviews store spot id as text so database wont remove them
        reviewService.deleteReviewsForLocation(spot.getLocationId());
        savedSpotRepository.deleteBySpotId(spot.getLocationId());

        spots.delete(spot);
        return "redirect:/contributor/spots";
    }
    
    private Spot ownedSpot(Long id, Principal principal) {
        Spot spot = spots.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!spot.getOwnerUsername().equals(principal.getName())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN); // not your spot
        }
        return spot;
    }

    private void checkType(SpotForm form, BindingResult result) {
        if (form.getType() != null && !form.getType().isBlank() && !TYPES.contains(form.getType())) {
            result.rejectValue("type", "type.invalid", "Pick a type from the list");
        }
    }

    
    private void checkTags(SpotForm form, BindingResult result) {
        try {
            SpotTags.normalize(form.getTags());
        } catch (IllegalArgumentException ex) {
            result.rejectValue("tags", "tags.invalid", ex.getMessage());
        }
    }

    private void copyInto(SpotForm form, Spot spot) {
    spot.setName(form.getName().trim());
    spot.setType(form.getType());
    spot.setDescription(form.getDescription());
    spot.setOpeningHours(form.getOpeningHours());
    spot.setTags(SpotTags.normalize(form.getTags()));

    String address = form.getAddress().trim();
    boolean addressChanged = !address.equalsIgnoreCase(spot.getAddress());
    boolean coordinatesMissing = spot.getLatitude() == 0.0 && spot.getLongitude() == 0.0;
        
    if (addressChanged || coordinatesMissing) {
            GeocodingService.Coordinates coords = geocodingService.geocode(address)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Could not find coordinates for address: " + address));
            spot.setAddress(address);
            spot.setLatitude(coords.lat());
            spot.setLongitude(coords.lon());
        }
    }

    private void showForm(Model model, SpotForm form, String action, String heading) {
        model.addAttribute("spotForm", form);
        model.addAttribute("types", TYPES);
        model.addAttribute("formAction", action);
        model.addAttribute("heading", heading);
    }
}
