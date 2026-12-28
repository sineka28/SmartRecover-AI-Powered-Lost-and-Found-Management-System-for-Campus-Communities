package com.smartrecover.smartrecover.controller;

import com.smartrecover.smartrecover.entity.Claim;
import com.smartrecover.smartrecover.service.ClaimService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.HashMap;
import java.util.Map;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClaimControllerTest {

    @Mock private ClaimService claimService;
    @InjectMocks private ClaimController claimController;

    private final Authentication auth =
            new UsernamePasswordAuthenticationToken("alice@campus.edu", "n/a");

    @Test
    void submitClaim_returnsCreatedAndIgnoresClientSuppliedStatus() {
        Claim created = new Claim();
        created.setId(42L);
        created.setStatus("PENDING");

        when(claimService.submitClaim(10L, "My initials are inside the pocket.", "alice@campus.edu"))
                .thenReturn(created);

        Map<String, Object> body = new HashMap<>();
        body.put("foundItemId", 10);
        body.put("verificationDetails", "My initials are inside the pocket.");
        body.put("status", "APPROVED"); // must be ignored

        ResponseEntity<?> response = claimController.submitClaim(body, auth);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals(created, response.getBody());
        verify(claimService).submitClaim(10L, "My initials are inside the pocket.", "alice@campus.edu");
    }

    @Test
    void submitClaim_returnsUnauthorizedWhenNotAuthenticated() {
        ResponseEntity<?> response = claimController.submitClaim(
                Map.of("foundItemId", 10, "verificationDetails", "Valid proof text"),
                null
        );
        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        verifyNoInteractions(claimService);
    }

    @Test
    void submitClaim_returnsBadRequestForMissingOrInvalidFoundItemId() {
        ResponseEntity<?> missing = claimController.submitClaim(
                Map.of("verificationDetails", "Valid proof text"),
                auth
        );
        assertEquals(HttpStatus.BAD_REQUEST, missing.getStatusCode());

        ResponseEntity<?> nonNumeric = claimController.submitClaim(
                Map.of("foundItemId", "abc", "verificationDetails", "Valid proof text"),
                auth
        );
        assertEquals(HttpStatus.BAD_REQUEST, nonNumeric.getStatusCode());
        verifyNoInteractions(claimService);
    }

    @Test
    void submitClaim_returnsConflictForDuplicateActiveClaim() {
        when(claimService.submitClaim(10L, "Valid ownership proof details", "alice@campus.edu"))
                .thenThrow(new IllegalStateException("You already have a pending or approved claim for this item"));

        ResponseEntity<?> response = claimController.submitClaim(
                Map.of("foundItemId", 10, "verificationDetails", "Valid ownership proof details"),
                auth
        );
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    }

    @Test
    void getClaimById_returnsForbiddenAndNotFoundAppropriately() {
        when(claimService.getClaimById(1L, "alice@campus.edu"))
                .thenThrow(new AccessDeniedException("Access denied"));
        when(claimService.getClaimById(2L, "alice@campus.edu"))
                .thenThrow(new NoSuchElementException("Claim not found"));

        assertEquals(HttpStatus.FORBIDDEN, claimController.getClaimById(1L, auth).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, claimController.getClaimById(2L, auth).getStatusCode());
    }
}
