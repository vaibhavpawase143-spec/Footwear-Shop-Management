package com.footwear.saas.modules.customer.repository;

import com.footwear.saas.modules.customer.entity.CustomerLedgerEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CustomerLedgerEntryRepository extends JpaRepository<CustomerLedgerEntry, Long> {

    List<CustomerLedgerEntry> findByTenantIdAndCustomerIdOrderByCreatedAtDesc(String tenantId, Long customerId);

    List<CustomerLedgerEntry> findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(String tenantId, Long customerId);

    default List<CustomerLedgerEntry> findByTenantIdAndCustomerIdOrderByCreatedAtAsc(String tenantId, Long customerId) {
        return findByTenantIdAndCustomerIdOrderByCreatedAtAscIdAsc(tenantId, customerId);
    }

    Page<CustomerLedgerEntry> findByTenantIdAndCustomerIdOrderByCreatedAtDesc(String tenantId, Long customerId, Pageable pageable);

    List<CustomerLedgerEntry> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    List<CustomerLedgerEntry> findByTenantIdAndCustomerIdInOrderByCustomerIdAscCreatedAtAscIdAsc(
            String tenantId,
            java.util.Collection<Long> customerIds
    );
}

