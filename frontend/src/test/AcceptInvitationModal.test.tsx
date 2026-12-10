import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, fireEvent, waitFor } from '@testing-library/react'
import { AcceptInvitationModal } from '@/components/AcceptInvitationModal'
import * as authApi from '@/api/auth'
import type { AuthResponse } from '@/types'

vi.mock('@/api/auth', () => ({
  acceptStaffInvitation: vi.fn(),
}))

describe('AcceptInvitationModal Component Test Suite', () => {
  const mockOnSuccess = vi.fn()
  const mockOnCancel = vi.fn()

  const mockAuthResponse: AuthResponse = {
    accessToken: 'mock-access-token-xyz',
    refreshToken: 'mock-refresh-token-xyz',
    tokenType: 'Bearer',
    expiresInMs: 900000,
    user: {
      id: 55,
      tenantId: 'tenant-demo',
      username: 'john_sales',
      email: 'john@demo.com',
      firstName: 'John',
      lastName: 'Doe',
      isActive: true,
      emailVerified: true,
      roles: ['ROLE_STAFF'],
    },
  }

  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('renders modal with initial token and shows password requirement checklist', () => {
    render(
      <AcceptInvitationModal
        initialToken="test-token-12345"
        onSuccess={mockOnSuccess}
        onCancel={mockOnCancel}
      />
    )

    expect(screen.getByText(/Accept Staff Invitation/i)).toBeInTheDocument()
    expect(screen.getByDisplayValue('test-token-12345')).toBeInTheDocument()
    expect(screen.getByText(/8\+ Characters/i)).toBeInTheDocument()
    expect(screen.getByText(/Uppercase Letter/i)).toBeInTheDocument()
    expect(screen.getByText(/Passwords Match/i)).toBeInTheDocument()

    // Submit button should be disabled because password is not filled
    const submitBtn = screen.getByRole('button', { name: /Complete Registration/i })
    expect(submitBtn).toBeDisabled()
  })

  it('enables submit button only when password satisfies all complexity rules and matches confirmPassword', () => {
    render(
      <AcceptInvitationModal
        initialToken="test-token-12345"
        onSuccess={mockOnSuccess}
        onCancel={mockOnCancel}
      />
    )

    const usernameInput = screen.getByPlaceholderText(/e\.g\. john_staff/i)
    const passwordInputs = screen.getAllByPlaceholderText('••••••••')
    const passwordInput = passwordInputs[0]
    const confirmInput = passwordInputs[1]
    const submitBtn = screen.getByRole('button', { name: /Complete Registration/i })

    fireEvent.change(usernameInput, { target: { value: 'john_sales' } })
    fireEvent.change(passwordInput, { target: { value: 'Weak' } })
    fireEvent.change(confirmInput, { target: { value: 'Weak' } })
    expect(submitBtn).toBeDisabled()

    // Valid password
    fireEvent.change(passwordInput, { target: { value: 'SecurePass123!' } })
    fireEvent.change(confirmInput, { target: { value: 'SecurePass123!' } })
    expect(submitBtn).not.toBeDisabled()
  })

  it('submits valid form and triggers onSuccess with AuthResponse', async () => {
    vi.mocked(authApi.acceptStaffInvitation).mockResolvedValue(mockAuthResponse)

    render(
      <AcceptInvitationModal
        initialToken="valid-token-xyz"
        onSuccess={mockOnSuccess}
        onCancel={mockOnCancel}
      />
    )

    fireEvent.change(screen.getByPlaceholderText(/e\.g\. john_staff/i), { target: { value: 'john_sales' } })
    fireEvent.change(screen.getByPlaceholderText('John'), { target: { value: 'John' } })
    fireEvent.change(screen.getByPlaceholderText('Doe'), { target: { value: 'Doe' } })

    const passwordInputs = screen.getAllByPlaceholderText('••••••••')
    fireEvent.change(passwordInputs[0], { target: { value: 'ValidPass123!' } })
    fireEvent.change(passwordInputs[1], { target: { value: 'ValidPass123!' } })

    const submitBtn = screen.getByRole('button', { name: /Complete Registration/i })
    expect(submitBtn).not.toBeDisabled()
    fireEvent.click(submitBtn)

    await waitFor(() => {
      expect(authApi.acceptStaffInvitation).toHaveBeenCalledWith({
        token: 'valid-token-xyz',
        username: 'john_sales',
        password: 'ValidPass123!',
        firstName: 'John',
        lastName: 'Doe',
      })
      expect(mockOnSuccess).toHaveBeenCalledWith(mockAuthResponse)
    })
  })

  it('displays API error alert when acceptance fails', async () => {
    vi.mocked(authApi.acceptStaffInvitation).mockRejectedValue({
      response: { data: { message: 'Invitation has expired. Please request a new invitation.' } }
    })

    render(
      <AcceptInvitationModal
        initialToken="expired-token-xyz"
        onSuccess={mockOnSuccess}
        onCancel={mockOnCancel}
      />
    )

    fireEvent.change(screen.getByPlaceholderText(/e\.g\. john_staff/i), { target: { value: 'john_sales' } })
    const passwordInputs = screen.getAllByPlaceholderText('••••••••')
    fireEvent.change(passwordInputs[0], { target: { value: 'ValidPass123!' } })
    fireEvent.change(passwordInputs[1], { target: { value: 'ValidPass123!' } })

    fireEvent.click(screen.getByRole('button', { name: /Complete Registration/i }))

    await waitFor(() => {
      expect(screen.getByText(/Invitation has expired\. Please request a new invitation\./i)).toBeInTheDocument()
      expect(mockOnSuccess).not.toHaveBeenCalled()
    })
  })

  it('triggers onCancel when close button or cancel button clicked', () => {
    render(
      <AcceptInvitationModal
        initialToken=""
        onSuccess={mockOnSuccess}
        onCancel={mockOnCancel}
      />
    )

    const cancelBtn = screen.getByRole('button', { name: /Cancel/i })
    fireEvent.click(cancelBtn)
    expect(mockOnCancel).toHaveBeenCalledTimes(1)
  })
})
