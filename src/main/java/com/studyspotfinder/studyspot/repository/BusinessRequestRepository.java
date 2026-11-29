package com.studyspotfinder.studyspot.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.studyspotfinder.studyspot.model.BusinessRequest;
import com.studyspotfinder.studyspot.model.BusinessRequestStatus;

public interface BusinessRequestRepository extends JpaRepository<BusinessRequest, Long> {

    // admin queue, oldest first
    List<BusinessRequest> findByStatusOrderByCreatedAtAsc(BusinessRequestStatus status);

    // a user's latest request, shown on their profile
    Optional<BusinessRequest> findFirstByUsernameOrderByCreatedAtDesc(String username);

    // pending count for the admin dashboard
    long countByStatus(BusinessRequestStatus status);
}