import { useState, useEffect } from 'react'
import { Mail, CheckCircle2, AlertCircle, RefreshCw, LogOut, Send, ArrowRight } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { verifyEmail, resendVerification, getCurrentUser, logout, devContinueEmailVerification } from '@/api/auth'
import { fetchHealthStatus } from '@/api/health'
import { extractApiErrorMessage, isBackendUnreachableError } from '@/api/client'
import type { UserSummaryDto } from '@/types'

interface EmailVerificationScreenProps {
  user: UserSummaryDto
  onVerificationSuccess: (updatedUser: UserSummaryDto) => void
  onLogout: () => void
}

export function EmailVerificationScreen({
  user,
  onVerificationSuccess,
  onLogout
}: EmailVerificationScreenProps) {
  const [token, setToken] = useState<string>('')
  const [loading, setLoading] = useState<boolean>(false)
  const [resending, setResending] = useState<boolean>(false)
  const [checking, setChecking] = useState<boolean>(false)
  const [skipping, setSkipping] = useState<boolean>(false)
  const [canSkipVerification, setCanSkipVerification] = useState<boolean>(false)
  const [mailModeHint, setMailModeHint] = useState<string | null>(null)
  const [cooldown, setCooldown] = useState<number>(0)
  const [error, setError] = useState<string | null>(null)
  const [success, setSuccess] = useState<string | null>(null)

  useEffect(() => {
    let active = true
    if (typeof fetchHealthStatus === 'function') {
      fetchHealthStatus(user.tenantId)
        .then((health) => {
          if (!active) return
          if (health.mailConfigured === false || (health.profile && health.profile !== 'prod')) {
            setCanSkipVerification(true)
            setMailModeHint(
              health.mailConfigured === false
                ? 'External SMTP mail delivery is not configured on this server. You can continue directly to your shop dashboard.'
                : `Running in ${health.profile} mode without external email delivery.`
            )
          }
        })
        .catch(() => {
          if (!active) return
          setCanSkipVerification(true)
          setMailModeHint('Backend is waking up or temporarily unreachable. You can continue to the dashboard in local/fallback mode.')
        })
    }
    return () => {
      active = false
    }
  }, [user.tenantId])

  useEffect(() => {
    if (cooldown <= 0) return
    const timer = setInterval(() => {
      setCooldown((prev) => (prev > 1 ? prev - 1 : 0))
    }, 1000)
    return () => clearInterval(timer)
  }, [cooldown])

  const handleVerify = async (e: React.FormEvent) => {
    e.preventDefault()
    if (!token.trim()) {
      setError('Please enter the verification token.')
      return
    }

    setLoading(true)
    setError(null)
    setSuccess(null)

    try {
      const msg = await verifyEmail(token.trim())
      setSuccess(msg || 'Email verified successfully!')
      // Fetch updated user
      const updatedUser = await getCurrentUser()
      setTimeout(() => {
        onVerificationSuccess(updatedUser)
      }, 1500)
    } catch (err: unknown) {
      setError(extractApiErrorMessage(err, 'Failed to verify email. The token may be invalid or expired.'))
    } finally {
      setLoading(false)
    }
  }

  const handleResend = async () => {
    if (cooldown > 0) return
    setResending(true)
    setError(null)
    setSuccess(null)

    try {
      const msg = await resendVerification(user.email, user.tenantId)
      setSuccess(msg || 'Verification email resent! Please check your inbox.')
      setCooldown(60)
    } catch (err: unknown) {
      setError(extractApiErrorMessage(err, 'Failed to resend verification email. Please try again later.'))
    } finally {
      setResending(false)
    }
  }

  const handleCheckStatus = async () => {
    setChecking(true)
    setError(null)
    setSuccess(null)

    try {
      const updatedUser = await getCurrentUser()
      if (updatedUser.emailVerified) {
        setSuccess('Email is verified! Redirecting to dashboard...')
        setTimeout(() => {
          onVerificationSuccess(updatedUser)
        }, 1200)
      } else {
        setError('Email address is still not verified. Please submit your verification token or request a new email.')
      }
    } catch {
      setError('Unable to check verification status. Please try again.')
    } finally {
      setChecking(false)
    }
  }

  const handleDevContinue = async () => {
    setSkipping(true)
    setError(null)
    setSuccess(null)
    try {
      if (typeof devContinueEmailVerification === 'function') {
        const updatedUser = await devContinueEmailVerification()
        setSuccess('Email verification bypassed (mail not configured). Redirecting...')
        onVerificationSuccess(updatedUser)
      } else {
        onVerificationSuccess({ ...user, emailVerified: true })
      }
    } catch (err: unknown) {
      if (isBackendUnreachableError(err)) {
        onVerificationSuccess({ ...user, emailVerified: true })
      } else {
        setError(extractApiErrorMessage(err, 'Unable to skip verification right now.'))
      }
    } finally {
      setSkipping(false)
    }
  }

  const handleLogoutClick = async () => {
    try {
      await logout()
    } finally {
      onLogout()
    }
  }

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col justify-center items-center p-4">
      <Card className="w-full max-w-lg shadow-lg border-amber-200">
        <CardHeader className="text-center space-y-2">
          <div className="mx-auto w-14 h-14 bg-amber-100 rounded-full flex items-center justify-center text-amber-600 mb-2">
            <Mail className="w-8 h-8" />
          </div>
          <div className="flex justify-center">
            <Badge variant="outline" className="bg-amber-50 text-amber-700 border-amber-300">
              Action Required: Email Verification
            </Badge>
          </div>
          <CardTitle className="text-2xl font-bold text-slate-800">Verify Your Email Address</CardTitle>
          <CardDescription className="text-slate-600">
            Welcome, <span className="font-semibold text-slate-900">{user.username}</span>! Access to your shop dashboard,
            point-of-sale, inventory, and billing features is restricted until your email address is verified.
          </CardDescription>
        </CardHeader>

        <CardContent className="space-y-6">
          <div className="p-3.5 bg-slate-100 rounded-lg border border-slate-200 text-sm">
            <div className="text-slate-500 font-medium">Registered Email</div>
            <div className="text-slate-800 font-mono font-semibold break-all">{user.email}</div>
            <div className="text-xs text-slate-500 mt-1">Tenant ID: <span className="font-mono">{user.tenantId}</span></div>
          </div>

          {error && (
            <div className="p-3 bg-red-50 border border-red-200 rounded-lg flex items-start gap-2.5 text-sm text-red-700">
              <AlertCircle className="w-4 h-4 text-red-600 mt-0.5 shrink-0" />
              <span>{error}</span>
            </div>
          )}

          {success && (
            <div className="p-3 bg-emerald-50 border border-emerald-200 rounded-lg flex items-start gap-2.5 text-sm text-emerald-800">
              <CheckCircle2 className="w-4 h-4 text-emerald-600 mt-0.5 shrink-0" />
              <span>{success}</span>
            </div>
          )}

          <form onSubmit={handleVerify} className="space-y-4">
            <div className="space-y-1.5">
              <label htmlFor="token-input" className="block text-sm font-medium text-slate-700">
                Verification Token
              </label>
              <input
                id="token-input"
                type="text"
                value={token}
                onChange={(e) => setToken(e.target.value)}
                placeholder="Paste the verification token here"
                className="w-full px-3 py-2 border border-slate-300 rounded-md focus:outline-none focus:ring-2 focus:ring-amber-500 font-mono text-sm"
                disabled={loading}
              />
              <p className="text-xs text-slate-500">
                Check your email inbox or development log for the verification token.
              </p>
            </div>

            <Button
              type="submit"
              disabled={loading || !token.trim()}
              className="w-full bg-amber-600 hover:bg-amber-700 text-white font-medium"
            >
              {loading ? (
                <>
                  <RefreshCw className="w-4 h-4 mr-2 animate-spin" />
                  Verifying...
                </>
              ) : (
                'Submit Verification Token'
              )}
            </Button>
          </form>

          <div className="border-t border-slate-200 pt-4 flex flex-col sm:flex-row gap-3">
            <Button
              type="button"
              variant="outline"
              onClick={handleResend}
              disabled={resending || cooldown > 0}
              className="flex-1 text-slate-700 border-slate-300 hover:bg-slate-50"
            >
              {resending ? (
                <>
                  <RefreshCw className="w-4 h-4 mr-2 animate-spin" />
                  Sending...
                </>
              ) : cooldown > 0 ? (
                <>
                  <Send className="w-4 h-4 mr-2 text-slate-400" />
                  Resend in {cooldown}s
                </>
              ) : (
                <>
                  <Send className="w-4 h-4 mr-2 text-slate-500" />
                  Resend Email
                </>
              )}
            </Button>

            <Button
              type="button"
              variant="outline"
              onClick={handleCheckStatus}
              disabled={checking}
              className="flex-1 text-slate-700 border-slate-300 hover:bg-slate-50"
            >
              {checking ? (
                <>
                  <RefreshCw className="w-4 h-4 mr-2 animate-spin" />
                  Checking...
                </>
              ) : (
                <>
                  <RefreshCw className="w-4 h-4 mr-2 text-slate-500" />
                  Check Status
                </>
              )}
            </Button>
          </div>

          {canSkipVerification && (
            <div className="p-3.5 rounded-xl bg-indigo-50 border border-indigo-200 space-y-2.5">
              <p className="text-xs text-indigo-900 font-medium">
                {mailModeHint || 'Did not receive an email? Skip external email verification in dev/unconfigured-mail mode.'}
              </p>
              <Button
                type="button"
                onClick={handleDevContinue}
                disabled={skipping}
                className="w-full gap-1.5 bg-indigo-600 hover:bg-indigo-700 text-white"
              >
                {skipping ? (
                  <>
                    <RefreshCw className="w-4 h-4 animate-spin" />
                    Continuing...
                  </>
                ) : (
                  <>
                    Continue to Dashboard (Skip Verification)
                    <ArrowRight className="w-4 h-4" />
                  </>
                )}
              </Button>
            </div>
          )}

          <div className="border-t border-slate-200 pt-3 text-center">
            <Button
              type="button"
              variant="ghost"
              onClick={handleLogoutClick}
              className="text-slate-500 hover:text-red-600 hover:bg-red-50 text-sm"
            >
              <LogOut className="w-4 h-4 mr-2" />
              Sign Out
            </Button>
          </div>
        </CardContent>
      </Card>
    </div>
  )
}

