package com.campusfind.service;

import com.campusfind.entity.*;
import com.campusfind.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class ClaimServiceTests {
    private final ClaimRepository claims = mock(ClaimRepository.class);
    private final FoundItemRepository foundItems = mock(FoundItemRepository.class);
    private final CustodyLogRepository custodyLogs = mock(CustodyLogRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final AiClaimVerificationService ai = mock(AiClaimVerificationService.class);
    private final ClaimService service = new ClaimService(claims, foundItems, custodyLogs,
            passwordEncoder, ai, new com.fasterxml.jackson.databind.ObjectMapper(), 3);

    @Test
    void studentCanStartClaimWhileItemIsWaitingForDropOff() {
        var item = new FoundItem();
        item.setStatus(FoundItemStatus.PENDING_DROP_OFF);
        item.setCustodyHolder(CustodyHolder.SECURITY_DESK);
        item.setDropOffDeadline(Instant.now().plusSeconds(3600));
        var claimant = new User();
        when(claims.findByFoundItemAndClaimant(item, claimant)).thenReturn(Optional.empty());
        when(ai.generateQuestions(anyString())).thenReturn(List.of("Private detail?"));
        when(claims.save(any(Claim.class))).thenAnswer(call -> call.getArgument(0));

        var claim = service.create(item, claimant);

        assertEquals(ClaimStatus.PENDING_VERIFICATION, claim.getStatus());
        verify(claims).save(claim);
    }

    @Test
    void finderCanCompleteApprovedClaimBeforeStaffReceivesItem() {
        var finder = new User();
        finder.setId(1L);
        finder.setRole(UserRole.STUDENT);
        var item = new FoundItem();
        item.setFinder(finder);
        item.setCustodyHolder(CustodyHolder.SECURITY_DESK);
        item.setStatus(FoundItemStatus.CLAIM_APPROVED);
        item.setDropOffDeadline(Instant.now().plusSeconds(3600));
        var claim = approvedClaim(item);
        when(passwordEncoder.matches("123456", "hashed-otp")).thenReturn(true);

        service.complete(claim, "123456", finder);

        assertEquals(FoundItemStatus.RETURNED, item.getStatus());
        assertEquals(CustodyHolder.OWNER, item.getCustodyHolder());
        assertEquals(ClaimStatus.COMPLETED, claim.getStatus());
        verify(custodyLogs).save(any(CustodyLog.class));
    }

    @Test
    void finderCannotCompleteAfterStaffHasReceivedItem() {
        var finder = new User();
        finder.setId(1L);
        finder.setRole(UserRole.STUDENT);
        var item = new FoundItem();
        item.setFinder(finder);
        item.setCustodyHolder(CustodyHolder.SECURITY_DESK);
        item.setStatus(FoundItemStatus.CLAIM_APPROVED);
        var claim = approvedClaim(item);
        when(passwordEncoder.matches("123456", "hashed-otp")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> service.complete(claim, "123456", finder));
    }

    @Test
    void staffCanCompleteApprovedClaimAfterReceivingItem() {
        var finder = new User();
        finder.setId(1L);
        var staff = new User();
        staff.setRole(UserRole.STAFF);
        var item = new FoundItem();
        item.setFinder(finder);
        item.setCustodyHolder(CustodyHolder.SECURITY_DESK);
        item.setStatus(FoundItemStatus.CLAIM_APPROVED);
        var claim = approvedClaim(item);
        when(passwordEncoder.matches("123456", "hashed-otp")).thenReturn(true);

        service.complete(claim, "123456", staff);

        assertEquals(FoundItemStatus.RETURNED, item.getStatus());
        assertEquals(ClaimStatus.COMPLETED, claim.getStatus());
    }

    private Claim approvedClaim(FoundItem item) {
        var claim = new Claim();
        claim.setFoundItem(item);
        claim.setStatus(ClaimStatus.APPROVED);
        claim.setHandoverOtpHash("hashed-otp");
        claim.setOtpExpiresAt(Instant.now().plusSeconds(3600));
        return claim;
    }
}
