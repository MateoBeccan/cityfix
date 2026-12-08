package com.backend.cityfix.repository;

import com.backend.cityfix.model.Claim;
import com.backend.cityfix.model.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface CommentRepository extends JpaRepository<Comment, Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "usuario")
    List<Comment> findByReclamoOrderByCreatedAtDescIdDesc(Claim reclamo, org.springframework.data.domain.Pageable pageable);
    @Query("SELECT COUNT(c) FROM Comment c WHERE c.reclamo = :reclamo")
    long countByReclamo(@Param("reclamo") Claim reclamo);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("DELETE FROM Comment e WHERE e.reclamo.id = :claimId")
    void deleteForClaim(Long claimId);
    @org.springframework.data.jpa.repository.Query("SELECT c.reclamo.id AS claimId, count(c) AS total FROM Comment c WHERE c.reclamo.id IN :ids GROUP BY c.reclamo.id")
    List<ClaimCount> countsForClaims(List<Long> ids);
}
