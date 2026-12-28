package com.smartrecover.smartrecover.service;

import com.smartrecover.smartrecover.entity.Claim;
import com.smartrecover.smartrecover.entity.FoundItem;
import com.smartrecover.smartrecover.entity.Notification;
import com.smartrecover.smartrecover.entity.User;
import com.smartrecover.smartrecover.repository.ClaimRepository;
import com.smartrecover.smartrecover.repository.FoundItemRepository;
import com.smartrecover.smartrecover.repository.NotificationRepository;
import com.smartrecover.smartrecover.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClaimServiceTest {

    @Mock private ClaimRepository claimRepository;
    @Mock private UserRepository userRepository;
    @Mock private FoundItemRepository foundItemRepository;
    @Mock private NotificationRepository notificationRepository;

    @InjectMocks private ClaimService claimService;

    private User claimant;
    private User finder;
    private User admin;
    private FoundItem openItem;

    @BeforeEach
    void setUp() {
        claimant = new User();
        claimant.setId(1L);
        claimant.setName("Alice");
        claimant.setEmail("alice@campus.edu");
        claimant.setRole("STUDENT");

        finder = new User();
        finder.setId(2L);
        finder.setName("Bob");
        finder.setEmail("bob@campus.edu");
        finder.setRole("STUDENT");

        admin = new User();
        admin.setId(99L);
        admin.setName("Admin");
        admin.setEmail("admin@campus.edu");
        admin.setRole("ADMIN");

        openItem = new FoundItem();
        openItem.setId(10L);
        openItem.setItemName("Blue Backpack");
        openItem.setStatus("OPEN");
        openItem.setReportedBy(finder);
    }

    @Test
    void submitClaim_createsPendingClaimAndNotifiesFinder() {
        when(userRepository.findByEmail("alice@campus.edu")).thenReturn(Optional.of(claimant));
        when(foundItemRepository.findById(10L)).thenReturn(Optional.of(openItem));
        when(claimRepository.existsByFoundItemIdAndStatus(10L, "APPROVED")).thenReturn(false);
        when(claimRepository.existsByClaimantIdAndFoundItemIdAndStatusIn(1L, 10L, List.of("PENDING", "APPROVED")))
                .thenReturn(false);
        when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> {
            Claim c = inv.getArgument(0);
            c.setId(50L);
            return c;
        });

        Claim saved = claimService.submitClaim(10L, "  Has a red keychain inside the front pocket.  ", "alice@campus.edu");

        assertEquals(50L, saved.getId());
        assertEquals("PENDING", saved.getStatus());
        assertEquals("Has a red keychain inside the front pocket.", saved.getVerificationDetails());
        assertNull(saved.getAdminRemarks());
        assertNull(saved.getResolvedAt());
        verify(notificationRepository).save(any(Notification.class));
    }

    @Test
    void submitClaim_rejectsWhenVerificationDetailsBlankOrTooShort() {
        assertThrows(IllegalArgumentException.class,
                () -> claimService.submitClaim(10L, "   ", "alice@campus.edu"));
        assertThrows(IllegalArgumentException.class,
                () -> claimService.submitClaim(10L, "too short", "alice@campus.edu"));
        verify(claimRepository, never()).save(any());
    }

    @Test
    void submitClaim_rejectsWhenVerificationDetailsExceedMaxLength() {
        String tooLong = "a".repeat(ClaimService.MAX_VERIFICATION_LENGTH + 1);
        assertThrows(IllegalArgumentException.class,
                () -> claimService.submitClaim(10L, tooLong, "alice@campus.edu"));
        verify(claimRepository, never()).save(any());
    }

    @Test
    void submitClaim_rejectsInvalidFoundItemIdOrMissingAuth() {
        assertThrows(AccessDeniedException.class,
                () -> claimService.submitClaim(10L, "Valid ownership proof details", null));
        assertThrows(IllegalArgumentException.class,
                () -> claimService.submitClaim(0L, "Valid ownership proof details", "alice@campus.edu"));
        assertThrows(IllegalArgumentException.class,
                () -> claimService.submitClaim(null, "Valid ownership proof details", "alice@campus.edu"));
    }

    @Test
    void submitClaim_rejectsDuplicatePendingOrApprovedClaim() {
        when(userRepository.findByEmail("alice@campus.edu")).thenReturn(Optional.of(claimant));
        when(foundItemRepository.findById(10L)).thenReturn(Optional.of(openItem));
        when(claimRepository.existsByFoundItemIdAndStatus(10L, "APPROVED")).thenReturn(false);
        when(claimRepository.existsByClaimantIdAndFoundItemIdAndStatusIn(1L, 10L, List.of("PENDING", "APPROVED")))
                .thenReturn(true);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> claimService.submitClaim(10L, "Has a scratch near the zipper.", "alice@campus.edu"));
        assertTrue(ex.getMessage().toLowerCase().contains("pending or approved"));
        verify(claimRepository, never()).save(any());
    }

    @Test
    void submitClaim_allowsResubmissionWhenOnlyRejectedClaimExists() {
        when(userRepository.findByEmail("alice@campus.edu")).thenReturn(Optional.of(claimant));
        when(foundItemRepository.findById(10L)).thenReturn(Optional.of(openItem));
        when(claimRepository.existsByFoundItemIdAndStatus(10L, "APPROVED")).thenReturn(false);
        // Active-only check returns false even though a REJECTED claim exists in DB
        when(claimRepository.existsByClaimantIdAndFoundItemIdAndStatusIn(1L, 10L, List.of("PENDING", "APPROVED")))
                .thenReturn(false);
        when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

        Claim resubmitted = claimService.submitClaim(
                10L,
                "Updated proof: serial number XYZ-123 and laptop sleeve inside.",
                "alice@campus.edu"
        );

        assertEquals("PENDING", resubmitted.getStatus());
        verify(claimRepository).save(any(Claim.class));
    }

    @Test
    void submitClaim_rejectsClaimOnAlreadyClaimedOrReturnedItem() {
        openItem.setStatus("CLAIMED");
        when(userRepository.findByEmail("alice@campus.edu")).thenReturn(Optional.of(claimant));
        when(foundItemRepository.findById(10L)).thenReturn(Optional.of(openItem));

        assertThrows(IllegalStateException.class,
                () -> claimService.submitClaim(10L, "Has my student ID inside.", "alice@campus.edu"));

        openItem.setStatus("OPEN");
        when(claimRepository.existsByFoundItemIdAndStatus(10L, "APPROVED")).thenReturn(true);
        assertThrows(IllegalStateException.class,
                () -> claimService.submitClaim(10L, "Has my student ID inside.", "alice@campus.edu"));
        verify(claimRepository, never()).save(any());
    }

    @Test
    void submitClaim_throwsNotFoundWhenItemMissing() {
        when(userRepository.findByEmail("alice@campus.edu")).thenReturn(Optional.of(claimant));
        when(foundItemRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(NoSuchElementException.class,
                () -> claimService.submitClaim(999L, "Detailed proof of ownership here.", "alice@campus.edu"));
    }

    @Test
    void submitClaim_succeedsEvenIfNotificationThrows() {
        when(userRepository.findByEmail("alice@campus.edu")).thenReturn(Optional.of(claimant));
        when(foundItemRepository.findById(10L)).thenReturn(Optional.of(openItem));
        when(claimRepository.existsByFoundItemIdAndStatus(10L, "APPROVED")).thenReturn(false);
        when(claimRepository.existsByClaimantIdAndFoundItemIdAndStatusIn(1L, 10L, List.of("PENDING", "APPROVED")))
                .thenReturn(false);
        when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));
        when(notificationRepository.save(any(Notification.class))).thenThrow(new RuntimeException("DB hiccup"));

        Claim saved = claimService.submitClaim(10L, "Serial number 889922 underneath the flap.", "alice@campus.edu");
        assertEquals("PENDING", saved.getStatus());
    }

    @Test
    void getClaimById_enforcesOwnerOrAdminAuthorization() {
        Claim claim = new Claim();
        claim.setId(7L);
        claim.setClaimant(claimant);
        claim.setFoundItem(openItem);

        when(claimRepository.findById(7L)).thenReturn(Optional.of(claim));
        when(userRepository.findByEmail("alice@campus.edu")).thenReturn(Optional.of(claimant));
        when(userRepository.findByEmail("bob@campus.edu")).thenReturn(Optional.of(finder));
        when(userRepository.findByEmail("admin@campus.edu")).thenReturn(Optional.of(admin));

        assertSame(claim, claimService.getClaimById(7L, "alice@campus.edu"));
        assertSame(claim, claimService.getClaimById(7L, "admin@campus.edu"));
        assertThrows(AccessDeniedException.class, () -> claimService.getClaimById(7L, "bob@campus.edu"));
    }

    @Test
    void updateClaimStatus_validatesStatusAndMarksItemClaimedOnApproval() {
        Claim claim = new Claim();
        claim.setId(7L);
        claim.setClaimant(claimant);
        claim.setFoundItem(openItem);
        claim.setStatus("PENDING");

        when(claimRepository.findById(7L)).thenReturn(Optional.of(claim));
        when(claimRepository.existsByFoundItemIdAndStatusAndIdNot(10L, "APPROVED", 7L)).thenReturn(false);
        when(claimRepository.save(any(Claim.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThrows(IllegalArgumentException.class,
                () -> claimService.updateClaimStatus(7L, "AUTO_APPROVED", "nope"));

        Claim approved = claimService.updateClaimStatus(7L, "APPROVED", "Verified with student ID");
        assertEquals("APPROVED", approved.getStatus());
        assertEquals("CLAIMED", openItem.getStatus());
        assertNotNull(approved.getResolvedAt());
        verify(foundItemRepository).save(eq(openItem));
        verify(notificationRepository).save(any(Notification.class));
    }

    @Test
    void updateClaimStatus_blocksApprovingSecondClaimForSameItem() {
        Claim claim = new Claim();
        claim.setId(8L);
        claim.setClaimant(claimant);
        claim.setFoundItem(openItem);
        claim.setStatus("PENDING");

        when(claimRepository.findById(8L)).thenReturn(Optional.of(claim));
        when(claimRepository.existsByFoundItemIdAndStatusAndIdNot(10L, "APPROVED", 8L)).thenReturn(true);

        assertThrows(IllegalStateException.class,
                () -> claimService.updateClaimStatus(8L, "APPROVED", "Attempting double approval"));
        verify(claimRepository, never()).save(any());
    }
}
