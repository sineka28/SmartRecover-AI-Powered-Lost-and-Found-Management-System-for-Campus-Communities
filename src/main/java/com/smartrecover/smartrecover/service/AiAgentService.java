package com.smartrecover.smartrecover.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

/**
 * AiAgentService — powers helper endpoints with Gemini API when configured,
 * falling back transparently to deterministic rule-based helpers when unavailable.
 */
@Service
public class AiAgentService {

    private static final Logger log = LoggerFactory.getLogger(AiAgentService.class);

    @Value("${gemini.api.key:}")
    private String apiKey;

    @Value("${gemini.model:gemini-2.5-flash}")
    private String model;

    private final RestTemplate restTemplate;

    public AiAgentService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        this.restTemplate = new RestTemplate(factory);
    }

    public boolean isGeminiConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    // ── Report Assistant ───────────────────────────────────────────────────────

    public String chat(String userMessage, String context) {
        String safeMessage = userMessage == null ? "" : userMessage.trim();
        if (safeMessage.isEmpty()) {
            return "Tell me what item you lost or found, including its color and where you last saw it.";
        }
        if (isGeminiConfigured()) {
            String prompt = String.format(
                    "You are a helpful campus lost & found assistant. Context: %s\n\nUser: %s\n\n" +
                    "Ask one concise follow-up question to gather useful identifying details. Under 70 words.",
                    safe(context), safeMessage
            );
            String reply = invokeGemini(prompt);
            if (reply != null) return reply;
        }
        return ruleBasedChat(safeMessage);
    }

    private String ruleBasedChat(String message) {
        String lower = message.toLowerCase();
        if (lower.contains("laptop") || lower.contains("computer")) {
            return "I noted a laptop. Which brand/color is it, and are there any stickers, dents, or scratches that would help identify it?";
        } else if (lower.contains("bag") || lower.contains("backpack")) {
            return "Got it — a bag. What brand and color is it, and were there any distinctive items or marks on it?";
        } else if (lower.contains("phone") || lower.contains("mobile")) {
            return "A phone — noted. What model, color, and case does it have? Mention any screen cracks or marks without sharing your PIN.";
        } else if (lower.contains("key") || lower.contains("keys")) {
            return "Keys noted. How many keys are on the ring, and are there any tags or keychains attached?";
        } else if (lower.contains("wallet") || lower.contains("purse")) {
            return "A wallet — noted. What color and material is it? Mention non-sensitive identifying details.";
        } else if (lower.contains("umbrella")) {
            return "An umbrella — noted. What color is it and does it have any brand markings or unique handle design?";
        }
        return "Thanks! Could you share unique marks, color, brand, or where you last saw the item to improve matching?";
    }

    // ── Description Enhancement ────────────────────────────────────────────────

    public Map<String, Object> enhanceDescriptionWithSource(String simpleDescription, String category, String color) {
        String cleanDesc = simpleDescription == null ? "" : simpleDescription.trim();
        if (cleanDesc.isEmpty()) {
            throw new IllegalArgumentException("Please enter a description to enhance");
        }
        if (isGeminiConfigured()) {
            String prompt = String.format(
                    "Rewrite this campus lost/found item description into 2 clear, factual, search-friendly sentences. " +
                    "Do NOT invent serial numbers, brands, damage, or ownership details not provided.\n\n" +
                    "Category: %s\nColor: %s\nInput: %s",
                    safe(category), safe(color), cleanDesc
            );
            String reply = invokeGemini(prompt);
            if (reply != null) {
                return Map.of("enhancedDescription", reply, "source", "GEMINI_API", "agent", "Description Agent", "original", cleanDesc);
            }
        }
        return Map.of(
                "enhancedDescription", ruleBasedEnhance(cleanDesc, category, color),
                "source", "RULE_BASED",
                "agent", "Description Agent",
                "original", cleanDesc
        );
    }

    private String ruleBasedEnhance(String desc, String category, String color) {
        String cat = (category != null && !category.isBlank()) ? category.trim() : "Item";
        String col = (color != null && !color.isBlank()) ? color.trim() : "unspecified color";
        return String.format("%s (%s): %s. Please verify unique identifying marks before handover.", cat, col, desc);
    }

    // ── Verification Question Generator ────────────────────────────────────────

    public List<String> generateVerificationQuestions(String itemDescription, String itemName) {
        if (isGeminiConfigured()) {
            String prompt = String.format(
                    "Generate 4 concise ownership verification questions that only the true owner would know. " +
                    "Do NOT ask about publicly visible color/brand. Return exactly 4 numbered lines.\n\nItem: %s\nDescription: %s",
                    safe(itemName), safe(itemDescription)
            );
            String reply = invokeGemini(prompt);
            if (reply != null) {
                List<String> questions = new ArrayList<>();
                for (String line : reply.split("\n")) {
                    String trimmed = line.replaceFirst("^\\d+[.)]\\s*", "").trim();
                    if (!trimmed.isEmpty()) questions.add(trimmed);
                }
                if (!questions.isEmpty()) return questions.subList(0, Math.min(4, questions.size()));
            }
        }
        return ruleBasedVerification(itemDescription, itemName);
    }

    private List<String> ruleBasedVerification(String desc, String name) {
        String lower = (safe(name) + " " + safe(desc)).toLowerCase();
        if (lower.contains("laptop") || lower.contains("computer")) {
            return List.of(
                    "What stickers or scratches, if any, are on the lid or body?",
                    "What is the approximate purchase month/year of this device?",
                    "Can you describe a unique mark or accessory included with it?",
                    "What desktop wallpaper or carrying sleeve was used?"
            );
        } else if (lower.contains("bag") || lower.contains("backpack")) {
            return List.of(
                    "What items were inside the bag when it was lost?",
                    "Describe any patches, pins, damage, or tags attached.",
                    "What color or pattern is the interior lining?",
                    "Which compartment held your main items?"
            );
        } else if (lower.contains("phone") || lower.contains("mobile")) {
            return List.of(
                    "What is the lock-screen wallpaper image?",
                    "Describe any cracks, scratches, or distinctive case marks.",
                    "What is the approximate purchase month/year?",
                    "Are there any charms, stickers, or card slots on the case?"
            );
        } else if (lower.contains("key")) {
            return List.of(
                    "How many keys are on the key ring?",
                    "Describe any attached tags, fobs, or keychains.",
                    "What general type of locks do these keys fit?",
                    "Are there any engravings or colored caps on the keys?"
            );
        }
        return List.of(
                "Describe any unique marks, scratches, or wear on the item.",
                "Approximately when and where did you acquire this item?",
                "Are there any labels, initials, or engravings on it?",
                "What accompanied or was contained inside the item?"
        );
    }

    // ── Match Explanation ──────────────────────────────────────────────────────

    public Map<String, Object> explainMatchWithSource(String lostDesc, String foundDesc, double score) {
        if (isGeminiConfigured()) {
            String prompt = String.format(
                    "Compare these two campus lost/found descriptions concisely in 2-3 sentences. " +
                    "Never claim ownership is confirmed.\n\nLost: %s\nFound: %s\nHeuristic Score: %.0f%%",
                    safe(lostDesc), safe(foundDesc), score
            );
            String reply = invokeGemini(prompt);
            if (reply != null) {
                return Map.of("explanation", reply, "source", "GEMINI_API", "agent", "Explainable AI", "matchScore", score);
            }
        }
        return Map.of(
                "explanation", ruleBasedExplain(score),
                "source", "RULE_BASED",
                "agent", "Explainable AI",
                "matchScore", score
        );
    }

    private String ruleBasedExplain(double score) {
        if (score >= 80) {
            return String.format("High attribute similarity (%.0f%% heuristic score). This does not prove ownership — confirm carefully and complete verification before handover.", score);
        }
        if (score >= 60) {
            return String.format("Moderate attribute similarity (%.0f%% heuristic score). Several details overlap, while others differ. Verify ownership details carefully.", score);
        }
        return String.format("Low attribute similarity (%.0f%% heuristic score). Treat cautiously and verify distinguishing features before claiming.", score);
    }

    // ── Secure Gemini Call (key in header, bounded timeouts, safe logging) ─────

    private String invokeGemini(String prompt) {
        String url = String.format(
                "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent",
                model
        );
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("x-goog-api-key", apiKey.trim());
            Map<String, Object> body = Map.of(
                    "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt))))
            );
            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.postForObject(url, new HttpEntity<>(body, headers), Map.class);
            if (response != null) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> candidates = (List<Map<String, Object>>) response.get("candidates");
                if (candidates != null && !candidates.isEmpty()) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> content = (Map<String, Object>) candidates.get(0).get("content");
                    if (content != null) {
                        @SuppressWarnings("unchecked")
                        List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");
                        if (parts != null && !parts.isEmpty() && parts.get(0).get("text") != null) {
                            return parts.get(0).get("text").toString().trim();
                        }
                    }
                }
            }
        } catch (Exception e) {
            // Never log API key or user prompt text
            log.warn("Gemini API request failed ({}); falling back to rule-based logic",
                    e.getClass().getSimpleName());
        }
        return null;
    }

    private String safe(String v) {
        return v != null ? v : "N/A";
    }
}
