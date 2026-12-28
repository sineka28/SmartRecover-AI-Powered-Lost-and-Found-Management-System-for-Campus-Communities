package com.smartrecover.smartrecover.repository;

import com.smartrecover.smartrecover.entity.Match;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MatchRepository extends JpaRepository<Match, Long> {

    List<Match> findAllByOrderByMatchPercentageDesc();

    @Query("SELECT m FROM Match m WHERE m.lostItem.reportedBy.id = :userId OR m.foundItem.reportedBy.id = :userId ORDER BY m.matchPercentage DESC")
    List<Match> findByParticipantUserIdOrderByMatchPercentageDesc(@Param("userId") Long userId);

    List<Match> findByFoundItem_Id(Long foundItemId);

    boolean existsByLostItem_IdAndFoundItem_Id(Long lostItemId, Long foundItemId);

    long countByStatus(String status);

    @Query("SELECT AVG(m.matchPercentage) FROM Match m")
    Double findAverageMatchPercentage();
}
