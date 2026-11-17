package com.footwear.saas.modules.gst.repository;

import com.footwear.saas.modules.gst.entity.GstRate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface GstRateRepository extends JpaRepository<GstRate, Long> {
    @Query("SELECT r FROM GstRate r WHERE (r.tenantId IS NULL OR r.tenantId = :tenantId) AND r.isActive = TRUE ORDER BY r.ratePercentage ASC")
    List<GstRate> findActiveRatesForTenant(@Param("tenantId") String tenantId);

    Optional<GstRate> findByRatePercentageAndTenantId(BigDecimal ratePercentage, String tenantId);
    Optional<GstRate> findByRatePercentageAndTenantIdIsNull(BigDecimal ratePercentage);
}
