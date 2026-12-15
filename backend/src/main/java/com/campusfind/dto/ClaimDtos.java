package com.campusfind.dto;

import java.util.List;
import com.campusfind.entity.ClaimDecision;
import com.campusfind.entity.ClaimStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public class ClaimDtos {
    public record AnswersRequest(@NotEmpty List<@NotBlank String> answers) {}
    public record ReviewRequest(boolean approved, String reason) {}
    public record CompleteHandoverRequest(@NotBlank String otp) {}
    public record ClaimAnswerResponse(Long claimId, ClaimDecision decision, ClaimStatus status,
                                      String reasoning, String otp) {}
}
