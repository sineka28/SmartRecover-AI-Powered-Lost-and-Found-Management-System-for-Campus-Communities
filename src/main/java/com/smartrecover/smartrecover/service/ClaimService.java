package com.smartrecover.smartrecover.service;

import com.smartrecover.smartrecover.entity.Claim;
import com.smartrecover.smartrecover.entity.FoundItem;
import com.smartrecover.smartrecover.entity.Notification;
import com.smartrecover.smartrecover.entity.User;
import com.smartrecover.smartrecover.repository.ClaimRepository;
import com.smartrecover.smartrecover.repository.FoundItemRepository;
import com.smartrecover.smartrecover.repository.NotificationRepository;
import com.smartrecover.smartrecover.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

@Service
public class ClaimService {

    public static final int MIN_VERIFICATION_LENGTH = 10;
    public static final int MAX_VERIFICATION_LENGTH = 3000;
    private static final int MAX_ADMIN_REMARKS_LENGTH = 1000;
    private static final List<String> ACTIVE_CLAIM_STATUSES = List.of("PENDING", "APPROVED");
    private static final Set<String> ALLOWED_CLAIM_STATUSES = Set.of("PENDING", "APPROVED", "REJECTED");

    @Autowired private ClaimRepository claimRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private FoundItemRepository foundItemRepository;
    @Autowired private NotificationRepository notificationRepository;

    @Transactional
    public Claim submitClaim(Long foundItemId, String verificationDetails, String userEmail) {
        if (userEmail == null || userEmail.isBlank()) {
            throw new AccessDeniedException("Authentication is required to submit a claim");
        }
        if (foundItemId == null || foundItemId <= 0) {
            throw new IllegalArgumentException("A valid found item ID is required");
        }

        String sanitizedDetails = verificationDetails == null ? "" : verificationDetails.trim();
        if (sanitizedDetails.isEmpty()) {
            throw new IllegalArgumentException("Ownership verification details are required");
        }
        if (sanitizedDetails.length() < MIN_VERIFICATION_LENGTH) {
            throw new IllegalArgumentException(
                    "Please provide at least " + MIN_VERIFICATION_LENGTH + " characters of ownership verification details");
        }
        if (sanitizedDetails.length() > MAX_VERIFICATION_LENGTH) {
            throw new IllegalArgumentException(
                    "Ownership verification details cannot exceed " + MAX_VERIFICATION_LENGTH + " characters");
        }

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
        FoundItem foundItem = foundItemRepository.findById(foundItemId)
                .orElseThrow(() -> new NoSuchElementException("Found item not found: " + foundItemId));

        if ("CLAIMED".equalsIgnoreCase(foundItem.getStatus())
                || "RETURNED".equalsIgnoreCase(foundItem.getStatus())
                || claimRepository.existsByFoundItemIdAndStatus(foundItemId, "APPROVED")) {
            throw new IllegalStateException("This item has already been claimed or returned");
        }

        if (claimRepository.existsByClaimantIdAndFoundItemIdAndStatusIn(
                user.getId(), foundItemId, ACTIVE_CLAIM_STATUSES)) {
            throw new IllegalStateException("You already have a pending or approved claim for this item");
        }

        // Always keep newly submitted claims PENDING until authorized admin review.
        Claim claim = new Claim();
        claim.setClaimant(user);
        claim.setFoundItem(foundItem);
        claim.setVerificationDetails(sanitizedDetails);
        claim.setStatus("PENDING");
        claim.setAdminRemarks(null);
        claim.setResolvedAt(null);
        Claim saved = claimRepository.save(claim);

        // Notify the person who reported the found item (never fail claim submission if notification fails)
        if (foundItem.getReportedBy() != null) {
            notifySafely(
                    foundItem.getReportedBy(),
                    user.getName() + " has submitted a claim for your found item: " + foundItem.getItemName()
            );
        }

        return saved;
    }

    public List<Claim> getAllClaims() {
        return claimRepository.findAllByOrderByCreatedAtDesc();
    }

    public List<Claim> getUserClaims(String userEmail) {
        if (userEmail == null || userEmail.isBlank()) {
            throw new AccessDeniedException("Authentication is required to view claims");
        }
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
        return claimRepository.findByClaimantIdOrderByCreatedAtDesc(user.getId());
    }

    /**
     * Returns claim by ID. Only the claimant or an ADMIN may view it.
     */
    public Claim getClaimById(Long id, String userEmail) {
        if (userEmail == null || userEmail.isBlank()) {
            throw new AccessDeniedException("Authentication is required to view this claim");
        }
        Claim claim = claimRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Claim not found: " + id));
        User actor = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
        if (!"ADMIN".equals(actor.getRole()) && !claim.getClaimant().getId().equals(actor.getId())) {
            throw new AccessDeniedException("Access denied: you can only view your own claims");
        }
        return claim;
    }

    /**
     * Admin-only: update claim status and notify the claimant.
     */
    @Transactional
    public Claim updateClaimStatus(Long id, String status, String adminRemarks) {
        String normalizedStatus = status == null ? "" : status.trim().toUpperCase();
        if (!ALLOWED_CLAIM_STATUSES.contains(normalizedStatus)) {
            throw new IllegalArgumentException("Invalid claim status. Allowed values: PENDING, APPROVED, REJECTED");
        }

        Claim claim = claimRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Claim not found: " + id));

        String sanitizedRemarks = adminRemarks == null ? null : adminRemarks.trim();
        if (sanitizedRemarks != null && sanitizedRemarks.length() > MAX_ADMIN_REMARKS_LENGTH) {
            throw new IllegalArgumentException(
                    "Admin remarks cannot exceed " + MAX_ADMIN_REMARKS_LENGTH + " characters");
        }

        if ("APPROVED".equals(normalizedStatus)) {
            FoundItem fi = claim.getFoundItem();
            if ("RETURNED".equalsIgnoreCase(fi.getStatus())
                    || claimRepository.existsByFoundItemIdAndStatusAndIdNot(fi.getId(), "APPROVED", claim.getId())) {
                throw new IllegalStateException("This item already has an approved claim or has been returned");
            }
            fi.setStatus("CLAIMED");
            foundItemRepository.save(fi);
        }

        claim.setStatus(normalizedStatus);
        claim.setAdminRemarks(sanitizedRemarks);
        claim.setResolvedAt("PENDING".equals(normalizedStatus) ? null : LocalDateTime.now());

        Claim saved = claimRepository.save(claim);

        // Notify the claimant of the decision
        notifySafely(
                claim.getClaimant(),
                "Your claim for \"" + claim.getFoundItem().getItemName()
                        + "\" has been " + normalizedStatus.toLowerCase() + "."
                        + ("APPROVED".equals(normalizedStatus)
                        ? " Please visit the lost & found office to collect your item."
                        : "")
        );

        return saved;
    }

    private void notifySafely(User recipient, String message) {
        try {
            Notification notif = new Notification();
            notif.setUser(recipient);
            notif.setMessage(message);
            notif.setType("CLAIM");
            notif.setLink("/claims");
            notificationRepository.save(notif);
        } catch (Exception ignored) {
            // Notification failure must never break the claim flow
        }
    }
}
