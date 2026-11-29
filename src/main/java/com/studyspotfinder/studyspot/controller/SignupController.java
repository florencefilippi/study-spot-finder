package com.studyspotfinder.studyspot.controller;

import com.studyspotfinder.studyspot.model.BusinessRequest;                    
import com.studyspotfinder.studyspot.model.Role;
import com.studyspotfinder.studyspot.model.User;
import com.studyspotfinder.studyspot.repository.BusinessRequestRepository;  
import com.studyspotfinder.studyspot.repository.UserRepository;
import com.studyspotfinder.studyspot.service.CustomUserDetailService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.Authentication;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class SignupController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final CustomUserDetailService userDetailService;
    private final BusinessRequestRepository businessRequestRepository; 
    private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();

    public SignupController(UserRepository userRepository, PasswordEncoder passwordEncoder,
                            CustomUserDetailService userDetailService,
                            BusinessRequestRepository businessRequestRepository) {   
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.userDetailService = userDetailService;
        this.businessRequestRepository = businessRequestRepository;  
    }

    // When a user signs-up, we need to manually log them in (no need to separately login after 
    // signing-up)
    private void loginAutomatically(String username, HttpServletRequest request, HttpServletResponse response){
        UserDetails userDetails = userDetailService.loadUserByUsername(username);

        Authentication auth = UsernamePasswordAuthenticationToken.authenticated(userDetails, null, userDetails.getAuthorities());

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);

        securityContextRepository.saveContext(context, request, response);
    }

    @GetMapping("/signup")
    public String showSignupForm() {
        return "signup";
    }

    @PostMapping("/signup")
    public String signup(@RequestParam String username,
                         @RequestParam String password,
                         @RequestParam String confirmPassword,
                         @RequestParam(defaultValue = "USER") String role,
                         @RequestParam(defaultValue = "") String businessName,      
                         @RequestParam(defaultValue = "") String businessAddress,  
                         @RequestParam(defaultValue = "") String businessContact,  
                         Model model,
                         HttpServletRequest request, 
                         HttpServletResponse response) {

        username = username.trim();
        businessName = businessName.trim();
        businessAddress = businessAddress.trim();
        businessContact = businessContact.trim();

        model.addAttribute("role", role);
        model.addAttribute("businessName", businessName);
        model.addAttribute("businessAddress", businessAddress);
        model.addAttribute("businessContact", businessContact);

        if (username.isEmpty() || password.isEmpty()) {
            return error(model, username, "Please fill in all fields.");
        }
        if (password.length() < 8) {
            return error(model, username, "Password must be at least 8 characters.");
        }
        if (!password.equals(confirmPassword)) {
            return error(model, username, "Passwords do not match.");
        }
        if (userRepository.existsByUsername(username)) {
            return error(model, username, "Username already exists.");
        }
        // Validates the role selection
        if(!role.equals("USER") && !role.equals("CONTRIBUTOR")){
            return error(model, username, "Invalid Role");
        }

        boolean wantsBusiness = role.equals("CONTRIBUTOR");
        if (wantsBusiness) {
            if (businessName.isEmpty() || businessAddress.isEmpty() || businessContact.isEmpty()) {
                return error(model, username, "Please fill in your business name, address, and website or email.");
            }
            if (businessName.length() > 100 || businessAddress.length() > 200 || businessContact.length() > 200) {
                return error(model, username, "Business details are too long.");
            }
        }

        userRepository.save(new User(username, passwordEncoder.encode(password), Role.USER));

        if (wantsBusiness) {  
            businessRequestRepository.save(
                    new BusinessRequest(username, businessName, businessAddress, businessContact));
        }

        // Automatically log in the user after a successful sign-up
        loginAutomatically(username, request, response);
        return "redirect:/profile";
    }

    private String error(Model model, String username, String message) {
        model.addAttribute("error", message);
        model.addAttribute("username", username);
        return "signup";
    }
}