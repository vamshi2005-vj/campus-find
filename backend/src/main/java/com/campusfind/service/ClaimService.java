package com.campusfind.service;

import com.campusfind.entity.*;
import com.campusfind.repository.*;
import com.campusfind.dto.ClaimDtos.ClaimAnswerResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.security.SecureRandom;
import java.util.*;

@Service
public class ClaimService {
    private final ClaimRepository claims;
    private final FoundItemRepository foundItems;
    private final CustodyLogRepository custodyLogs;
    private final PasswordEncoder passwordEncoder;
    private final AiClaimVerificationService ai;
    private final ObjectMapper objectMapper;
    private final int maxFailedAttempts;
    private static final SecureRandom RANDOM = new SecureRandom();

    public ClaimService(ClaimRepository claims, FoundItemRepository foundItems,
                        CustodyLogRepository custodyLogs, PasswordEncoder passwordEncoder,
                        AiClaimVerificationService ai, ObjectMapper objectMapper,
                        @Value("${campusfind.max-failed-claim-attempts:3}") int maxFailedAttempts) {
        this.claims=claims; this.foundItems=foundItems; this.custodyLogs=custodyLogs;
        this.passwordEncoder=passwordEncoder; this.ai=ai; this.objectMapper=objectMapper;
        this.maxFailedAttempts=maxFailedAttempts;
    }

    @Transactional
    public Claim create(FoundItem item, User claimant) {
        if (item.getStatus() != FoundItemStatus.OPEN &&
                item.getStatus() != FoundItemStatus.IN_STAFF_CUSTODY &&
                item.getStatus() != FoundItemStatus.PENDING_DROP_OFF)
            throw new IllegalArgumentException("This item is not available to claim");
        var existing=claims.findByFoundItemAndClaimant(item,claimant);
        if(existing.isPresent()) return existing.get();
        var claim=new Claim(); claim.setFoundItem(item); claim.setClaimant(claimant);
        claim.setVerificationQuestionsJson(toJson(ai.generateQuestions(item.getPrivateDetails())));
        claim.setAiDecision(ClaimDecision.PENDING);
        return claims.save(claim);
    }

    @Transactional
    public ClaimAnswerResponse answer(Claim claim, List<String> answers) {
        if(claim.getStatus()!=ClaimStatus.PENDING_VERIFICATION) throw new IllegalArgumentException("Claim is no longer pending");
        if(answers==null || answers.isEmpty() || answers.stream().anyMatch(answer->answer==null || answer.isBlank()))
            throw new IllegalArgumentException("All verification answers are required");
        claim.setClaimantAnswersJson(toJson(answers));
        var questions = fromJson(claim.getVerificationQuestionsJson());
        var evaluation=ai.evaluate(claim.getFoundItem().getPrivateDetails(), questions, answers);
        claim.setAiDecision(evaluation.decision());
        claim.setAiReasoning(evaluation.reasoning());
        String otp = null;
        if(evaluation.decision()==ClaimDecision.REJECTED) {
            claim.setFailedAttempts(claim.getFailedAttempts()+1);
            if(claim.getFailedAttempts()>=maxFailedAttempts) {
                claim.setStatus(ClaimStatus.REJECTED); claim.setAiDecision(ClaimDecision.REJECTED);
            }
        } else if(evaluation.decision()==ClaimDecision.APPROVED) {
            otp=issueOtp(claim);
        }
        claims.save(claim);
        return new ClaimAnswerResponse(claim.getId(), claim.getAiDecision(), claim.getStatus(), claim.getAiReasoning(), otp);
    }

    @Transactional
    public String review(Claim claim, User reviewer, boolean approved, String reason) {
        if(claim.getStatus()==ClaimStatus.COMPLETED) throw new IllegalArgumentException("Claim already completed");
        if(claim.getStatus()!=ClaimStatus.PENDING_VERIFICATION)
            throw new IllegalArgumentException("Only a pending claim can be reviewed");
        claim.setReviewedBy(reviewer);
        claim.setAiReasoning(reason);
        if(!approved) {
            claim.setStatus(ClaimStatus.REJECTED); claim.setAiDecision(ClaimDecision.REJECTED);
            claims.save(claim); return null;
        }
        String otp = issueOtp(claim);
        claims.save(claim);
        return otp;
    }

    private String issueOtp(Claim claim) {
        claim.setStatus(ClaimStatus.APPROVED); claim.setAiDecision(ClaimDecision.APPROVED);
        String otp=String.format("%06d",RANDOM.nextInt(1_000_000));
        claim.setHandoverOtpHash(passwordEncoder.encode(otp));
        claim.setOtpExpiresAt(Instant.now().plusSeconds(24*60*60));
        claim.getFoundItem().setStatus(FoundItemStatus.CLAIM_APPROVED);
        foundItems.save(claim.getFoundItem());
        return otp;
    }

    @Transactional
    public void complete(Claim claim, String otp, User actor) {
        if(claim.getStatus()!=ClaimStatus.APPROVED) throw new IllegalArgumentException("Claim is not approved");
        var item=claim.getFoundItem();
        boolean finderHasItem = item.getFinder().getId().equals(actor.getId()) &&
                (item.getCustodyHolder() == CustodyHolder.FINDER ||
                        item.getStatus() == FoundItemStatus.CLAIM_APPROVED &&
                                item.getDropOffDeadline() != null);
        boolean staffHasItem = (item.getCustodyHolder() == CustodyHolder.SECURITY_DESK ||
                item.getCustodyHolder() == CustodyHolder.ADMIN_BLOCK) &&
                (actor.getRole() == UserRole.STAFF || actor.getRole() == UserRole.ADMIN);
        boolean authorized = finderHasItem || staffHasItem;
        if(!authorized) throw new IllegalArgumentException("Only the current custodian can complete handover");
        if(claim.getOtpExpiresAt()==null || Instant.now().isAfter(claim.getOtpExpiresAt())) {
            claim.setStatus(ClaimStatus.EXPIRED); claims.save(claim); throw new IllegalArgumentException("OTP expired");
        }
        if(!passwordEncoder.matches(otp,claim.getHandoverOtpHash())) throw new IllegalArgumentException("Invalid OTP");
        CustodyHolder from=item.getCustodyHolder();
        item.setStatus(FoundItemStatus.RETURNED); item.setCustodyHolder(CustodyHolder.OWNER);
        claim.setStatus(ClaimStatus.COMPLETED);
        foundItems.save(item); claims.save(claim);
        var log=new CustodyLog(); log.setFoundItem(item); log.setFromHolder(from); log.setToHolder(CustodyHolder.OWNER);
        log.setActionType(CustodyAction.HANDED_OVER); log.setHandledBy(actor); log.setNotes("OTP-verified handover");
        custodyLogs.save(log);
    }

    public Claim get(Long id) { return claims.findById(id).orElseThrow(() -> new IllegalArgumentException("Claim not found")); }
    private String toJson(List<String> values) {
        try { return objectMapper.writeValueAsString(values); }
        catch(JsonProcessingException exception) { throw new IllegalStateException("Unable to serialize claim data", exception); }
    }
    private List<String> fromJson(String value) {
        try { return objectMapper.readValue(value, objectMapper.getTypeFactory().constructCollectionType(List.class,String.class)); }
        catch(JsonProcessingException exception) { throw new IllegalStateException("Unable to read verification questions", exception); }
    }
}
