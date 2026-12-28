package com.smartrecover.smartrecover.controller;

import com.smartrecover.smartrecover.dto.ApiResponse;
import com.smartrecover.smartrecover.dto.LostItemDto;
import com.smartrecover.smartrecover.entity.LostItem;
import com.smartrecover.smartrecover.entity.User;
import com.smartrecover.smartrecover.service.LostItemService;
import com.smartrecover.smartrecover.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/lost-items")
public class LostItemController {

    @Autowired
    private LostItemService lostItemService;

    @Autowired
    private UserService userService;

    @PostMapping
    public ResponseEntity<LostItemDto> addLostItem(@RequestBody LostItem lostItem, Authentication authentication) {
        LostItem saved = lostItemService.saveLostItem(lostItem, authentication.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(LostItemDto.from(saved));
    }

    @GetMapping
    public ResponseEntity<List<LostItemDto>> getAllLostItems() {
        List<LostItemDto> items = lostItemService.getAllLostItems().stream()
                .map(LostItemDto::from)
                .toList();
        return ResponseEntity.ok(items);
    }

    @GetMapping("/my")
    public ResponseEntity<List<LostItemDto>> getMyLostItems(Authentication authentication) {
        User currentUser = userService.getUserByEmail(authentication.getName());
        List<LostItemDto> items = lostItemService.getLostItemsByUser(currentUser.getId()).stream()
                .map(LostItemDto::from)
                .toList();
        return ResponseEntity.ok(items);
    }

    @GetMapping("/{id}")
    public ResponseEntity<LostItemDto> getLostItemById(@PathVariable Long id) {
        return ResponseEntity.ok(LostItemDto.from(lostItemService.getLostItemById(id)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<LostItemDto> updateLostItem(@PathVariable Long id,
                                                      @RequestBody LostItem lostItem,
                                                      Authentication authentication) {
        LostItem updated = lostItemService.updateLostItem(id, lostItem, authentication.getName());
        return ResponseEntity.ok(LostItemDto.from(updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteLostItem(@PathVariable Long id, Authentication authentication) {
        lostItemService.deleteLostItem(id, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Lost item deleted", null));
    }
}
