package com.smartrecover.smartrecover.service;

import com.smartrecover.smartrecover.entity.FoundItem;
import com.smartrecover.smartrecover.entity.LostItem;
import com.smartrecover.smartrecover.entity.Match;
import com.smartrecover.smartrecover.entity.User;
import com.smartrecover.smartrecover.repository.FoundItemRepository;
import com.smartrecover.smartrecover.repository.LostItemRepository;
import com.smartrecover.smartrecover.repository.MatchRepository;
import com.smartrecover.smartrecover.repository.NotificationRepository;
import com.smartrecover.smartrecover.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MatchAndItemServiceTest {

    @Mock private MatchRepository matchRepository;
    @Mock private LostItemRepository lostItemRepository;
    @Mock private FoundItemRepository foundItemRepository;
    @Mock private NotificationRepository notificationRepository;
    @Mock private UserRepository userRepository;
    @Mock private GeminiService geminiService;

    @InjectMocks private MatchService matchService;

    @Test
    void updateMatchStatus_blocksNonParticipantStudent() {
        User owner = new User(); owner.setId(1L); owner.setEmail("owner@campus.edu"); owner.setRole("STUDENT");
        User finder = new User(); finder.setId(2L); finder.setEmail("finder@campus.edu"); finder.setRole("STUDENT");
        User outsider = new User(); outsider.setId(3L); outsider.setEmail("outsider@campus.edu"); outsider.setRole("STUDENT");

        LostItem lost = new LostItem(); lost.setId(10L); lost.setReportedBy(owner); lost.setStatus("OPEN");
        FoundItem found = new FoundItem(); found.setId(20L); found.setReportedBy(finder); found.setStatus("OPEN");
        Match match = new Match(); match.setId(30L); match.setLostItem(lost); match.setFoundItem(found); match.setStatus("PENDING");

        when(userRepository.findByEmail("outsider@campus.edu")).thenReturn(Optional.of(outsider));
        when(matchRepository.findById(30L)).thenReturn(Optional.of(match));

        assertThrows(AccessDeniedException.class,
                () -> matchService.updateMatchStatus(30L, "CONFIRMED", "outsider@campus.edu"));
        verify(matchRepository, never()).save(any());
    }

    @Test
    void getMatchesForUser_scopesStudentAndShowsAllToAdmin() {
        User student = new User(); student.setId(1L); student.setRole("STUDENT");
        User admin = new User(); admin.setId(99L); admin.setRole("ADMIN");

        when(userRepository.findByEmail("student@campus.edu")).thenReturn(Optional.of(student));
        when(userRepository.findByEmail("admin@campus.edu")).thenReturn(Optional.of(admin));
        when(matchRepository.findByParticipantUserIdOrderByMatchPercentageDesc(1L)).thenReturn(List.of());
        when(matchRepository.findAllByOrderByMatchPercentageDesc()).thenReturn(List.of());

        matchService.getMatchesForUser("student@campus.edu");
        matchService.getMatchesForUser("admin@campus.edu");

        verify(matchRepository).findByParticipantUserIdOrderByMatchPercentageDesc(1L);
        verify(matchRepository).findAllByOrderByMatchPercentageDesc();
    }

    @Test
    void geminiService_ruleBasedFactorsMatchFrontendChipsAndAvoidsIdenticalConfidence() {
        GeminiService gs = new GeminiService();
        LostItem lost = new LostItem();
        lost.setItemName("Black Backpack");
        lost.setCategory("Bag/Backpack");
        lost.setColor("Black");
        lost.setLocation("Library");
        lost.setLostDate(LocalDate.of(2026, 12, 1));
        lost.setDescription("Zipper scratch on pocket");

        FoundItem found = new FoundItem();
        found.setItemName("Black Backpack");
        found.setCategory("Bag/Backpack");
        found.setColor("Black");
        found.setLocation("Library");
        found.setFoundDate(LocalDate.of(2026, 12, 2));
        found.setDescription("Zipper scratch on front pocket");

        String reason = gs.analyzeMatchRuleBased(lost, found);
        assertTrue(reason.contains("Item Name"));
        assertTrue(reason.contains("Category"));
        assertTrue(reason.contains("Color"));
        assertTrue(reason.contains("Location"));
        assertTrue(reason.contains("Description"));
        assertTrue(reason.contains("Date Range"));
        assertEquals(100.0, gs.semanticScore(lost, found));
    }
}
