package com.campusfind.controller;

import com.campusfind.dto.ClaimDtos.*;
import com.campusfind.entity.*;
import com.campusfind.repository.ClaimRepository;
import com.campusfind.service.ClaimService;
import com.campusfind.service.FoundItemService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class ClaimController {
    private final ClaimService claims;
    private final FoundItemService foundItems;

    public ClaimController(ClaimService claims, FoundItemService foundItems) {
        this.claims=claims; this.foundItems=foundItems;
    }

    @PostMapping("/found-items/{id}/claims")
    public Claim start(@PathVariable Long id, @AuthenticationPrincipal User claimant) {
        return claims.create(foundItems.get(id),claimant);
    }

    @PostMapping("/claims/{claimId}/answers")
    public ClaimAnswerResponse answers(@PathVariable Long claimId, @Valid @RequestBody AnswersRequest request,
                         @AuthenticationPrincipal User claimant) {
        var claim=claims.get(claimId);
        if(!claim.getClaimant().getId().equals(claimant.getId())) throw new IllegalArgumentException("Not your claim");
        return claims.answer(claim,request.answers());
    }

    @PostMapping("/claims/{claimId}/review")
    public Map<String,Object> review(@PathVariable Long claimId, @RequestBody ReviewRequest request,
                                     @AuthenticationPrincipal User reviewer) {
        if(reviewer.getRole()!=UserRole.ADMIN && reviewer.getRole()!=UserRole.STAFF &&
           !claims.get(claimId).getFoundItem().getFinder().getId().equals(reviewer.getId()))
            throw new IllegalArgumentException("Not authorized to review this claim");
        String otp=claims.review(claims.get(claimId),reviewer,request.approved(),request.reason());
        return otp==null?Map.of("approved",false):Map.of("approved",true,"otp",otp);
    }

    @PostMapping("/claims/{claimId}/complete-handover")
    public Map<String,Object> complete(@PathVariable Long claimId, @Valid @RequestBody CompleteHandoverRequest request,
                                       @AuthenticationPrincipal User actor) {
        var claim=claims.get(claimId);
        claims.complete(claim,request.otp(),actor);
        return Map.of("completed",true);
    }
}
