package com.smartrecover.smartrecover.service;

import com.smartrecover.smartrecover.dto.LoginResponse;
import com.smartrecover.smartrecover.dto.RegisterRequest;
import com.smartrecover.smartrecover.dto.UpdateProfileRequest;
import com.smartrecover.smartrecover.entity.User;
import com.smartrecover.smartrecover.repository.UserRepository;
import com.smartrecover.smartrecover.security.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtUtil jwtUtil;

    @Transactional
    public User register(RegisterRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new IllegalStateException("Unable to create account with this email address");
        }

        User user = new User();
        user.setName(request.getName().trim());
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRegNo(trimOrNull(request.getRegNo()));
        user.setPhone(trimOrNull(request.getPhone()));
        // Role is ALWAYS forced to STUDENT on self-registration
        user.setRole("STUDENT");

        return userRepository.save(user);
    }

    public LoginResponse login(String email, String password) {
        if (email == null || password == null) {
            throw new IllegalArgumentException("Invalid email or password");
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new IllegalArgumentException("Invalid email or password"));

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new IllegalArgumentException("Invalid email or password");
        }

        String token = jwtUtil.generateToken(user.getEmail());

        return new LoginResponse(
                token,
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole(),
                user.getRegNo(),
                user.getProfileImageUrl()
        );
    }

    public User getUserById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + id));
    }

    public User getUserByEmail(String email) {
        String normalized = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        return userRepository.findByEmail(normalized)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @Transactional
    public User updateUserProfile(Long id, UpdateProfileRequest patch) {
        User existing = userRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + id));

        if (patch.getName() != null) {
            String trimmedName = patch.getName().trim();
            if (trimmedName.length() < 2) {
                throw new IllegalArgumentException("Name must be at least 2 characters");
            }
            existing.setName(trimmedName);
        }
        if (patch.getPhone() != null) existing.setPhone(trimOrNull(patch.getPhone()));
        if (patch.getRegNo() != null) existing.setRegNo(trimOrNull(patch.getRegNo()));
        if (patch.getProfileImageUrl() != null) {
            String url = patch.getProfileImageUrl().trim();
            if (!url.isEmpty() && !url.startsWith("/uploads/") && !url.startsWith("/api/files/")) {
                throw new IllegalArgumentException("Invalid profile image URL");
            }
            existing.setProfileImageUrl(url.isEmpty() ? null : url);
        }
        if (patch.getPassword() != null && !patch.getPassword().isEmpty()) {
            if (patch.getPassword().length() < 8) {
                throw new IllegalArgumentException("Password must be at least 8 characters long");
            }
            existing.setPassword(passwordEncoder.encode(patch.getPassword()));
        }

        return userRepository.save(existing);
    }

    @Transactional
    public void deleteUser(Long id) {
        User existing = userRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("User not found: " + id));
        if ("ADMIN".equalsIgnoreCase(existing.getRole())) {
            throw new IllegalStateException("Administrator accounts cannot be deleted through this endpoint");
        }
        try {
            userRepository.deleteById(id);
            userRepository.flush();
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            throw new IllegalStateException("Cannot delete user while they still have associated items, claims, or notifications");
        }
    }

    private String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
