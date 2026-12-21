package com.campusfind.repository;

import com.campusfind.entity.Claim;
import com.campusfind.entity.ClaimStatus;
import com.campusfind.entity.FoundItem;
import com.campusfind.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.List;

public interface ClaimRepository extends JpaRepository<Claim, Long> {
    Optional<Claim> findByFoundItemAndClaimant(FoundItem foundItem, User claimant);
    List<Claim> findByFoundItem(FoundItem foundItem);
    List<Claim> findByClaimantOrderByCreatedAtDesc(User claimant);
    List<Claim> findByStatus(ClaimStatus status);
}
