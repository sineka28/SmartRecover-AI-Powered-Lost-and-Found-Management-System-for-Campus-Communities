package com.smartrecover.smartrecover.controller;

import com.smartrecover.smartrecover.dto.ApiResponse;
import com.smartrecover.smartrecover.dto.ClaimDto;
import com.smartrecover.smartrecover.entity.Claim;
import com.smartrecover.smartrecover.service.ClaimService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/claims")
public class ClaimController {

    @Autowired
    private ClaimService claimService;

    // ── Any authenticated user ────────────────────────────────────────────────

    @PostMapping
    public ResponseEntity<?> submitClaim(@RequestBody(required = false) Map<String, Object> body,
                                          Authentication authentication) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("Authentication required"));
        }
        try {
            if (body == null) {
                throw new IllegalArgumentException("Request body is required");
            }
            Long foundItemId = parseFoundItemId(body.get("foundItemId"));
            Object detailsValue = body.get("verificationDetails");
            if (detailsValue != null && !(detailsValue instanceof String)) {
                throw new IllegalArgumentException("verificationDetails must be a string");
            }
            String verificationDetails = (String) detailsValue;
            // Ignore any client-supplied status/claimant fields; ClaimService always sets status to PENDING.
            Claim claim = claimService.submitClaim(foundItemId, verificationDetails,
                    authentication.getName());
            return ResponseEntity.status(HttpStatus.CREATED).body(ClaimDto.from(claim, false));
        } catch (Exception e) {
            return mapException(e);
        }
    }

    @GetMapping("/my")
    public ResponseEntity<?> getMyClaims(Authentication authentication) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("Authentication required"));
        }
        try {
            List<ClaimDto> claims = claimService.getUserClaims(authentication.getName()).stream()
                    .map(c -> ClaimDto.from(c, false))
                    .toList();
            return ResponseEntity.ok(claims);
        } catch (Exception e) {
            return mapException(e);
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getClaimById(@PathVariable Long id, Authentication authentication) {
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.error("Authentication required"));
        }
        try {
            boolean isAdmin = authentication.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
            Claim claim = claimService.getClaimById(id, authentication.getName());
            return ResponseEntity.ok(ClaimDto.from(claim, isAdmin));
        } catch (Exception e) {
            return mapException(e);
        }
    }

    // ── Admin-only ────────────────────────────────────────────────────────────

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> getAllClaims() {
        try {
            List<ClaimDto> claims = claimService.getAllClaims().stream()
                    .map(c -> ClaimDto.from(c, true))
                    .toList();
            return ResponseEntity.ok(claims);
        } catch (Exception e) {
            return mapException(e);
        }
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> updateClaimStatus(@PathVariable Long id,
                                                @RequestBody(required = false) Map<String, String> body) {
        try {
            if (body == null) {
                throw new IllegalArgumentException("Request body is required");
            }
            String status = body.get("status");
            String remarks = body.get("adminRemarks");
            Claim claim = claimService.updateClaimStatus(id, status, remarks);
            return ResponseEntity.ok(ClaimDto.from(claim, true));
        } catch (Exception e) {
            return mapException(e);
        }
    }

    @PutMapping("/{id}/return")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> markReturned(@PathVariable Long id,
                                          @RequestBody(required = false) Map<String, String> body) {
        try {
            String remarks = body != null ? body.get("adminRemarks") : null;
            Claim claim = claimService.markClaimReturned(id, remarks);
            return ResponseEntity.ok(ClaimDto.from(claim, true));
        } catch (Exception e) {
            return mapException(e);
        }
    }

    private Long parseFoundItemId(Object rawId) {
        if (rawId == null) {
            throw new IllegalArgumentException("A valid foundItemId is required");
        }
        try {
            long parsed = Long.parseLong(rawId.toString().trim());
            if (parsed <= 0) {
                throw new IllegalArgumentException("A valid foundItemId is required");
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("A valid foundItemId is required");
        }
    }

    private ResponseEntity<ApiResponse<Void>> mapException(Exception e) {
        if (e instanceof IllegalArgumentException) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
        if (e instanceof AccessDeniedException) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.error("Access denied"));
        }
        if (e instanceof NoSuchElementException) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error(e.getMessage()));
        }
        if (e instanceof IllegalStateException) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiResponse.error(e.getMessage()));
        }
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error("Unable to process claim request"));
    }
}
