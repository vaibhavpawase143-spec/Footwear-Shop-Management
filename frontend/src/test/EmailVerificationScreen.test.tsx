import { describe, it, expect, vi, beforeEach } from 'vitest'
import { render, screen, fireEvent, waitFor } from '@testing-library/react'
import { EmailVerificationScreen } from '@/components/EmailVerificationScreen'
import * as authApi from '@/api/auth'
import type { UserSummaryDto } from '@/types'

vi.mock('@/api/auth', () => ({
  verifyEmail: vi.fn(),
  resendVerification: vi.fn(),
  getCurrentUser: vi.fn(),
  logout: vi.fn(),
}))

describe('EmailVerificationScreen Component Test Suite', () => {
  const mockUser: UserSummaryDto = {
    id: 42,
    username: 'store_owner',
    email: 'owner@footwearstore.com',
    tenantId: 'qa-alpha-store',
    roles: ['ROLE_SHOP_OWNER'],
    isActive: true,
    emailVerified: false,
  }

  const mockOnSuccess = vi.fn()
  const mockOnLogout = vi.fn()

  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('renders initial verification screen with masked/unverified alert, user email, and tenant ID', () => {
    render(
      <EmailVerificationScreen
        user={mockUser}
        onVerificationSuccess={mockOnSuccess}
        onLogout={mockOnLogout}
      />
    )

    expect(screen.getByText(/Verify Your Email Address/i)).toBeInTheDocument()
    expect(screen.getByText('owner@footwearstore.com')).toBeInTheDocument()
    expect(screen.getByText('qa-alpha-store')).toBeInTheDocument()
    expect(screen.getByText(/Action Required: Email Verification/i)).toBeInTheDocument()
    expect(screen.getByPlaceholderText(/Paste the verification token here/i)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /Submit Verification Token/i })).toBeDisabled()
  })

  it('submits valid token and triggers onVerificationSuccess redirect', async () => {
    vi.mocked(authApi.verifyEmail).mockResolvedValue('Email has been successfully verified.')
    const updatedUser: UserSummaryDto = { ...mockUser, emailVerified: true }
    vi.mocked(authApi.getCurrentUser).mockResolvedValue(updatedUser)

    render(
      <EmailVerificationScreen
        user={mockUser}
        onVerificationSuccess={mockOnSuccess}
        onLogout={mockOnLogout}
      />
    )

    const input = screen.getByPlaceholderText(/Paste the verification token here/i)
    fireEvent.change(input, { target: { value: 'valid-test-token-12345' } })

    const submitBtn = screen.getByRole('button', { name: /Submit Verification Token/i })
    expect(submitBtn).not.toBeDisabled()
    fireEvent.click(submitBtn)

    await waitFor(() => {
      expect(authApi.verifyEmail).toHaveBeenCalledWith('valid-test-token-12345')
      expect(screen.getByText(/Email has been successfully verified/i)).toBeInTheDocument()
    })

    await waitFor(
      () => {
        expect(mockOnSuccess).toHaveBeenCalledWith(updatedUser)
      },
      { timeout: 2500 }
    )
  })

  it('displays API error alert when verification token is invalid or expired', async () => {
    vi.mocked(authApi.verifyEmail).mockRejectedValue(new Error('Invalid or expired verification token.'))

    render(
      <EmailVerificationScreen
        user={mockUser}
        onVerificationSuccess={mockOnSuccess}
        onLogout={mockOnLogout}
      />
    )

    const input = screen.getByPlaceholderText(/Paste the verification token here/i)
    fireEvent.change(input, { target: { value: 'bad-token' } })

    const submitBtn = screen.getByRole('button', { name: /Submit Verification Token/i })
    fireEvent.click(submitBtn)

    await waitFor(() => {
      expect(screen.getByText(/Invalid or expired verification token/i)).toBeInTheDocument()
      expect(mockOnSuccess).not.toHaveBeenCalled()
    })
  })

  it('handles resend verification and activates 60-second cooldown timer', async () => {
    vi.mocked(authApi.resendVerification).mockResolvedValue('If the email is registered and unverified, a verification email has been sent.')

    render(
      <EmailVerificationScreen
        user={mockUser}
        onVerificationSuccess={mockOnSuccess}
        onLogout={mockOnLogout}
      />
    )

    const resendBtn = screen.getByRole('button', { name: /Resend Email/i })
    expect(resendBtn).not.toBeDisabled()

    fireEvent.click(resendBtn)

    await waitFor(() => {
      expect(authApi.resendVerification).toHaveBeenCalledWith('owner@footwearstore.com', 'qa-alpha-store')
      expect(screen.getByText(/verification email has been sent/i)).toBeInTheDocument()
    })

    // Cooldown activated: button disabled and shows countdown
    await waitFor(() => {
      const cooldownBtn = screen.getByRole('button', { name: /Resend in \d+s/i })
      expect(cooldownBtn).toBeDisabled()
    })
  })

  it('handles status check button when email is already verified vs still unverified', async () => {
    // 1. First check: still unverified
    vi.mocked(authApi.getCurrentUser).mockResolvedValueOnce({ ...mockUser, emailVerified: false })

    render(
      <EmailVerificationScreen
        user={mockUser}
        onVerificationSuccess={mockOnSuccess}
        onLogout={mockOnLogout}
      />
    )

    const checkBtn = screen.getByRole('button', { name: /Check Status/i })
    fireEvent.click(checkBtn)

    await waitFor(() => {
      expect(screen.getByText(/Email address is still not verified/i)).toBeInTheDocument()
      expect(mockOnSuccess).not.toHaveBeenCalled()
    })

    // 2. Second check: now verified in DB
    const verifiedUser = { ...mockUser, emailVerified: true }
    vi.mocked(authApi.getCurrentUser).mockResolvedValueOnce(verifiedUser)

    fireEvent.click(checkBtn)

    await waitFor(() => {
      expect(screen.getByText(/Email is verified! Redirecting to dashboard/i)).toBeInTheDocument()
    })

    await waitFor(
      () => {
        expect(mockOnSuccess).toHaveBeenCalledWith(verifiedUser)
      },
      { timeout: 2000 }
    )
  })

  it('handles sign out button click', async () => {
    vi.mocked(authApi.logout).mockResolvedValue()

    render(
      <EmailVerificationScreen
        user={mockUser}
        onVerificationSuccess={mockOnSuccess}
        onLogout={mockOnLogout}
      />
    )

    const logoutBtn = screen.getByRole('button', { name: /Sign Out/i })
    fireEvent.click(logoutBtn)

    await waitFor(() => {
      expect(authApi.logout).toHaveBeenCalled()
      expect(mockOnLogout).toHaveBeenCalled()
    })
  })
})

