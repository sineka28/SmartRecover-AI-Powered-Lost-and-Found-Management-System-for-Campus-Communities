package com.smartrecover.smartrecover.service;

import com.smartrecover.smartrecover.entity.FoundItem;
import com.smartrecover.smartrecover.entity.LostItem;
import com.smartrecover.smartrecover.entity.Match;
import com.smartrecover.smartrecover.entity.Notification;
import com.smartrecover.smartrecover.entity.User;
import com.smartrecover.smartrecover.repository.FoundItemRepository;
import com.smartrecover.smartrecover.repository.LostItemRepository;
import com.smartrecover.smartrecover.repository.MatchRepository;
import com.smartrecover.smartrecover.repository.NotificationRepository;
import com.smartrecover.smartrecover.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

@Service
public class MatchService {

    private static final Logger log = LoggerFactory.getLogger(MatchService.class);
    private static final Set<String> ALLOWED_MATCH_STATUSES = Set.of("PENDING", "CONFIRMED", "REJECTED");
    private static final double MIN_MATCH_THRESHOLD = 40.0;

    @Autowired private MatchRepository matchRepository;
    @Autowired private LostItemRepository lostItemRepository;
    @Autowired private FoundItemRepository foundItemRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private GeminiService geminiService;

    /**
     * ADMIN gets all matches; students get only matches involving their own lost or found items.
     */
    public List<Match> getMatchesForUser(String userEmail) {
        User actor = resolveActor(userEmail);
        if ("ADMIN".equals(actor.getRole())) {
            return matchRepository.findAllByOrderByMatchPercentageDesc();
        }
        return matchRepository.findByParticipantUserIdOrderByMatchPercentageDesc(actor.getId());
    }

    public Match getMatchById(Long id, String userEmail) {
        User actor = resolveActor(userEmail);
        Match match = matchRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Match not found: " + id));
        requireParticipantOrAdmin(match, actor);
        return match;
    }

    public double calculateMatchPercentage(LostItem lostItem, FoundItem foundItem) {
        return geminiService.semanticScore(lostItem, foundItem);
    }

    /**
     * Admin-triggered global scan across open lost/found item pairs.
     * Uses fast deterministic scoring + explanations (no N+1 Gemini API calls in loop).
     */
    @Transactional
    public int findMatches() {
        List<LostItem> lostItems = lostItemRepository.findAll();
        List<FoundItem> foundItems = foundItemRepository.findAll();
        int newMatches = 0;

        for (LostItem lostItem : lostItems) {
            if (!isMatchableLostItem(lostItem)) continue;
            for (FoundItem foundItem : foundItems) {
                if (createMatchIfEligible(lostItem, foundItem)) {
                    newMatches++;
                }
            }
        }
        return newMatches;
    }

    /**
     * Incremental matching invoked safely after reporting a new lost item.
     */
    public int findMatchesForLostItem(LostItem lostItem) {
        if (!isMatchableLostItem(lostItem)) return 0;
        int created = 0;
        try {
            List<FoundItem> foundItems = foundItemRepository.findAll();
            for (FoundItem foundItem : foundItems) {
                if (createMatchIfEligible(lostItem, foundItem)) {
                    created++;
                }
            }
        } catch (Exception e) {
            log.warn("Auto-matching after lost item creation failed safely: {}", e.getClass().getSimpleName());
        }
        return created;
    }

    /**
     * Incremental matching invoked safely after reporting a new found item.
     */
    public int findMatchesForFoundItem(FoundItem foundItem) {
        if (foundItem == null || !"OPEN".equalsIgnoreCase(foundItem.getStatus())) return 0;
        int created = 0;
        try {
            List<LostItem> lostItems = lostItemRepository.findAll();
            for (LostItem lostItem : lostItems) {
                if (createMatchIfEligible(lostItem, foundItem)) {
                    created++;
                }
            }
        } catch (Exception e) {
            log.warn("Auto-matching after found item creation failed safely: {}", e.getClass().getSimpleName());
        }
        return created;
    }

    @Transactional
    public Match updateMatchStatus(Long id, String status, String userEmail) {
        String normalized = status == null ? "" : status.trim().toUpperCase();
        if (!ALLOWED_MATCH_STATUSES.contains(normalized)) {
            throw new IllegalArgumentException("Invalid match status. Allowed values: PENDING, CONFIRMED, REJECTED");
        }

        User actor = resolveActor(userEmail);
        Match match = matchRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Match not found: " + id));
        requireParticipantOrAdmin(match, actor);

        match.setStatus(normalized);

        if ("CONFIRMED".equals(normalized) && match.getLostItem() != null) {
            LostItem li = match.getLostItem();
            if ("OPEN".equalsIgnoreCase(li.getStatus())) {
                li.setStatus("MATCHED");
                lostItemRepository.save(li);
            }
            if (li.getReportedBy() != null) {
                notifySafely(
                        li.getReportedBy(),
                        "MATCH",
                        String.format("Match confirmed for \"%s\". Please submit a claim with ownership verification details for admin review.",
                                li.getItemName()),
                        "/matches"
                );
            }
        }

        return matchRepository.save(match);
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private boolean isMatchableLostItem(LostItem lostItem) {
        if (lostItem == null) return false;
        String ls = lostItem.getStatus();
        return "OPEN".equalsIgnoreCase(ls) || "MATCHED".equalsIgnoreCase(ls);
    }

    private boolean createMatchIfEligible(LostItem lostItem, FoundItem foundItem) {
        if (!isMatchableLostItem(lostItem)) return false;
        if (foundItem == null || !"OPEN".equalsIgnoreCase(foundItem.getStatus())) return false;

        // Do not match an item against another item reported by the exact same user? Keep allowed only if distinct items;
        // skip duplicates by unique pair.
        if (matchRepository.existsByLostItem_IdAndFoundItem_Id(lostItem.getId(), foundItem.getId())) {
            return false;
        }

        double percentage = geminiService.semanticScore(lostItem, foundItem);
        if (percentage < MIN_MATCH_THRESHOLD) return false;

        Match match = new Match();
        match.setLostItem(lostItem);
        match.setFoundItem(foundItem);
        match.setMatchPercentage(percentage);
        match.setAiConfidenceScore(geminiService.calculateAiConfidence(lostItem, foundItem));
        match.setStatus("PENDING");
        match.setMatchReason(geminiService.analyzeMatchRuleBased(lostItem, foundItem));

        try {
            matchRepository.save(match);
        } catch (DataIntegrityViolationException e) {
            return false;
        }

        if (lostItem.getReportedBy() != null) {
            notifySafely(
                    lostItem.getReportedBy(),
                    "MATCH",
                    String.format("Potential match found (%.0f%% similarity): your lost \"%s\" resembles found \"%s\". Review and verify before claiming.",
                            percentage, lostItem.getItemName(), foundItem.getItemName()),
                    "/matches"
            );
        }
        if (foundItem.getReportedBy() != null
                && (lostItem.getReportedBy() == null
                || !foundItem.getReportedBy().getId().equals(lostItem.getReportedBy().getId()))) {
            notifySafely(
                    foundItem.getReportedBy(),
                    "MATCH",
                    String.format("Your found item \"%s\" has a potential match with lost item \"%s\" (%.0f%% similarity).",
                            foundItem.getItemName(), lostItem.getItemName(), percentage),
                    "/matches"
            );
        }
        return true;
    }

    private User resolveActor(String userEmail) {
        if (userEmail == null || userEmail.isBlank()) {
            throw new AccessDeniedException("Authentication required");
        }
        return userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
    }

    private void requireParticipantOrAdmin(Match match, User actor) {
        if ("ADMIN".equals(actor.getRole())) return;
        boolean isLostOwner = match.getLostItem() != null
                && match.getLostItem().getReportedBy() != null
                && match.getLostItem().getReportedBy().getId().equals(actor.getId());
        boolean isFinder = match.getFoundItem() != null
                && match.getFoundItem().getReportedBy() != null
                && match.getFoundItem().getReportedBy().getId().equals(actor.getId());
        if (!isLostOwner && !isFinder) {
            throw new AccessDeniedException("Access denied: you are not a participant in this match");
        }
    }

    private void notifySafely(User user, String type, String message, String link) {
        try {
            Notification n = new Notification();
            n.setUser(user);
            n.setType(type);
            n.setMessage(message);
            n.setLink(link);
            notificationRepository.save(n);
        } catch (Exception ignored) {
            // Notification failure must never break the matching flow
        }
    }
}
