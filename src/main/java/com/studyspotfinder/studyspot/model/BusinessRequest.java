package com.studyspotfinder.studyspot.model;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// A request to become a contributor (business owner). An admin approves or rejects it.
@Entity
@Table(name = "business_requests")
public class BusinessRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // the account that wants to become a contributor
    @Column(nullable = false)
    private String username;

    @Column(nullable = false)
    private String businessName;

    @Column(nullable = false)
    private String businessAddress;

    // website or contact email, so the admin can check the business is real
    @Column(nullable = false)
    private String businessContact;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BusinessRequestStatus status = BusinessRequestStatus.PENDING;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(length = 500)
    private String rejectionReason;

    // Empty constructor for JPA
    protected BusinessRequest() {}

    public BusinessRequest(String username, String businessName, String businessAddress, String businessContact) {
        this.username = username;
        this.businessName = businessName;
        this.businessAddress = businessAddress;
        this.businessContact = businessContact;
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getBusinessName() { return businessName; }
    public String getBusinessAddress() { return businessAddress; }
    public String getBusinessContact() { return businessContact; }
    public Instant getCreatedAt() { return createdAt; }

    public BusinessRequestStatus getStatus() { return status; }
    public void setStatus(BusinessRequestStatus status) { this.status = status; }

    public String getRejectionReason() { return rejectionReason; }
    public void setRejectionReason(String rejectionReason) { this.rejectionReason = rejectionReason; }
}