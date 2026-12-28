package com.smartrecover.smartrecover.service;

import com.smartrecover.smartrecover.entity.User;
import com.smartrecover.smartrecover.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;

@Service
public class AnalyticsService {

    @Autowired private UserRepository userRepository;
    @Autowired private LostItemRepository lostItemRepository;
    @Autowired private FoundItemRepository foundItemRepository;
    @Autowired private MatchRepository matchRepository;
    @Autowired private ClaimRepository claimRepository;

    /** Admin-only system-wide analytics derived strictly from live database records. */
    public Map<String, Object> getAnalytics() {
        Map<String, Object> stats = new HashMap<>();

        long totalUsers = userRepository.count();
        long totalLostItems = lostItemRepository.count();
        long totalFoundItems = foundItemRepository.count();
        long totalItems = totalLostItems + totalFoundItems;
        long totalMatches = matchRepository.count();
        long totalClaims = claimRepository.count();

        long openLostItems = lostItemRepository.countByStatus("OPEN");
        long recoveredItems = lostItemRepository.countByStatus("RECOVERED");
        long openFoundItems = foundItemRepository.countByStatus("OPEN");
        long claimedItems = foundItemRepository.countByStatus("CLAIMED");
        long returnedItems = foundItemRepository.countByStatus("RETURNED");
        long pendingClaims = claimRepository.countByStatus("PENDING");
        long approvedClaims = claimRepository.countByStatus("APPROVED");
        long rejectedClaims = claimRepository.countByStatus("REJECTED");
        long pendingMatches = matchRepository.countByStatus("PENDING");
        long confirmedMatches = matchRepository.countByStatus("CONFIRMED");

        long itemsWithImages = lostItemRepository.countByImageUrlIsNotNull()
                + foundItemRepository.countByImageUrlIsNotNull();
        double itemsWithImagesPct = totalItems > 0
                ? Math.round((double) itemsWithImages / totalItems * 1000.0) / 10.0
                : 0.0;

        Double avgMatchRaw = matchRepository.findAverageMatchPercentage();
        double avgMatchConfidence = avgMatchRaw != null
                ? Math.round(avgMatchRaw * 10.0) / 10.0
                : 0.0;

        double recoveryRate = totalLostItems > 0
                ? Math.round((double) recoveredItems / totalLostItems * 1000.0) / 10.0
                : 0.0;

        double claimApprovalRate = totalClaims > 0
                ? Math.round((double) approvedClaims / totalClaims * 1000.0) / 10.0
                : 0.0;

        stats.put("totalUsers", totalUsers);
        stats.put("totalLostItems", totalLostItems);
        stats.put("totalFoundItems", totalFoundItems);
        stats.put("totalMatches", totalMatches);
        stats.put("totalClaims", totalClaims);
        stats.put("openLostItems", openLostItems);
        stats.put("recoveredItems", recoveredItems);
        stats.put("openFoundItems", openFoundItems);
        stats.put("claimedFoundItems", claimedItems);
        stats.put("returnedFoundItems", returnedItems);
        stats.put("pendingClaims", pendingClaims);
        stats.put("approvedClaims", approvedClaims);
        stats.put("rejectedClaims", rejectedClaims);
        stats.put("pendingMatches", pendingMatches);
        stats.put("confirmedMatches", confirmedMatches);
        stats.put("itemsWithImages", itemsWithImages);
        stats.put("itemsWithImagesPct", itemsWithImagesPct);
        stats.put("avgMatchConfidence", avgMatchConfidence);
        stats.put("claimApprovalRate", claimApprovalRate);
        stats.put("recoveryRate", recoveryRate);

        return stats;
    }

    /** Student-safe summary containing only the caller's own counts and aggregate campus recovery rate. */
    public Map<String, Object> getUserAnalytics(String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new NoSuchElementException("User not found"));

        long myLost = lostItemRepository.countByReportedById(user.getId());
        long myFound = foundItemRepository.countByReportedById(user.getId());
        long myClaims = claimRepository.countByClaimantId(user.getId());
        long myMatches = matchRepository.findByParticipantUserIdOrderByMatchPercentageDesc(user.getId()).size();

        long totalLostItems = lostItemRepository.count();
        long recoveredItems = lostItemRepository.countByStatus("RECOVERED");
        double recoveryRate = totalLostItems > 0
                ? Math.round((double) recoveredItems / totalLostItems * 1000.0) / 10.0
                : 0.0;

        Map<String, Object> stats = new HashMap<>();
        stats.put("myLostItems", myLost);
        stats.put("myFoundItems", myFound);
        stats.put("myClaims", myClaims);
        stats.put("myMatches", myMatches);
        stats.put("recoveryRate", recoveryRate);
        return stats;
    }
}
