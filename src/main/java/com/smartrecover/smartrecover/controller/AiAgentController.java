package com.smartrecover.smartrecover.controller;

import com.smartrecover.smartrecover.dto.ApiResponse;
import com.smartrecover.smartrecover.service.AiAgentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiAgentController {

    @Autowired
    private AiAgentService aiAgentService;

    @PostMapping("/chat")
    public ResponseEntity<?> chat(@RequestBody(required = false) Map<String, String> body) {
        String message = body != null ? body.getOrDefault("message", "") : "";
        String context = body != null ? body.getOrDefault("context", "lost_item_reporting") : "lost_item_reporting";
        String reply = aiAgentService.chat(message, context);
        return ResponseEntity.ok(Map.of(
                "reply", reply,
                "agent", "Report Agent",
                "mode", aiAgentService.isGeminiConfigured() ? "GEMINI_API" : "RULE_BASED"
        ));
    }

    @PostMapping("/enhance-description")
    public ResponseEntity<?> enhanceDescription(@RequestBody(required = false) Map<String, String> body) {
        if (body == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Request body is required"));
        }
        String simple = body.getOrDefault("simpleDescription", "");
        String category = body.getOrDefault("category", "");
        String color = body.getOrDefault("color", "");
        return ResponseEntity.ok(aiAgentService.enhanceDescriptionWithSource(simple, category, color));
    }

    @PostMapping("/verification-questions")
    public ResponseEntity<?> verificationQuestions(@RequestBody(required = false) Map<String, String> body) {
        String itemDescription = body != null ? body.getOrDefault("itemDescription", "") : "";
        String itemName = body != null ? body.getOrDefault("itemName", "") : "";
        List<String> questions = aiAgentService.generateVerificationQuestions(itemDescription, itemName);
        return ResponseEntity.ok(Map.of(
                "questions", questions,
                "agent", "Verification Agent",
                "itemName", itemName,
                "mode", aiAgentService.isGeminiConfigured() ? "GEMINI_API" : "RULE_BASED"
        ));
    }

    @PostMapping("/explain-match")
    public ResponseEntity<?> explainMatch(@RequestBody(required = false) Map<String, Object> body) {
        if (body == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Request body is required"));
        }
        String lostDesc = String.valueOf(body.getOrDefault("lostDescription", ""));
        String foundDesc = String.valueOf(body.getOrDefault("foundDescription", ""));
        double score = 0.0;
        if (body.get("matchScore") != null) {
            try {
                score = Double.parseDouble(body.get("matchScore").toString());
            } catch (NumberFormatException e) {
                return ResponseEntity.badRequest().body(ApiResponse.error("matchScore must be numeric"));
            }
        }
        return ResponseEntity.ok(aiAgentService.explainMatchWithSource(lostDesc, foundDesc, score));
    }

    /**
     * Accurately reports real implementation status — never fakes unimplemented agents as ACTIVE.
     */
    @GetMapping("/agents/status")
    public ResponseEntity<?> agentsStatus() {
        boolean gemini = aiAgentService.isGeminiConfigured();
        String aiMode = gemini ? "GEMINI_WITH_FALLBACK" : "RULE_BASED_FALLBACK";
        return ResponseEntity.ok(Map.of(
                "geminiConfigured", gemini,
                "agents", List.of(
                        agentStatus(1, "Report Agent", gemini ? "IMPLEMENTED" : "PARTIAL", aiMode,
                                "Guided form wizard + /api/ai/chat helper"),
                        agentStatus(2, "Vision Agent", "UNAVAILABLE", "NOT_IMPLEMENTED",
                                "Image upload works; automated AI image analysis is not yet integrated"),
                        agentStatus(3, "Description Agent", gemini ? "IMPLEMENTED" : "PARTIAL", aiMode,
                                "Text cleanup and search-friendly formatting"),
                        agentStatus(4, "Matching Agent", "IMPLEMENTED", "RULE_BASED_HEURISTIC",
                                "Weighted multi-factor matching (name, category, color, location, description, date)"),
                        agentStatus(5, "Explainable AI", gemini ? "IMPLEMENTED" : "PARTIAL", aiMode,
                                "Factor-by-factor match breakdown"),
                        agentStatus(6, "Verification Agent", gemini ? "IMPLEMENTED" : "PARTIAL", aiMode,
                                "Generates suggested ownership verification questions on demand"),
                        agentStatus(7, "Notification Agent", "IMPLEMENTED", "DATABASE_IN_APP",
                                "In-app notifications for matches, claims, and status updates"),
                        agentStatus(8, "Analytics Agent", "IMPLEMENTED", "DATABASE_AGGREGATES",
                                "Real-time statistics calculated directly from PostgreSQL")
                ),
                "system", "SmartRecover",
                "version", "2.1"
        ));
    }

    private Map<String, Object> agentStatus(int id, String name, String status, String mode, String desc) {
        return Map.of("id", id, "name", name, "status", status, "mode", mode, "description", desc);
    }
}
