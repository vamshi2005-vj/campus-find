package com.campusfind.service;

import com.campusfind.entity.*;
import com.campusfind.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ClaimFallbackTests {
    @Test
    void unavailableAiSendsClaimToHumanReviewInsteadOfAutoApproving() {
        ObjectProvider<ChatClient> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(null);
        var verification = new AiClaimVerificationService(provider);
        var claimRepository = mock(ClaimRepository.class);
        var foundRepository = mock(FoundItemRepository.class);
        var custodyRepository = mock(CustodyLogRepository.class);
        var passwordEncoder = mock(PasswordEncoder.class);
        var service = new ClaimService(claimRepository, foundRepository, custodyRepository,
                passwordEncoder, verification, new ObjectMapper(), 3);

        var item = new FoundItem();
        item.setStatus(FoundItemStatus.OPEN);
        item.setPrivateDetails("Distinctive blue stitching inside the wallet");
        var claimant = new User();
        var claim = new Claim();
        claim.setFoundItem(item);
        claim.setClaimant(claimant);
        claim.setVerificationQuestionsJson("[\"Question one\",\"Question two\",\"Question three\"]");

        var response = service.answer(claim, java.util.List.of("Blue stitching inside", "Library", "A keychain"));

        assertEquals(ClaimDecision.NEEDS_HUMAN_REVIEW, response.decision());
        assertEquals(ClaimStatus.PENDING_VERIFICATION, response.status());
        assertNull(response.otp());
        assertEquals(0, claim.getFailedAttempts());
        verify(claimRepository).save(claim);
    }
}
