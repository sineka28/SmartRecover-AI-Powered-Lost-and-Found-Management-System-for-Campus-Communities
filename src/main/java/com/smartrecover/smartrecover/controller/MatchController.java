package com.smartrecover.smartrecover.controller;

import com.smartrecover.smartrecover.dto.ApiResponse;
import com.smartrecover.smartrecover.dto.MatchDto;
import com.smartrecover.smartrecover.entity.Match;
import com.smartrecover.smartrecover.service.MatchService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    @Autowired
    private MatchService matchService;

    @GetMapping
    public ResponseEntity<List<MatchDto>> getAllMatches(Authentication authentication) {
        List<MatchDto> matches = matchService.getMatchesForUser(authentication.getName()).stream()
                .map(MatchDto::from)
                .toList();
        return ResponseEntity.ok(matches);
    }

    @GetMapping("/{id}")
    public ResponseEntity<MatchDto> getMatchById(@PathVariable Long id, Authentication authentication) {
        Match match = matchService.getMatchById(id, authentication.getName());
        return ResponseEntity.ok(MatchDto.from(match));
    }

    @PostMapping("/find")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Integer>> findMatches() {
        int count = matchService.findMatches();
        return ResponseEntity.ok(ApiResponse.success("Found " + count + " new potential matches", count));
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<MatchDto> updateMatchStatus(@PathVariable Long id,
                                                      @RequestBody Map<String, String> body,
                                                      Authentication authentication) {
        String status = body != null ? body.get("status") : null;
        Match match = matchService.updateMatchStatus(id, status, authentication.getName());
        return ResponseEntity.ok(MatchDto.from(match));
    }
}
