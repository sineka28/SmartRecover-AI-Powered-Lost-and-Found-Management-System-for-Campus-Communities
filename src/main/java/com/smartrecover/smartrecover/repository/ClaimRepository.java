package com.smartrecover.smartrecover.repository;

import com.smartrecover.smartrecover.entity.Claim;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface ClaimRepository extends JpaRepository<Claim, Long> {

    List<Claim> findAllByOrderByCreatedAtDesc();

    List<Claim> findByClaimantIdOrderByCreatedAtDesc(Long claimantId);

    boolean existsByClaimantIdAndFoundItemId(Long claimantId, Long foundItemId);

    boolean existsByClaimantIdAndFoundItemIdAndStatusIn(Long claimantId, Long foundItemId, Collection<String> statuses);

    boolean existsByFoundItemIdAndStatus(Long foundItemId, String status);

    boolean existsByFoundItemIdAndStatusAndIdNot(Long foundItemId, String status, Long id);

    List<Claim> findByFoundItemIdAndStatusAndIdNot(Long foundItemId, String status, Long id);

    long countByStatus(String status);

    long countByClaimantId(Long claimantId);
}
