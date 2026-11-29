package com.studyspotfinder.studyspot.controller;

import org.springframework.stereotype.Controller;

import com.studyspotfinder.studyspot.model.ReviewService;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;


// admin tools for reviews
@Controller
@RequestMapping("/admin/reviews")
public class AdminReviewController {
    
    private final ReviewService reviewService;

    // constructor inject
    public AdminReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping("/{id}/delete")
    public String deleteReview(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        // throws 404 if review doesnt exist
        String locationId = reviewService.deleteAnyReview(id);

        // back to location page review was on
        redirectAttributes.addAttribute("id",locationId);
        redirectAttributes.addFlashAttribute("success", "Review deleted");
        
        return "redirect:/locations/details";
    }
    
}
