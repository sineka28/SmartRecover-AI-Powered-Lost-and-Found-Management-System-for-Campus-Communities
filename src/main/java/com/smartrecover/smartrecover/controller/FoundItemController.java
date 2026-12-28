package com.smartrecover.smartrecover.controller;

import com.smartrecover.smartrecover.dto.ApiResponse;
import com.smartrecover.smartrecover.dto.FoundItemDto;
import com.smartrecover.smartrecover.entity.FoundItem;
import com.smartrecover.smartrecover.entity.User;
import com.smartrecover.smartrecover.service.FoundItemService;
import com.smartrecover.smartrecover.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/found-items")
public class FoundItemController {

    @Autowired
    private FoundItemService foundItemService;

    @Autowired
    private UserService userService;

    @PostMapping
    public ResponseEntity<FoundItemDto> addFoundItem(@RequestBody FoundItem foundItem,
                                                     Authentication authentication) {
        FoundItem saved = foundItemService.saveFoundItem(foundItem, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(FoundItemDto.from(saved));
    }

    @GetMapping
    public ResponseEntity<List<FoundItemDto>> getAllFoundItems() {
        List<FoundItemDto> items = foundItemService.getAllFoundItems().stream()
                .map(FoundItemDto::from)
                .toList();
        return ResponseEntity.ok(items);
    }

    @GetMapping("/my")
    public ResponseEntity<List<FoundItemDto>> getMyFoundItems(Authentication authentication) {
        User currentUser = userService.getUserByEmail(authentication.getName());
        List<FoundItemDto> items = foundItemService.getFoundItemsByUser(currentUser.getId()).stream()
                .map(FoundItemDto::from)
                .toList();
        return ResponseEntity.ok(items);
    }

    @GetMapping("/{id}")
    public ResponseEntity<FoundItemDto> getFoundItemById(@PathVariable Long id) {
        return ResponseEntity.ok(FoundItemDto.from(foundItemService.getFoundItemById(id)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<FoundItemDto> updateFoundItem(@PathVariable Long id,
                                                        @RequestBody FoundItem foundItem,
                                                        Authentication authentication) {
        FoundItem updated = foundItemService.updateFoundItem(id, foundItem, authentication.getName());
        return ResponseEntity.ok(FoundItemDto.from(updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteFoundItem(@PathVariable Long id, Authentication authentication) {
        foundItemService.deleteFoundItem(id, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Found item deleted", null));
    }
}
