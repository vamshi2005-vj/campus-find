package com.campusfind.service;

import com.campusfind.entity.ItemCategory;
import com.campusfind.entity.User;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AiPrivacyTests {
    @Test
    void fallbackNeverCopiesFinderNotesIntoPublicSummary() {
        ObjectProvider<ChatClient> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);
        var service = new AiExtractionService(provider, mock(ImagePrivacyService.class));

        var extraction = service.extract("missing.jpg", ItemCategory.WALLET, "wallet",
                "UNKNOWN", "black", "private clue: a photo of my dog", "ROLL-123");

        assertFalse(extraction.publicSummary().contains("private clue"));
        assertFalse(extraction.publicSummary().contains("dog"));
        assertNull(extraction.detectedRollNumber());
        assertEquals("private clue: a photo of my dog", extraction.privateDetails());
    }

    @Test
    void certificateRollNumberHintIsRetainedAsPrivateData() {
        ObjectProvider<ChatClient> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);
        var service = new AiExtractionService(provider, mock(ImagePrivacyService.class));

        var extraction = service.extract("missing.jpg", ItemCategory.CERTIFICATE, "degree certificate",
                "UNKNOWN", "white", "Graduation certificate", "ROLL-123");

        assertEquals("ROLL-123", extraction.detectedRollNumber());
        assertFalse(extraction.publicSummary().contains("ROLL-123"));
        assertFalse(extraction.publicSummary().contains("Graduation certificate"));
    }

    @Test
    void aiEnrichmentKeepsUserSelectedCategoryAndDetails() {
        ObjectProvider<ChatClient> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);
        var service = new AiExtractionService(provider, mock(ImagePrivacyService.class));
        var aiResult = new AiExtractionService.Extraction(ItemCategory.WALLET, "tablet", "OtherBrand",
                "red", "AI summary", "AI private details", null);

        var extraction = service.preferUserSuppliedValues(aiResult, ItemCategory.ELECTRONICS,
                "laptop", "ACME", "black", null, null);

        assertEquals(ItemCategory.ELECTRONICS, extraction.category());
        assertEquals("laptop", extraction.subtype());
        assertEquals("ACME", extraction.brand());
        assertEquals("black", extraction.primaryColor());
    }

    @Test
    void userJsonDoesNotExposePasswordHash() throws Exception {
        var user = new User();
        user.setFullName("Campus Student");
        user.setEmail("student@example.edu");
        user.setPasswordHash("bcrypt-secret");

        String json = new ObjectMapper().findAndRegisterModules().writeValueAsString(user);

        assertFalse(json.contains("passwordHash"));
        assertFalse(json.contains("bcrypt-secret"));
    }
}
