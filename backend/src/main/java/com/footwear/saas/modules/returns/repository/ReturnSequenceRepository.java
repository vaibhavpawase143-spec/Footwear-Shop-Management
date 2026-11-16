package com.footwear.saas.modules.returns.repository;

import com.footwear.saas.modules.returns.entity.ReturnSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ReturnSequenceRepository extends JpaRepository<ReturnSequence, Long> {

    Optional<ReturnSequence> findByTenantId(String tenantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM ReturnSequence s WHERE s.tenantId = :tenantId")
    Optional<ReturnSequence> findByTenantIdWithLock(@Param("tenantId") String tenantId);
}

