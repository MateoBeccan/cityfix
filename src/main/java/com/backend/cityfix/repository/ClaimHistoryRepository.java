package com.backend.cityfix.repository;

import com.backend.cityfix.model.ClaimHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClaimHistoryRepository extends JpaRepository<ClaimHistory, Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"status", "changedBy"})
    List<ClaimHistory> findByClaimIdOrderByChangedAtDescIdDesc(Long claimId, org.springframework.data.domain.Pageable pageable);
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("DELETE FROM ClaimHistory e WHERE e.claim.id = :claimId")
    void deleteForClaim(Long claimId);
}