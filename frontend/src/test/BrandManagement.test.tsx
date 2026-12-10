import { describe, it, expect, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import { BrandManagement } from '@/components/BrandManagement';
import * as catalogApi from '@/api/catalog';

vi.mock('@/api/catalog', () => ({
  fetchBrands: vi.fn(),
  createBrand: vi.fn(),
  toggleBrandStatus: vi.fn(),
}));

describe('BrandManagement Component Test Suite', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('renders brands loaded from API', async () => {
    vi.mocked(catalogApi.fetchBrands).mockResolvedValue({
      content: [
        { id: 1, name: 'Nike', code: 'NIKE', description: 'Just Do It', isActive: true },
        { id: 2, name: 'Bata', code: 'BATA', description: 'Quality footwear', isActive: true }
      ],
      totalPages: 1,
      totalElements: 2,
      number: 0,
      size: 50,
      first: true,
      last: true
    });

    render(<BrandManagement />);

    expect(screen.getByText(/Footwear Brands/i)).toBeInTheDocument();

    await waitFor(() => {
      expect(screen.getByText('Nike')).toBeInTheDocument();
      expect(screen.getByText('Bata')).toBeInTheDocument();
      expect(screen.getByText(/CODE:\s*NIKE/i)).toBeInTheDocument();
      expect(screen.getByText(/CODE:\s*BATA/i)).toBeInTheDocument();
    });
  });

  it('handles empty brands state', async () => {
    vi.mocked(catalogApi.fetchBrands).mockResolvedValue({
      content: [],
      totalPages: 0,
      totalElements: 0,
      number: 0,
      size: 50,
      first: true,
      last: true
    });

    render(<BrandManagement />);

    await waitFor(() => {
      expect(screen.getByText(/No footwear brands registered yet/i)).toBeInTheDocument();
    });
  });
});

