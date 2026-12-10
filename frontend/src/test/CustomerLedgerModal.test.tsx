import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, fireEvent, waitFor } from '@testing-library/react';
import { CustomerLedgerModal } from '@/components/customer/CustomerLedgerModal';
import axios from 'axios';

vi.mock('axios');
const mockedAxios = vi.mocked(axios, true);

describe('CustomerLedgerModal Component Test Suite', () => {
  const mockTenantId = 'test-shop-123';

  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders nothing when isOpen is false', () => {
    const { container } = render(
      <CustomerLedgerModal isOpen={false} onClose={vi.fn()} tenantId={mockTenantId} />
    );
    expect(container).toBeEmptyDOMElement();
  });

  it('renders Customer Khata modal with summary cards when open', async () => {
    mockedAxios.get.mockImplementation((url: string) => {
      if (url.includes('/summary/outstanding')) {
        return Promise.resolve({
          data: {
            data: {
              totalCustomers: 45,
              customersWithOutstanding: 12,
              totalOutstandingBalance: 34500.0,
              topDebtors: []
            }
          }
        });
      }
      if (url.includes('/api/v1/customers')) {
        return Promise.resolve({
          data: {
            data: {
              content: [
                {
                  id: 1,
                  name: 'Rajesh Sharma',
                  phone: '9876543210',
                  currentBalance: 3500.0,
                  isActive: true
                }
              ]
            }
          }
        });
      }
      return Promise.reject(new Error('Unknown url: ' + url));
    });

    render(<CustomerLedgerModal isOpen={true} onClose={vi.fn()} tenantId={mockTenantId} />);

    expect(screen.getByText(/Customer Khata & Udhari Management/i)).toBeInTheDocument();

    await waitFor(() => {
      expect(screen.getByText('Rajesh Sharma')).toBeInTheDocument();
      expect(screen.getByText('₹3500.00')).toBeInTheDocument();
      expect(screen.getByText('45')).toBeInTheDocument();
      expect(screen.getByText('12')).toBeInTheDocument();
      expect(screen.getByText('₹34500.00')).toBeInTheDocument();
    });
  });

  it('loads and displays passbook transactions when customer is selected', async () => {
    mockedAxios.get.mockImplementation((url: string) => {
      if (url.includes('/summary/outstanding')) {
        return Promise.resolve({ data: { data: { totalCustomers: 1, customersWithOutstanding: 1, totalOutstandingBalance: 2000, topDebtors: [] } } });
      }
      if (url.includes('/ledger')) {
        return Promise.resolve({
          data: {
            data: {
              content: [
                {
                  id: 1,
                  customerId: 101,
                  customerName: 'Amit Patel',
                  entryType: 'DEBIT',
                  amount: 2000.0,
                  balanceBefore: 0.0,
                  balanceAfter: 2000.0,
                  referenceNumber: 'INV-2026-00010',
                  createdAt: new Date().toISOString()
                }
              ]
            }
          }
        });
      }
      if (url.includes('/api/v1/customers')) {
        return Promise.resolve({
          data: {
            data: {
              content: [{ id: 101, name: 'Amit Patel', phone: '9811223344', currentBalance: 2000.0, isActive: true }]
            }
          }
        });
      }
      return Promise.reject(new Error('Not found: ' + url));
    });

    render(<CustomerLedgerModal isOpen={true} onClose={vi.fn()} tenantId={mockTenantId} />);

    await waitFor(() => {
      expect(screen.getByText('Amit Patel')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByText('Amit Patel'));

    await waitFor(() => {
      expect(screen.getByText('INV-2026-00010')).toBeInTheDocument();
      expect(screen.getAllByText(/Credit Sale/i).length).toBeGreaterThanOrEqual(2);
      expect(screen.getByText('Collect Payment')).toBeInTheDocument();
    });
  });
});

