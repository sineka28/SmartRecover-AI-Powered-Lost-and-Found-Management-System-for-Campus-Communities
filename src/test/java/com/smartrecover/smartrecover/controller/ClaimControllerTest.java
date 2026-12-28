package com.smartrecover.smartrecover.controller;

import com.smartrecover.smartrecover.dto.ClaimDto;
import com.smartrecover.smartrecover.dto.PublicUserDto;
import com.smartrecover.smartrecover.entity.Claim;
import com.smartrecover.smartrecover.entity.FoundItem;
import com.smartrecover.smartrecover.entity.User;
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
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ClaimControllerTest {

    @Mock private ClaimService claimService;
    @InjectMocks private ClaimController claimController;

    private final Authentication studentAuth = new UsernamePasswordAuthenticationToken(
            "alice@campus.edu", "n/a", List.of(new SimpleGrantedAuthority("ROLE_STUDENT")));

    @Test
    void submitClaim_returnsCreatedDtoWithoutPrivatePiiAndIgnoresClientStatus() {
        User alice = new User();
        alice.setId(1L);
        alice.setName("Alice");
        alice.setEmail("alice@campus.edu");
        alice.setPhone("555-0100");
        alice.setRegNo("CS001");

        FoundItem item = new FoundItem();
        item.setId(10L);
        item.setItemName("Blue Backpack");

        Claim created = new Claim();
        created.setId(42L);
        created.setStatus("PENDING");
        created.setClaimant(alice);
        created.setFoundItem(item);

        when(claimService.submitClaim(10L, "My initials are inside the pocket.", "alice@campus.edu"))
                .thenReturn(created);

        Map<String, Object> body = new HashMap<>();
        body.put("foundItemId", 10);
        body.put("verificationDetails", "My initials are inside the pocket.");
        body.put("status", "APPROVED");

        ResponseEntity<?> response = claimController.submitClaim(body, studentAuth);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        ClaimDto dto = assertInstanceOf(ClaimDto.class, response.getBody());
        assertEquals("PENDING", dto.status());
        assertInstanceOf(PublicUserDto.class, dto.claimant()); // never exposes phone/email/regNo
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
                studentAuth
        );
        assertEquals(HttpStatus.BAD_REQUEST, missing.getStatusCode());

        ResponseEntity<?> nonNumeric = claimController.submitClaim(
                Map.of("foundItemId", "abc", "verificationDetails", "Valid proof text"),
                studentAuth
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
                studentAuth
        );
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    }

    @Test
    void getClaimById_returnsForbiddenAndNotFoundAppropriately() {
        when(claimService.getClaimById(1L, "alice@campus.edu"))
                .thenThrow(new AccessDeniedException("Access denied"));
        when(claimService.getClaimById(2L, "alice@campus.edu"))
                .thenThrow(new NoSuchElementException("Claim not found"));

        assertEquals(HttpStatus.FORBIDDEN, claimController.getClaimById(1L, studentAuth).getStatusCode());
        assertEquals(HttpStatus.NOT_FOUND, claimController.getClaimById(2L, studentAuth).getStatusCode());
    }
}
