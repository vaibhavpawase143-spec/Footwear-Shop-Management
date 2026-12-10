package com.footwear.saas.modules.pos.repository;

import com.footwear.saas.modules.pos.entity.SaleSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SaleSequenceRepository extends JpaRepository<SaleSequence, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM SaleSequence s WHERE s.tenantId = :tenantId")
    Optional<SaleSequence> findByTenantIdWithLock(@Param("tenantId") String tenantId);

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = "INSERT INTO sale_sequences (tenant_id, last_number, prefix) VALUES (:tenantId, 0, 'INV') ON CONFLICT (tenant_id) DO NOTHING", nativeQuery = true)
    void insertSequenceIfNotExists(@Param("tenantId") String tenantId);
}

