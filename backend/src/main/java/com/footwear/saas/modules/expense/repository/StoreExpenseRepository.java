package com.footwear.saas.modules.expense.repository;

import com.footwear.saas.modules.expense.entity.StoreExpense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface StoreExpenseRepository extends JpaRepository<StoreExpense, Long> {
    List<StoreExpense> findByTenantIdOrderByExpenseDateDescIdDesc(String tenantId);
    List<StoreExpense> findByTenantIdAndLocationIdOrderByExpenseDateDescIdDesc(String tenantId, Long locationId);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM StoreExpense e WHERE e.tenantId = :tenantId " +
            "AND (cast(:startDate as java.time.LocalDate) IS NULL OR e.expenseDate >= :startDate) " +
            "AND (cast(:endDate as java.time.LocalDate) IS NULL OR e.expenseDate <= :endDate)")
    BigDecimal sumExpenses(@Param("tenantId") String tenantId,
                           @Param("startDate") LocalDate startDate,
                           @Param("endDate") LocalDate endDate);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM StoreExpense e WHERE e.tenantId = :tenantId " +
            "AND e.locationId = :locationId " +
            "AND (cast(:startDate as java.time.LocalDate) IS NULL OR e.expenseDate >= :startDate) " +
            "AND (cast(:endDate as java.time.LocalDate) IS NULL OR e.expenseDate <= :endDate)")
    BigDecimal sumExpensesByLocation(@Param("tenantId") String tenantId,
                                     @Param("locationId") Long locationId,
                                     @Param("startDate") LocalDate startDate,
                                     @Param("endDate") LocalDate endDate);

    @Query("SELECT e.category, COALESCE(SUM(e.amount), 0), COUNT(e) FROM StoreExpense e " +
            "WHERE e.tenantId = :tenantId " +
            "AND (cast(:startDate as java.time.LocalDate) IS NULL OR e.expenseDate >= :startDate) " +
            "AND (cast(:endDate as java.time.LocalDate) IS NULL OR e.expenseDate <= :endDate) " +
            "GROUP BY e.category ORDER BY SUM(e.amount) DESC")
    List<Object[]> aggregateExpensesByCategory(@Param("tenantId") String tenantId,
                                               @Param("startDate") LocalDate startDate,
                                               @Param("endDate") LocalDate endDate);

    @Query("SELECT e.category, COALESCE(SUM(e.amount), 0), COUNT(e) FROM StoreExpense e " +
            "WHERE e.tenantId = :tenantId AND e.locationId = :locationId " +
            "AND (cast(:startDate as java.time.LocalDate) IS NULL OR e.expenseDate >= :startDate) " +
            "AND (cast(:endDate as java.time.LocalDate) IS NULL OR e.expenseDate <= :endDate) " +
            "GROUP BY e.category ORDER BY SUM(e.amount) DESC")
    List<Object[]> aggregateExpensesByCategoryAndLocation(@Param("tenantId") String tenantId,
                                                          @Param("locationId") Long locationId,
                                                          @Param("startDate") LocalDate startDate,
                                                          @Param("endDate") LocalDate endDate);

    long countByTenantId(String tenantId);
}
