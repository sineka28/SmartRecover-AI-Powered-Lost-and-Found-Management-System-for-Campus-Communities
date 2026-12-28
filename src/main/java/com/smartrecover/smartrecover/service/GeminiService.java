package com.smartrecover.smartrecover.service;

import com.smartrecover.smartrecover.entity.FoundItem;
import com.smartrecover.smartrecover.entity.LostItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class GeminiService {

    private static final Logger log = LoggerFactory.getLogger(GeminiService.class);

    @Value("${gemini.api.key:}")
    private String apiKey;

    @Value("${gemini.model:gemini-2.5-flash}")
    private String model;

    private final RestTemplate restTemplate;

    public GeminiService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        this.restTemplate = new RestTemplate(factory);
    }

    public boolean isGeminiConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    /**
     * Rule-based deterministic analysis used during bulk matching (fast, no N+1 HTTP calls).
     */
    public String analyzeMatchRuleBased(LostItem lostItem, FoundItem foundItem) {
        return ruleBasedAnalysis(lostItem, foundItem);
    }

    /**
     * On-demand match analysis: calls Gemini when configured, otherwise returns transparent rule-based analysis.
     */
    public String analyzeMatch(LostItem lostItem, FoundItem foundItem) {
        if (isGeminiConfigured()) {
            try {
                String response = callGeminiApi(lostItem, foundItem);
                if (response != null && !response.isBlank()) {
                    return response;
                }
            } catch (Exception e) {
                log.warn("Gemini match explanation unavailable ({}); using rule-based analysis",
                        e.getClass().getSimpleName());
            }
        }
        return ruleBasedAnalysis(lostItem, foundItem);
    }

    /**
     * Weighted heuristic confidence score (0-100). This is NOT proof of ownership.
     * Combines name, category, color, location, description, and date proximity.
     */
    public double semanticScore(LostItem lostItem, FoundItem foundItem) {
        int score = 0;

        // Item Name (up to 30 pts)
        score += nameMatchScore(lostItem.getItemName(), foundItem.getItemName());

        // Category (20 pts)
        if (exactMatch(lostItem.getCategory(), foundItem.getCategory())) score += 20;

        // Color (15 pts)
        if (exactMatch(lostItem.getColor(), foundItem.getColor())) score += 15;

        // Location (15 pts)
        if (exactMatch(lostItem.getLocation(), foundItem.getLocation())) score += 15;

        // Description keyword overlap (up to 10 pts)
        score += keywordOverlapScore(lostItem.getDescription(), foundItem.getDescription(), 10);

        // Date Proximity (up to 10 pts)
        score += dateProximityScore(lostItem, foundItem);

        return Math.min(score, 100);
    }

    /**
     * Normalized coverage ratio (0-100) showing how many attributes were actually present & comparable.
     * Distinct from matchPercentage so the UI never displays a misleading duplicated metric.
     */
    public double calculateAiConfidence(LostItem lostItem, FoundItem foundItem) {
        int available = 0;
        int total = 6;
        if (hasText(lostItem.getItemName()) && hasText(foundItem.getItemName())) available++;
        if (hasText(lostItem.getCategory()) && hasText(foundItem.getCategory())) available++;
        if (hasText(lostItem.getColor()) && hasText(foundItem.getColor())) available++;
        if (hasText(lostItem.getLocation()) && hasText(foundItem.getLocation())) available++;
        if (hasText(lostItem.getDescription()) && hasText(foundItem.getDescription())) available++;
        if (lostItem.getLostDate() != null && foundItem.getFoundDate() != null) available++;

        double completeness = (double) available / total;
        double rawScore = semanticScore(lostItem, foundItem);
        return Math.round((rawScore * (0.5 + 0.5 * completeness)) * 10.0) / 10.0;
    }

    // ── Gemini API (secure header, never URL query param) ──────────────────────

    private String callGeminiApi(LostItem lostItem, FoundItem foundItem) {
        String url = String.format(
                "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent",
                model
        );

        String prompt = String.format(
                "You are assisting a campus lost & found system. Compare these two items factually. " +
                "Never state that a match proves ownership — always advise manual verification.\n\n" +
                "LOST ITEM:\n  Name: %s\n  Category: %s\n  Color: %s\n  Location: %s\n  Date: %s\n  Description: %s\n\n" +
                "FOUND ITEM:\n  Name: %s\n  Category: %s\n  Color: %s\n  Location: %s\n  Date: %s\n  Description: %s\n\n" +
                "Return a concise comparison under 180 words covering matching factors, differences, and a reminder to verify ownership.",
                safe(lostItem.getItemName()), safe(lostItem.getCategory()),
                safe(lostItem.getColor()), safe(lostItem.getLocation()),
                lostItem.getLostDate() != null ? lostItem.getLostDate().toString() : "N/A",
                safe(lostItem.getDescription()),
                safe(foundItem.getItemName()), safe(foundItem.getCategory()),
                safe(foundItem.getColor()), safe(foundItem.getLocation()),
                foundItem.getFoundDate() != null ? foundItem.getFoundDate().toString() : "N/A",
                safe(foundItem.getDescription())
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("x-goog-api-key", apiKey.trim());

        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt))))
        );

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

        @SuppressWarnings("unchecked")
        Map<String, Object> response = restTemplate.postForObject(url, entity, Map.class);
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
                        return "Gemini AI Comparison\n\n" + parts.get(0).get("text").toString().trim();
                    }
                }
            }
        }
        return null;
    }

    // ── Deterministic Rule-Based Analysis ──────────────────────────────────────

    private String ruleBasedAnalysis(LostItem lostItem, FoundItem foundItem) {
        StringBuilder sb = new StringBuilder();
        int score = 0;

        sb.append("Rule-Based Match Analysis (Weighted Heuristic — Not Proof of Ownership)\n\n");
        sb.append("Factor-by-factor breakdown:\n");

        int nameScore = nameMatchScore(lostItem.getItemName(), foundItem.getItemName());
        score += nameScore;
        if (nameScore >= 30) sb.append("✅ Item Name: Exact match (30 pts)\n");
        else if (nameScore >= 15) sb.append("⚡ Item Name: Shares key words (+").append(nameScore).append(" pts)\n");
        else if (nameScore > 0) sb.append("⚡ Item Name: Partial overlap (+").append(nameScore).append(" pts)\n");
        else sb.append("❌ Item Name: Different\n");

        if (exactMatch(lostItem.getCategory(), foundItem.getCategory())) {
            score += 20;
            sb.append("✅ Category: Match (20 pts)\n");
        } else {
            sb.append("❌ Category: Different\n");
        }

        if (!hasText(lostItem.getColor()) || !hasText(foundItem.getColor())) {
            sb.append("⚠️ Color: Missing on one or both items\n");
        } else if (exactMatch(lostItem.getColor(), foundItem.getColor())) {
            score += 15;
            sb.append("✅ Color: Match (15 pts)\n");
        } else {
            sb.append("❌ Color: Different\n");
        }

        if (exactMatch(lostItem.getLocation(), foundItem.getLocation())) {
            score += 15;
            sb.append("✅ Location: Match (15 pts)\n");
        } else {
            sb.append("❌ Location: Different\n");
        }

        int descScore = keywordOverlapScore(lostItem.getDescription(), foundItem.getDescription(), 10);
        score += descScore;
        if (descScore > 0) {
            sb.append("✅ Description: Shared keywords (+").append(descScore).append(" pts)\n");
        } else {
            sb.append("❌ Description: No significant keyword overlap\n");
        }

        int dateScore = dateProximityScore(lostItem, foundItem);
        score += dateScore;
        if (lostItem.getLostDate() == null || foundItem.getFoundDate() == null) {
            sb.append("⚠️ Date Range: Missing date on one or both items\n");
        } else if (dateScore > 0) {
            sb.append("✅ Date Range: Found within close range (+").append(dateScore).append(" pts)\n");
        } else {
            sb.append("❌ Date Range: Dates are far apart or found before lost\n");
        }

        score = Math.min(score, 100);
        sb.append("\nWeighted Score: ").append(score).append("%\n");

        if (score >= 80) {
            sb.append("Note: Strong attribute similarity. Confirm the match and submit ownership verification for admin review.");
        } else if (score >= 60) {
            sb.append("Note: Moderate similarity. Review details carefully and provide proof of ownership if claiming.");
        } else {
            sb.append("Note: Low similarity. Treat cautiously and verify details before taking action.");
        }

        return sb.toString();
    }

    // ── Scoring Helpers ────────────────────────────────────────────────────────

    private int nameMatchScore(String a, String b) {
        if (!hasText(a) || !hasText(b)) return 0;
        String an = a.trim().toLowerCase();
        String bn = b.trim().toLowerCase();
        if (an.equals(bn)) return 30;
        if (an.contains(bn) || bn.contains(an)) return 18;
        Set<String> aWords = significantWords(an);
        Set<String> bWords = significantWords(bn);
        if (aWords.isEmpty() || bWords.isEmpty()) return 0;
        Set<String> common = new HashSet<>(aWords);
        common.retainAll(bWords);
        if (common.isEmpty()) return 0;
        double overlapRatio = (double) common.size() / Math.min(aWords.size(), bWords.size());
        return (int) Math.round(overlapRatio * 18);
    }

    private int keywordOverlapScore(String a, String b, int maxPts) {
        if (!hasText(a) || !hasText(b)) return 0;
        Set<String> aW = significantWords(a.toLowerCase());
        Set<String> bW = significantWords(b.toLowerCase());
        if (aW.isEmpty() || bW.isEmpty()) return 0;
        Set<String> common = new HashSet<>(aW);
        common.retainAll(bW);
        if (common.isEmpty()) return 0;
        double ratio = (double) common.size() / Math.min(aW.size(), bW.size());
        return (int) Math.min(Math.round(ratio * maxPts), maxPts);
    }

    private int dateProximityScore(LostItem lostItem, FoundItem foundItem) {
        if (lostItem.getLostDate() == null || foundItem.getFoundDate() == null) return 0;
        long days = ChronoUnit.DAYS.between(lostItem.getLostDate(), foundItem.getFoundDate());
        if (days < 0) return 0; // found before it was lost
        if (days <= 1) return 10;
        if (days <= 3) return 8;
        if (days <= 7) return 5;
        if (days <= 14) return 2;
        return 0;
    }

    private Set<String> significantWords(String text) {
        if (text == null) return Collections.emptySet();
        Set<String> stopWords = Set.of(
                "the", "a", "an", "in", "on", "at", "for", "with", "of", "and", "or", "is", "it",
                "my", "i", "was", "to", "from", "near", "this", "that", "have", "has", "been"
        );
        return Arrays.stream(text.split("[\\s,;.!?/\\-]+"))
                .filter(w -> w.length() > 2 && !stopWords.contains(w))
                .collect(Collectors.toSet());
    }

    private boolean exactMatch(String a, String b) {
        if (!hasText(a) || !hasText(b)) return false;
        return a.trim().equalsIgnoreCase(b.trim());
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String safe(String v) {
        return v != null ? v : "N/A";
    }
}
