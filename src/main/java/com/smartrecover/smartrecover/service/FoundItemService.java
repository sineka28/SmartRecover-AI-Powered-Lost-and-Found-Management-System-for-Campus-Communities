package com.smartrecover.smartrecover.service;

import com.smartrecover.smartrecover.entity.FoundItem;
import com.smartrecover.smartrecover.entity.User;
import com.smartrecover.smartrecover.repository.FoundItemRepository;
import com.smartrecover.smartrecover.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

@Service
public class FoundItemService {

    private static final Set<String> ALLOWED_STATUSES = Set.of("OPEN", "CLAIMED", "RETURNED");

    @Autowired private FoundItemRepository foundItemRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private MatchService matchService;

    @Transactional
    public FoundItem saveFoundItem(FoundItem foundItem, String userEmail) {
        if (foundItem.getItemName() == null || foundItem.getItemName().trim().isEmpty()) {
            throw new IllegalArgumentException("Item name is required");
        }
        if (userEmail == null || userEmail.isBlank()) {
            throw new AccessDeniedException("Authentication required");
        }
        User reporter = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new NoSuchElementException("User not found"));

        foundItem.setItemName(foundItem.getItemName().trim());
        foundItem.setReportedBy(reporter);
        foundItem.setStatus("OPEN");
        validateImageUrl(foundItem.getImageUrl());

        FoundItem saved = foundItemRepository.save(foundItem);
        // Trigger incremental matching safely (never fails reporting if matching throws)
        matchService.findMatchesForFoundItem(saved);
        return saved;
    }

    public List<FoundItem> getAllFoundItems() {
        return foundItemRepository.findAllByOrderByCreatedAtDesc();
    }

    public List<FoundItem> getFoundItemsByUser(Long userId) {
        return foundItemRepository.findByReportedByIdOrderByCreatedAtDesc(userId);
    }

    public FoundItem getFoundItemById(Long id) {
        return foundItemRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Found item not found: " + id));
    }

    @Transactional
    public FoundItem updateFoundItem(Long id, FoundItem updatedItem, String userEmail) {
        FoundItem existing = foundItemRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Found item not found: " + id));

        User actor = requireOwnerOrAdmin(existing.getReportedBy(), userEmail);

        if (updatedItem.getItemName() != null) {
            String trimmed = updatedItem.getItemName().trim();
            if (trimmed.isEmpty()) throw new IllegalArgumentException("Item name cannot be blank");
            existing.setItemName(trimmed);
        }
        if (updatedItem.getDescription() != null) existing.setDescription(updatedItem.getDescription().trim());
        if (updatedItem.getLocation() != null) existing.setLocation(updatedItem.getLocation().trim());
        if (updatedItem.getCategory() != null) existing.setCategory(updatedItem.getCategory().trim());
        if (updatedItem.getColor() != null) existing.setColor(updatedItem.getColor().trim());
        if (updatedItem.getFoundDate() != null) existing.setFoundDate(updatedItem.getFoundDate());
        if (updatedItem.getStatus() != null) {
            String status = updatedItem.getStatus().trim().toUpperCase();
            if (!ALLOWED_STATUSES.contains(status)) {
                throw new IllegalArgumentException("Invalid found item status");
            }
            if (!"ADMIN".equals(actor.getRole()) && !status.equals(existing.getStatus())) {
                throw new AccessDeniedException("Only administrators can change found item claim/return status");
            }
            existing.setStatus(status);
        }
        if (updatedItem.getImageUrl() != null) {
            validateImageUrl(updatedItem.getImageUrl());
            existing.setImageUrl(updatedItem.getImageUrl().trim().isEmpty() ? null : updatedItem.getImageUrl().trim());
        }

        return foundItemRepository.save(existing);
    }

    @Transactional
    public void deleteFoundItem(Long id, String userEmail) {
        FoundItem existing = foundItemRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Found item not found: " + id));

        requireOwnerOrAdmin(existing.getReportedBy(), userEmail);
        foundItemRepository.deleteById(id);
    }

    private User requireOwnerOrAdmin(User owner, String userEmail) {
        User actor = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
        if ("ADMIN".equals(actor.getRole())) return actor;
        if (owner != null && owner.getId().equals(actor.getId())) return actor;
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
