package com.smartrecover.smartrecover.service;

import com.smartrecover.smartrecover.entity.LostItem;
import com.smartrecover.smartrecover.entity.User;
import com.smartrecover.smartrecover.repository.LostItemRepository;
import com.smartrecover.smartrecover.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

@Service
public class LostItemService {

    private static final Set<String> ALLOWED_STATUSES = Set.of("OPEN", "MATCHED", "RECOVERED");

    @Autowired private LostItemRepository lostItemRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private MatchService matchService;

    @Transactional
    public LostItem saveLostItem(LostItem lostItem, String userEmail) {
        if (lostItem.getItemName() == null || lostItem.getItemName().trim().isEmpty()) {
            throw new IllegalArgumentException("Item name is required");
        }
        if (userEmail == null || userEmail.isBlank()) {
            throw new AccessDeniedException("Authentication required");
        }
        User reporter = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new NoSuchElementException("User not found"));

        lostItem.setItemName(lostItem.getItemName().trim());
        lostItem.setReportedBy(reporter);
        lostItem.setStatus("OPEN");
        validateImageUrl(lostItem.getImageUrl());

        LostItem saved = lostItemRepository.save(lostItem);
        // Trigger incremental matching safely (never fails reporting if matching throws)
        matchService.findMatchesForLostItem(saved);
        return saved;
    }

    public List<LostItem> getAllLostItems() {
        return lostItemRepository.findAllByOrderByCreatedAtDesc();
    }

    public List<LostItem> getLostItemsByUser(Long userId) {
        return lostItemRepository.findByReportedByIdOrderByCreatedAtDesc(userId);
    }

    public LostItem getLostItemById(Long id) {
        return lostItemRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Lost item not found: " + id));
    }

    @Transactional
    public LostItem updateLostItem(Long id, LostItem updatedItem, String userEmail) {
        LostItem existing = lostItemRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Lost item not found: " + id));

        requireOwnerOrAdmin(existing.getReportedBy(), userEmail);

        if (updatedItem.getItemName() != null) {
            String trimmed = updatedItem.getItemName().trim();
            if (trimmed.isEmpty()) throw new IllegalArgumentException("Item name cannot be blank");
            existing.setItemName(trimmed);
        }
        if (updatedItem.getDescription() != null) existing.setDescription(updatedItem.getDescription().trim());
        if (updatedItem.getLocation() != null) existing.setLocation(updatedItem.getLocation().trim());
        if (updatedItem.getCategory() != null) existing.setCategory(updatedItem.getCategory().trim());
        if (updatedItem.getColor() != null) existing.setColor(updatedItem.getColor().trim());
        if (updatedItem.getLostDate() != null) existing.setLostDate(updatedItem.getLostDate());
        if (updatedItem.getStatus() != null) {
            String status = updatedItem.getStatus().trim().toUpperCase();
            if (!ALLOWED_STATUSES.contains(status)) {
                throw new IllegalArgumentException("Invalid lost item status");
            }
            existing.setStatus(status);
        }
        if (updatedItem.getImageUrl() != null) {
            validateImageUrl(updatedItem.getImageUrl());
            existing.setImageUrl(updatedItem.getImageUrl().trim().isEmpty() ? null : updatedItem.getImageUrl().trim());
        }

        return lostItemRepository.save(existing);
    }

    @Transactional
    public void deleteLostItem(Long id, String userEmail) {
        LostItem existing = lostItemRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Lost item not found: " + id));

        requireOwnerOrAdmin(existing.getReportedBy(), userEmail);
        lostItemRepository.deleteById(id);
    }

    private void requireOwnerOrAdmin(User owner, String userEmail) {
        User actor = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
        if ("ADMIN".equals(actor.getRole())) return;
        if (owner != null && owner.getId().equals(actor.getId())) return;
        throw new AccessDeniedException("Access denied: you can only modify your own items");
    }

    private void validateImageUrl(String url) {
        if (url == null || url.isBlank()) return;
        String trimmed = url.trim();
        if (!trimmed.startsWith("/api/files/") && !trimmed.startsWith("/uploads/")) {
            throw new IllegalArgumentException("Invalid image URL");
        }
    }
}
