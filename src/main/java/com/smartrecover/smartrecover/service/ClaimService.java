package com.smartrecover.smartrecover.service;

import com.smartrecover.smartrecover.entity.Claim;
import com.smartrecover.smartrecover.entity.FoundItem;
import com.smartrecover.smartrecover.entity.LostItem;
import com.smartrecover.smartrecover.entity.Match;
import com.smartrecover.smartrecover.entity.Notification;
import com.smartrecover.smartrecover.entity.User;
import com.smartrecover.smartrecover.repository.ClaimRepository;
import com.smartrecover.smartrecover.repository.FoundItemRepository;
import com.smartrecover.smartrecover.repository.LostItemRepository;
import com.smartrecover.smartrecover.repository.MatchRepository;
import com.smartrecover.smartrecover.repository.NotificationRepository;
import com.smartrecover.smartrecover.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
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
    @Autowired private LostItemRepository lostItemRepository;
    @Autowired private MatchRepository matchRepository;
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

        // Lock the found item row to serialize concurrent claim submissions on PostgreSQL
        FoundItem foundItem = foundItemRepository.findByIdForUpdate(foundItemId)
                .orElseThrow(() -> new NoSuchElementException("Found item not found: " + foundItemId));

        // Self-claim policy: prevent users from claiming items they themselves reported as found
        if (foundItem.getReportedBy() != null && foundItem.getReportedBy().getId().equals(user.getId())) {
            throw new IllegalStateException("You cannot submit a claim for a found item that you reported");
        }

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

        Claim saved;
        try {
            saved = claimRepository.save(claim);
        } catch (DataIntegrityViolationException e) {
            throw new IllegalStateException("You already have a pending or approved claim for this item");
        }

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
     * Admin-only: update claim status, keep item/match statuses consistent, and notify affected users.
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
            // Lock found item row to prevent concurrent conflicting approvals
            FoundItem fi = foundItemRepository.findByIdForUpdate(claim.getFoundItem().getId())
                    .orElse(claim.getFoundItem());

            if ("RETURNED".equalsIgnoreCase(fi.getStatus())
                    || claimRepository.existsByFoundItemIdAndStatusAndIdNot(fi.getId(), "APPROVED", claim.getId())) {
                throw new IllegalStateException("This item already has an approved claim or has been returned");
            }
            fi.setStatus("CLAIMED");
            foundItemRepository.save(fi);
            claim.setFoundItem(fi);

            // Auto-reject competing PENDING claims for the same found item
            rejectCompetingPendingClaims(fi, claim.getId());

            // Mark linked confirmed match's lost item as RECOVERED (updates recovery rate)
            markLinkedLostItemsRecovered(fi.getId(), claim.getClaimant().getId());
        } else if ("REJECTED".equals(normalizedStatus) && "APPROVED".equals(claim.getStatus())) {
            FoundItem fi = foundItemRepository.findByIdForUpdate(claim.getFoundItem().getId())
                    .orElse(claim.getFoundItem());
            if ("CLAIMED".equalsIgnoreCase(fi.getStatus())) {
                fi.setStatus("OPEN");
                foundItemRepository.save(fi);
                claim.setFoundItem(fi);
            }
        }

        claim.setStatus(normalizedStatus);
        claim.setAdminRemarks(sanitizedRemarks);
        claim.setResolvedAt("PENDING".equals(normalizedStatus) ? null : LocalDateTime.now());

        Claim saved;
        try {
            saved = claimRepository.save(claim);
        } catch (DataIntegrityViolationException e) {
            throw new IllegalStateException("This item already has a conflicting approved claim");
        }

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

    /**
     * Admin-only: mark an APPROVED claim's found item as physically handed over (RETURNED).
     */
    @Transactional
    public Claim markClaimReturned(Long id, String adminRemarks) {
        Claim claim = claimRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Claim not found: " + id));
        if (!"APPROVED".equals(claim.getStatus())) {
            throw new IllegalStateException("Only approved claims can be marked as returned");
        }

        FoundItem fi = foundItemRepository.findByIdForUpdate(claim.getFoundItem().getId())
                .orElse(claim.getFoundItem());
        fi.setStatus("RETURNED");
        foundItemRepository.save(fi);
        claim.setFoundItem(fi);

        String sanitizedRemarks = adminRemarks == null ? null : adminRemarks.trim();
        if (sanitizedRemarks != null && !sanitizedRemarks.isEmpty()) {
            claim.setAdminRemarks(sanitizedRemarks.length() > MAX_ADMIN_REMARKS_LENGTH
                    ? sanitizedRemarks.substring(0, MAX_ADMIN_REMARKS_LENGTH)
                    : sanitizedRemarks);
        }
        Claim saved = claimRepository.save(claim);

        markLinkedLostItemsRecovered(fi.getId(), claim.getClaimant().getId());

        notifySafely(
                claim.getClaimant(),
                "Your item \"" + fi.getItemName() + "\" has been marked as returned. Thank you for using SmartRecover!"
        );

        return saved;
    }

    private void rejectCompetingPendingClaims(FoundItem fi, Long approvedClaimId) {
        List<Claim> competing = claimRepository.findByFoundItemIdAndStatusAndIdNot(
                fi.getId(), "PENDING", approvedClaimId);
        if (competing == null || competing.isEmpty()) return;

        LocalDateTime now = LocalDateTime.now();
        for (Claim other : competing) {
            other.setStatus("REJECTED");
            other.setAdminRemarks("Auto-rejected because another verified claim for this item was approved.");
            other.setResolvedAt(now);
            claimRepository.save(other);
            notifySafely(
                    other.getClaimant(),
                    "Your claim for \"" + fi.getItemName()
                            + "\" was closed because another claim was approved by an administrator."
            );
        }
    }

    private void markLinkedLostItemsRecovered(Long foundItemId, Long claimantId) {
        List<Match> matches = matchRepository.findByFoundItem_Id(foundItemId);
        if (matches == null || matches.isEmpty()) return;

        for (Match match : matches) {
            LostItem li = match.getLostItem();
            if (li == null || "RECOVERED".equalsIgnoreCase(li.getStatus())) continue;
            boolean isConfirmed = "CONFIRMED".equalsIgnoreCase(match.getStatus());
            boolean belongsToClaimant = li.getReportedBy() != null && li.getReportedBy().getId().equals(claimantId);
            if (isConfirmed || belongsToClaimant) {
                li.setStatus("RECOVERED");
                lostItemRepository.save(li);
            }
        }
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
