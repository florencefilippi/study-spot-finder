package com.studyspotfinder.studyspot.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.studyspotfinder.studyspot.model.BusinessRequestStatus;              
import com.studyspotfinder.studyspot.model.SuggestionStatus;
import com.studyspotfinder.studyspot.repository.BusinessRequestRepository;    
import com.studyspotfinder.studyspot.repository.SuggestionRepository;

@Controller 
public class DashboardController {

    private final SuggestionRepository suggestionRepository;
    private final BusinessRequestRepository businessRequestRepository;   

    public DashboardController(SuggestionRepository suggestionRepository,
                               BusinessRequestRepository businessRequestRepository) {   
        this.suggestionRepository = suggestionRepository;
        this.businessRequestRepository = businessRequestRepository;   
    }
    
    @GetMapping("/admin")
    public String getAdminPage(Model model) {
        model.addAttribute("pendingSuggestions", suggestionRepository.countByStatus(SuggestionStatus.PENDING));
        model.addAttribute("pendingBusinessRequests",
                businessRequestRepository.countByStatus(BusinessRequestStatus.PENDING));
        return "admin";
    }
    
    @GetMapping("/contributor")
    public String getContributorPage() {
        return "contributor";
    }
    
    @GetMapping("/home")
    public String getHomePage() {
        return "home";
    }  
}