package com.campusfind.service;

import com.campusfind.entity.ItemCategory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeTypeUtils;

@Service
public class AiExtractionService {
    private static final Logger log = LoggerFactory.getLogger(AiExtractionService.class);
    private final ObjectProvider<ChatClient> chatClients;
    private final ImagePrivacyService imagePrivacy;

    public AiExtractionService(ObjectProvider<ChatClient> chatClients, ImagePrivacyService imagePrivacy) {
        this.chatClients = chatClients;
        this.imagePrivacy = imagePrivacy;
    }

    public record Extraction(ItemCategory category, String subtype, String brand, String primaryColor,
                             String publicSummary, String privateDetails, String detectedRollNumber) {}

    public Extraction extract(String imagePath, ItemCategory category, String subtype, String brand,
                              String primaryColor, String notes, String rollHint) {
        try {
            ChatClient chatClient = chatClients.getIfAvailable();
            if (chatClient == null) return fallback(category, subtype, brand, primaryColor, notes, rollHint);
            var resource = imagePrivacy.originalResource(imagePath);
            String contentType = imagePrivacy.mediaType(imagePath).toString();
            Extraction result = chatClient.prompt()
                    .user(user -> user
                            .text("""
                                Analyze this found-item image and finder notes. Return structured fields:
                                category, subtype, brand, primaryColor, publicSummary, privateDetails,
                                detectedRollNumber.
                                Public summary must contain only generic visible item attributes and MUST NOT
                                reveal finder notes, serial numbers, names, roll numbers, contents, unique marks,
                                or ownership-verification clues. Put identifying clues in privateDetails.
                                Use UNKNOWN for uncertain attributes.
                                For an ID card or certificate, extract
                                a visible document or card number if confidently readable.
                                Finder notes: {notes}
                                User-supplied document-number hint: {rollHint}
                                """)
                            .param("notes", notes == null ? "" : notes)
                            .param("rollHint", rollHint == null ? "" : rollHint)
                            .media(MimeTypeUtils.parseMimeType(contentType), resource))
                    .call()
                    .entity(Extraction.class);
            if (result == null) throw new IllegalStateException("AI returned no extraction");
            return preferUserSuppliedValues(result, category, subtype, brand, primaryColor, notes, rollHint);
        } catch (RuntimeException exception) {
            log.warn("AI enrichment unavailable; using safe extraction defaults: {}", exception.getMessage());
            return fallback(category, subtype, brand, primaryColor, notes, rollHint);
        }
    }

    Extraction preferUserSuppliedValues(Extraction result, ItemCategory category, String subtype, String brand,
                                        String primaryColor, String notes, String rollHint) {
        ItemCategory resolvedCategory = category != null ? category
                : result.category() == null ? ItemCategory.OTHER : result.category();
        String summary = nonBlank(result.publicSummary(),
                safePublicSummary(category, subtype, brand, primaryColor));
        if (containsPrivateText(summary, notes) || containsPrivateText(summary, rollHint)) {
            summary = safePublicSummary(category, subtype, brand, primaryColor);
        }
        return new Extraction(resolvedCategory, nonBlank(subtype, result.subtype()),
                nonBlank(brand, result.brand()), nonBlank(primaryColor, result.primaryColor()), summary,
                nonBlank(result.privateDetails(), notes),
                supportsRollNumber(category) || supportsRollNumber(resolvedCategory)
                        ? nonBlank(result.detectedRollNumber(), rollHint) : null);
    }

    private Extraction fallback(ItemCategory category, String subtype, String brand, String color,
                                String notes, String rollHint) {
        ItemCategory safeCategory = category == null ? ItemCategory.OTHER : category;
        return new Extraction(safeCategory, nonBlank(subtype, "UNKNOWN"), nonBlank(brand, "UNKNOWN"),
                nonBlank(color, "UNKNOWN"), safePublicSummary(safeCategory, subtype, brand, color),
                nonBlank(notes, "No private notes supplied"),
                supportsRollNumber(safeCategory) ? rollHint : null);
    }

    private boolean supportsRollNumber(ItemCategory category) {
        return category == ItemCategory.ID_CARD || category == ItemCategory.CERTIFICATE;
    }

    private String safePublicSummary(ItemCategory category, String subtype, String brand, String color) {
        return String.format("Found %s %s %s item",
                nonBlank(color, "UNKNOWN").toLowerCase(),
                nonBlank(brand, "UNKNOWN").toLowerCase(),
                nonBlank(subtype, category == null ? "item" : category.name().toLowerCase()).toLowerCase());
    }

    private String nonBlank(String value, String fallback) {
        return value == null || value.isBlank() ? nonBlankFallback(fallback) : value.trim();
    }

    private String nonBlankFallback(String fallback) {
        return fallback == null || fallback.isBlank() ? "UNKNOWN" : fallback.trim();
    }

    private boolean containsPrivateText(String summary, String privateText) {
        return privateText != null && !privateText.isBlank() &&
                summary.toLowerCase().contains(privateText.trim().toLowerCase());
    }
}
