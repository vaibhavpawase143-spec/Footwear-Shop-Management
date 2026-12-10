package com.footwear.saas.modules.customer.service;

import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.modules.customer.dto.*;
import com.footwear.saas.modules.customer.entity.Customer;
import com.footwear.saas.modules.customer.entity.CustomerLedgerEntry;
import com.footwear.saas.modules.customer.entity.CustomerPayment;
import com.footwear.saas.modules.customer.entity.CustomerPaymentSequence;
import com.footwear.saas.modules.customer.repository.CustomerLedgerEntryRepository;
import com.footwear.saas.modules.customer.repository.CustomerPaymentRepository;
import com.footwear.saas.modules.customer.repository.CustomerPaymentSequenceRepository;
import com.footwear.saas.modules.customer.repository.CustomerRepository;
import com.footwear.saas.modules.pos.entity.Sale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

@Service
public class CustomerLedgerService {

    private static final Logger log = LoggerFactory.getLogger(CustomerLedgerService.class);

    private final CustomerRepository customerRepository;
    private final CustomerLedgerEntryRepository ledgerEntryRepository;
    private final CustomerPaymentRepository customerPaymentRepository;
    private final CustomerPaymentSequenceRepository sequenceRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.footwear.saas.modules.reports.cache.ReportCacheInvalidator reportCacheInvalidator;

    public CustomerLedgerService(
            CustomerRepository customerRepository,
            CustomerLedgerEntryRepository ledgerEntryRepository,
            CustomerPaymentRepository customerPaymentRepository,
            CustomerPaymentSequenceRepository sequenceRepository
    ) {
        this.customerRepository = customerRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.customerPaymentRepository = customerPaymentRepository;
        this.sequenceRepository = sequenceRepository;
    }

    @Transactional
    public CustomerDto createCustomer(String tenantId, CreateCustomerRequest request) {
        String cleanPhone = request.getPhone().replaceAll("\\s+", "");
        Optional<Customer> existing = customerRepository.findByTenantIdAndPhone(tenantId, cleanPhone);
        if (existing.isPresent()) {
            throw new IllegalArgumentException("Customer with phone number '" + cleanPhone + "' already exists");
        }

        Customer customer = Customer.builder()
                .tenantId(tenantId)
                .name(request.getName().trim())
                .phone(cleanPhone)
                .email(request.getEmail() != null ? request.getEmail().trim() : null)
                .address(request.getAddress())
                .city(request.getCity())
                .creditLimit(request.getCreditLimit() != null ? request.getCreditLimit() : BigDecimal.ZERO)
                .currentBalance(BigDecimal.ZERO)
                .isActive(true)
                .build();

        customer = customerRepository.save(customer);
        log.info("Created customer '{}' (phone: {}) for tenant '{}'", customer.getName(), customer.getPhone(), tenantId);
        return mapToDto(customer);
    }

    @Transactional
    public Customer getOrCreateCustomer(String tenantId, String name, String phone) {
        if (phone == null || phone.isBlank()) {
            throw new IllegalArgumentException("Customer phone number is required for credit / ledger tracking");
        }
        String cleanPhone = phone.replaceAll("\\s+", "").trim();
        return customerRepository.findByTenantIdAndPhone(tenantId, cleanPhone).orElseGet(() -> {
            String customerName = (name != null && !name.isBlank()) ? name.trim() : "Customer-" + cleanPhone;
            Customer newCustomer = Customer.builder()
                    .tenantId(tenantId)
                    .name(customerName)
                    .phone(cleanPhone)
                    .currentBalance(BigDecimal.ZERO)
                    .creditLimit(BigDecimal.ZERO)
                    .isActive(true)
                    .build();
            return customerRepository.save(newCustomer);
        });
    }

    @Transactional
    public CustomerLedgerEntry recordCreditSale(String tenantId, Customer customer, Sale sale, BigDecimal creditAmount, String createdBy) {
        if (creditAmount == null || creditAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }

        BigDecimal balanceBefore = customer.getCurrentBalance() != null ? customer.getCurrentBalance() : BigDecimal.ZERO;
        BigDecimal balanceAfter = balanceBefore.add(creditAmount);

        // Check credit limit if configured (> 0)
        if (customer.getCreditLimit() != null && customer.getCreditLimit().compareTo(BigDecimal.ZERO) > 0) {
            if (balanceAfter.compareTo(customer.getCreditLimit()) > 0) {
                log.warn("Customer {} exceeded credit limit {} with new balance {}", customer.getName(), customer.getCreditLimit(), balanceAfter);
            }
        }

        customer.setCurrentBalance(balanceAfter);
        customerRepository.save(customer);

        CustomerLedgerEntry entry = CustomerLedgerEntry.builder()
                .tenantId(tenantId)
                .customer(customer)
                .sale(sale)
                .entryType("DEBIT") // Customer owes money
                .amount(creditAmount)
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .paymentMethod("CREDIT_SALE")
                .referenceNumber(sale.getSaleNumber())
                .notes("Credit purchase on invoice " + sale.getSaleNumber())
                .createdBy(createdBy)
                .build();

        entry = ledgerEntryRepository.save(entry);
        log.info("Recorded credit sale DEBIT of {} for customer {} on invoice {}. New balance: {}",
                creditAmount, customer.getName(), sale.getSaleNumber(), balanceAfter);
        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    tenantId,
                    com.footwear.saas.modules.reports.cache.CacheDomain.LEDGER,
                    com.footwear.saas.modules.reports.cache.CacheDomain.SCORE
            );
        }
        return entry;
    }

    @Transactional
    public CustomerPaymentReceiptDto collectPayment(String tenantId, String receivedBy, CollectPaymentRequest request) {
        String method = request.getPaymentMethod().toUpperCase().trim();
        if (!method.equals("CASH") && !method.equals("UPI")) {
            throw new IllegalArgumentException("Unsupported payment method '" + method + "'. Only CASH and UPI are allowed.");
        }

        Customer customer = customerRepository.findByIdAndTenantId(request.getCustomerId(), tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found with id: " + request.getCustomerId()));

        // Generate next receipt number
        CustomerPaymentSequence seq = sequenceRepository.findByTenantIdWithLock(tenantId).orElseGet(() -> {
            CustomerPaymentSequence newSeq = CustomerPaymentSequence.builder()
                    .tenantId(tenantId)
                    .lastNumber(0L)
                    .prefix("RCT")
                    .build();
            return sequenceRepository.saveAndFlush(newSeq);
        });

        long nextSeq = seq.getLastNumber() + 1;
        seq.setLastNumber(nextSeq);
        sequenceRepository.save(seq);

        int currentYear = LocalDate.now(ZoneOffset.UTC).getYear();
        String receiptNumber = String.format("%s-%d-%05d", seq.getPrefix(), currentYear, nextSeq);

        BigDecimal balanceBefore = customer.getCurrentBalance() != null ? customer.getCurrentBalance() : BigDecimal.ZERO;
        BigDecimal balanceAfter = balanceBefore.subtract(request.getAmount());
        customer.setCurrentBalance(balanceAfter);
        customerRepository.save(customer);

        CustomerPayment payment = CustomerPayment.builder()
                .tenantId(tenantId)
                .receiptNumber(receiptNumber)
                .customer(customer)
                .amount(request.getAmount())
                .paymentMethod(method)
                .transactionReference(request.getTransactionReference())
                .notes(request.getNotes())
                .receivedBy(receivedBy)
                .build();
        payment = customerPaymentRepository.save(payment);

        CustomerLedgerEntry ledgerEntry = CustomerLedgerEntry.builder()
                .tenantId(tenantId)
                .customer(customer)
                .entryType("CREDIT") // Payment received
                .amount(request.getAmount())
                .balanceBefore(balanceBefore)
                .balanceAfter(balanceAfter)
                .paymentMethod(method)
                .referenceNumber(receiptNumber)
                .notes(request.getNotes() != null && !request.getNotes().isBlank()
                        ? request.getNotes() : "Payment collected via " + method)
                .createdBy(receivedBy)
                .build();
        ledgerEntryRepository.save(ledgerEntry);

        log.info("Collected payment {} from customer {} via {}. Receipt: {}. Remaining balance: {}",
                request.getAmount(), customer.getName(), method, receiptNumber, balanceAfter);

        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    tenantId,
                    com.footwear.saas.modules.reports.cache.CacheDomain.LEDGER,
                    com.footwear.saas.modules.reports.cache.CacheDomain.SCORE
            );
        }

        return CustomerPaymentReceiptDto.builder()
                .receiptNumber(receiptNumber)
                .customerId(customer.getId())
                .customerName(customer.getName())
                .customerPhone(customer.getPhone())
                .amount(request.getAmount())
                .paymentMethod(method)
                .transactionReference(request.getTransactionReference())
                .previousBalance(balanceBefore)
                .remainingBalance(balanceAfter)
                .notes(request.getNotes())
                .receivedBy(receivedBy)
                .createdAt(payment.getCreatedAt())
                .build();
    }

    @Transactional(readOnly = true)
    public Page<CustomerDto> searchCustomers(String tenantId, String query, Pageable pageable) {
        if (query == null || query.isBlank()) {
            return customerRepository.findAll(pageable).map(this::mapToDto);
        }
        return customerRepository.searchCustomers(tenantId, query.trim(), pageable).map(this::mapToDto);
    }

    @Transactional(readOnly = true)
    public CustomerDto getCustomerById(String tenantId, Long customerId) {
        Customer customer = customerRepository.findByIdAndTenantId(customerId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));
        return mapToDto(customer);
    }

    @Transactional(readOnly = true)
    public Page<CustomerLedgerEntryDto> getCustomerLedger(String tenantId, Long customerId, Pageable pageable) {
        // Verify customer exists in tenant
        customerRepository.findByIdAndTenantId(customerId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found: " + customerId));

        return ledgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtDesc(tenantId, customerId, pageable)
                .map(this::mapToLedgerDto);
    }

    @Transactional(readOnly = true)
    public CustomerOutstandingSummaryDto getOutstandingSummary(String tenantId) {
        long totalCustomers = customerRepository.count();
        long withDue = customerRepository.countCustomersWithOutstandingBalance(tenantId);
        BigDecimal totalDue = customerRepository.getTotalOutstandingBalance(tenantId);

        List<CustomerDto> topDebtors = customerRepository
                .findByTenantIdAndCurrentBalanceGreaterThanOrderByCurrentBalanceDesc(tenantId, BigDecimal.ZERO)
                .stream()
                .limit(10)
                .map(this::mapToDto)
                .toList();

        return CustomerOutstandingSummaryDto.builder()
                .totalCustomers(totalCustomers)
                .customersWithOutstanding(withDue)
                .totalOutstandingBalance(totalDue != null ? totalDue : BigDecimal.ZERO)
                .topDebtors(topDebtors)
                .build();
    }

    private CustomerDto mapToDto(Customer c) {
        return CustomerDto.builder()
                .id(c.getId())
                .name(c.getName())
                .phone(c.getPhone())
                .email(c.getEmail())
                .address(c.getAddress())
                .city(c.getCity())
                .creditLimit(c.getCreditLimit())
                .currentBalance(c.getCurrentBalance())
                .isActive(c.getIsActive())
                .createdAt(c.getCreatedAt())
                .build();
    }

    private CustomerLedgerEntryDto mapToLedgerDto(CustomerLedgerEntry e) {
        return CustomerLedgerEntryDto.builder()
                .id(e.getId())
                .customerId(e.getCustomer().getId())
                .customerName(e.getCustomer().getName())
                .saleId(e.getSale() != null ? e.getSale().getId() : null)
                .saleNumber(e.getSale() != null ? e.getSale().getSaleNumber() : null)
                .entryType(e.getEntryType())
                .amount(e.getAmount())
                .balanceBefore(e.getBalanceBefore())
                .balanceAfter(e.getBalanceAfter())
                .paymentMethod(e.getPaymentMethod())
                .referenceNumber(e.getReferenceNumber())
                .notes(e.getNotes())
                .createdBy(e.getCreatedBy())
                .createdAt(e.getCreatedAt())
                .build();
    }
}

