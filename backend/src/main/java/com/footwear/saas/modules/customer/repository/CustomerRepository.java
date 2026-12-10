package com.footwear.saas.modules.customer.repository;

import com.footwear.saas.modules.customer.entity.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByTenantIdAndPhone(String tenantId, String phone);

    Optional<Customer> findByIdAndTenantId(Long id, String tenantId);

    List<Customer> findByTenantIdAndIsActiveTrueOrderByNameAsc(String tenantId);

    List<Customer> findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(String tenantId, BigDecimal minBalance);

    List<Customer> findByTenantIdAndCurrentBalanceLessThanOrderByCurrentBalanceAsc(String tenantId, BigDecimal maxBalance);

    @Query("SELECT c FROM Customer c WHERE c.tenantId = :tenantId AND " +
           "(LOWER(c.name) LIKE LOWER(CONCAT('%', :query, '%')) OR c.phone LIKE CONCAT('%', :query, '%')) " +
           "ORDER BY c.name ASC")
    Page<Customer> searchCustomers(@Param("tenantId") String tenantId, @Param("query") String query, Pageable pageable);

    @Query("SELECT COUNT(c) FROM Customer c WHERE c.tenantId = :tenantId AND c.currentBalance > 0")
    long countCustomersWithOutstandingBalance(@Param("tenantId") String tenantId);

    @Query("SELECT COALESCE(SUM(c.currentBalance), 0) FROM Customer c WHERE c.tenantId = :tenantId AND c.currentBalance > 0")
    BigDecimal getTotalOutstandingBalance(@Param("tenantId") String tenantId);

    @Query("SELECT COALESCE(SUM(c.creditLimit), 0) FROM Customer c WHERE c.tenantId = :tenantId AND c.currentBalance > 0")
    BigDecimal getTotalCreditLimitForDebtors(@Param("tenantId") String tenantId);
}

