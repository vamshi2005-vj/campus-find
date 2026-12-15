package com.campusfind.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name="claims", uniqueConstraints=@UniqueConstraint(name="uk_claim_per_item_user", columnNames={"found_item_id","claimant_id"}),
 indexes={@Index(name="idx_claims_item_status",columnList="found_item_id,status"),@Index(name="idx_claims_claimant",columnList="claimant_id,status")})
public class Claim {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) @JoinColumn(name="found_item_id") private FoundItem foundItem;
    @ManyToOne(optional=false) @JoinColumn(name="claimant_id") private User claimant;
    @Column(columnDefinition="JSON") private String verificationQuestionsJson;
    @Column(columnDefinition="JSON") private String claimantAnswersJson;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private ClaimDecision aiDecision=ClaimDecision.PENDING;
    @Column(length=500) private String aiReasoning;
    @Column(nullable=false) private int failedAttempts;
    @Column(length=255) private String handoverOtpHash;
    private Instant otpExpiresAt;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private ClaimStatus status=ClaimStatus.PENDING_VERIFICATION;
    @ManyToOne @JoinColumn(name="reviewed_by_user_id") private User reviewedBy;
    private Instant createdAt=Instant.now();
    private Instant updatedAt=Instant.now();
    public Long getId(){return id;} public void setId(Long id){this.id=id;}
    public FoundItem getFoundItem(){return foundItem;} public void setFoundItem(FoundItem foundItem){this.foundItem=foundItem;}
    public User getClaimant(){return claimant;} public void setClaimant(User claimant){this.claimant=claimant;}
    public String getVerificationQuestionsJson(){return verificationQuestionsJson;} public void setVerificationQuestionsJson(String value){this.verificationQuestionsJson=value;}
    public String getClaimantAnswersJson(){return claimantAnswersJson;} public void setClaimantAnswersJson(String value){this.claimantAnswersJson=value;}
    public ClaimDecision getAiDecision(){return aiDecision;} public void setAiDecision(ClaimDecision value){this.aiDecision=value;}
    public String getAiReasoning(){return aiReasoning;} public void setAiReasoning(String value){this.aiReasoning=value;}
    public int getFailedAttempts(){return failedAttempts;} public void setFailedAttempts(int value){this.failedAttempts=value;}
    @JsonIgnore public String getHandoverOtpHash(){return handoverOtpHash;} public void setHandoverOtpHash(String value){this.handoverOtpHash=value;}
    public Instant getOtpExpiresAt(){return otpExpiresAt;} public void setOtpExpiresAt(Instant value){this.otpExpiresAt=value;}
    public ClaimStatus getStatus(){return status;} public void setStatus(ClaimStatus value){this.status=value;}
    public User getReviewedBy(){return reviewedBy;} public void setReviewedBy(User value){this.reviewedBy=value;}
    public Instant getCreatedAt(){return createdAt;} public Instant getUpdatedAt(){return updatedAt;}
    @PreUpdate void touch(){updatedAt=Instant.now();}
}
