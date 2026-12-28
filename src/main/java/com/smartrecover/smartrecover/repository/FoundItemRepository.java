package com.smartrecover.smartrecover.repository;

import com.smartrecover.smartrecover.entity.FoundItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FoundItemRepository extends JpaRepository<FoundItem, Long> {

    List<FoundItem> findAllByOrderByCreatedAtDesc();

    List<FoundItem> findByReportedByIdOrderByCreatedAtDesc(Long userId);

    long countByStatus(String status);

    long countByReportedById(Long userId);

    long countByImageUrlIsNotNull();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT f FROM FoundItem f WHERE f.id = :id")
    Optional<FoundItem> findByIdForUpdate(@Param("id") Long id);
}
