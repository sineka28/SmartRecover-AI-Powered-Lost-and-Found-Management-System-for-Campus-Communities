package com.smartrecover.smartrecover.controller;

import com.smartrecover.smartrecover.dto.ApiResponse;
import com.smartrecover.smartrecover.dto.UpdateProfileRequest;
import com.smartrecover.smartrecover.dto.UserProfileDto;
import com.smartrecover.smartrecover.entity.User;
import com.smartrecover.smartrecover.service.UserService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    @Autowired
    private UserService userService;

    // ── Current-user endpoints (any authenticated user) ──────────────────────

    @GetMapping("/me")
    public ResponseEntity<UserProfileDto> getCurrentUser(Authentication authentication) {
        User user = userService.getUserByEmail(authentication.getName());
        return ResponseEntity.ok(UserProfileDto.from(user));
    }

    @PutMapping("/me")
    public ResponseEntity<UserProfileDto> updateCurrentUser(@Valid @RequestBody UpdateProfileRequest patch,
                                                            Authentication authentication) {
        User current = userService.getUserByEmail(authentication.getName());
        User updated = userService.updateUserProfile(current.getId(), patch);
        return ResponseEntity.ok(UserProfileDto.from(updated));
    }

    // ── Admin-only endpoints ─────────────────────────────────────────────────

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<UserProfileDto>> getAllUsers() {
        List<UserProfileDto> users = userService.getAllUsers().stream()
                .map(UserProfileDto::from)
                .toList();
        return ResponseEntity.ok(users);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserProfileDto> getUserById(@PathVariable Long id) {
        User user = userService.getUserById(id);
        return ResponseEntity.ok(UserProfileDto.from(user));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserProfileDto> updateUser(@PathVariable Long id,
                                                     @Valid @RequestBody UpdateProfileRequest patch) {
        User updated = userService.updateUserProfile(id, patch);
        return ResponseEntity.ok(UserProfileDto.from(updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Void>> deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.ok(ApiResponse.success("User deleted", null));
    }
}
