import { describe, it, expect } from 'vitest';
import { render, screen } from '@testing-library/react';
import { Button } from '@/components/ui/button';
import { Badge } from '@/components/ui/badge';
import { Card, CardHeader, CardTitle, CardContent } from '@/components/ui/card';

describe('UI Primitives Test Suite', () => {
  it('renders Button with text and handles variant classes', () => {
    render(<Button variant="destructive">Delete Item</Button>);
    const button = screen.getByRole('button', { name: /delete item/i });
    expect(button).toBeInTheDocument();
    expect(button.className).toContain('bg-red-600');
  });

  it('renders Badge with default and custom variants', () => {
    render(<Badge variant="secondary">Active Plan</Badge>);
    const badge = screen.getByText(/active plan/i);
    expect(badge).toBeInTheDocument();
  });

  it('renders Card with Header, Title, and Content', () => {
    render(
      <Card>
        <CardHeader>
          <CardTitle>Daily Footwear Sales</CardTitle>
        </CardHeader>
        <CardContent>
          <p>Total Revenue: ₹45,000</p>
        </CardContent>
      </Card>
    );

    expect(screen.getByText(/daily footwear sales/i)).toBeInTheDocument();
    expect(screen.getByText(/total revenue: ₹45,000/i)).toBeInTheDocument();
  });
});

