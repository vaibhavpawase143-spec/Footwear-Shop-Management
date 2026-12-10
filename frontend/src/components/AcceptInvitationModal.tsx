import { useState, useMemo } from 'react'
import { UserCheck, Check, X, ShieldAlert, Loader2, KeyRound } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { acceptStaffInvitation } from '@/api/auth'
import type { AuthResponse } from '@/types'

interface AcceptInvitationModalProps {
  initialToken?: string
  onSuccess: (res: AuthResponse) => void
  onCancel: () => void
}

export function AcceptInvitationModal({ initialToken = '', onSuccess, onCancel }: AcceptInvitationModalProps) {
  const [token, setToken] = useState<string>(initialToken)
  const [username, setUsername] = useState<string>('')
  const [password, setPassword] = useState<string>('')
  const [confirmPassword, setConfirmPassword] = useState<string>('')
  const [firstName, setFirstName] = useState<string>('')
  const [lastName, setLastName] = useState<string>('')

  const [loading, setLoading] = useState<boolean>(false)
  const [error, setError] = useState<string | null>(null)

  const passwordRules = useMemo(() => {
    const pwd = password || ''
    return {
      minLength: pwd.length >= 8,
      hasUpper: /[A-Z]/.test(pwd),
      hasLower: /[a-z]/.test(pwd),
      hasDigit: /[0-9]/.test(pwd),
      hasSpecial: /[!@#$%^&*(),.?":{}|<>]/.test(pwd),
    }
  }, [password])

  const passwordsMatch = password.length > 0 && password === confirmPassword
  const isPasswordValid = Object.values(passwordRules).every(Boolean) && passwordsMatch

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault()
    setError(null)

    if (!token.trim()) {
      setError('Please provide an invitation token')
      return
    }

    if (!username.trim() || username.trim().length < 3) {
      setError('Username must be at least 3 characters')
      return
    }

    if (!isPasswordValid) {
      setError('Please satisfy all password complexity rules and make sure passwords match')
      return
    }

    setLoading(true)
    try {
      const response = await acceptStaffInvitation({
        token: token.trim(),
        username: username.trim(),
        password: password,
        firstName: firstName.trim() || undefined,
        lastName: lastName.trim() || undefined,
      })
      onSuccess(response)
    } catch (err: any) {
      setError(err.response?.data?.message || err.message || 'Failed to accept invitation')
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 backdrop-blur-xs p-4 overflow-y-auto">
      <Card className="max-w-md w-full shadow-2xl border-slate-200 animate-in fade-in zoom-in-95 duration-200">
        <CardHeader className="border-b border-slate-100 pb-4">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <div className="h-9 w-9 rounded-lg bg-indigo-600 text-white flex items-center justify-center shadow-xs">
                <UserCheck className="w-5 h-5" />
              </div>
              <div>
                <CardTitle className="text-base font-bold text-slate-900">Accept Staff Invitation</CardTitle>
                <CardDescription className="text-xs">Complete your store employee account registration</CardDescription>
              </div>
            </div>
            <button
              type="button"
              onClick={onCancel}
              className="text-slate-400 hover:text-slate-600 text-lg leading-none cursor-pointer"
            >
              &times;
            </button>
          </div>
        </CardHeader>

        <CardContent className="pt-4 space-y-4 text-xs">
          {error && (
            <div className="p-3 bg-red-50 border border-red-200 rounded-lg flex items-start gap-2 text-red-700">
              <ShieldAlert className="w-4 h-4 mt-0.5 shrink-0" />
              <div className="text-xs font-medium">{error}</div>
            </div>
          )}

          <form onSubmit={handleSubmit} className="space-y-3">
            <div>
              <label className="block font-semibold text-slate-700 mb-1">Invitation Token *</label>
              <div className="relative">
                <KeyRound className="w-4 h-4 absolute left-2.5 top-2.5 text-slate-400" />
                <input
                  type="text"
                  required
                  value={token}
                  onChange={(e) => setToken(e.target.value)}
                  placeholder="Paste your 64-char invite token"
                  className="w-full h-9 pl-9 pr-3 rounded-lg border border-slate-300 text-xs font-mono focus:ring-2 focus:ring-indigo-500"
                />
              </div>
            </div>

            <div>
              <label className="block font-semibold text-slate-700 mb-1">Desired Username *</label>
              <input
                type="text"
                required
                minLength={3}
                maxLength={50}
                value={username}
                onChange={(e) => setUsername(e.target.value)}
                placeholder="e.g. john_staff"
                className="w-full h-9 px-3 rounded-lg border border-slate-300 text-xs focus:ring-2 focus:ring-indigo-500"
              />
            </div>

            <div className="grid grid-cols-2 gap-2">
              <div>
                <label className="block font-semibold text-slate-700 mb-1">First Name</label>
                <input
                  type="text"
                  value={firstName}
                  onChange={(e) => setFirstName(e.target.value)}
                  placeholder="John"
                  className="w-full h-9 px-3 rounded-lg border border-slate-300 text-xs focus:ring-2 focus:ring-indigo-500"
                />
              </div>
              <div>
                <label className="block font-semibold text-slate-700 mb-1">Last Name</label>
                <input
                  type="text"
                  value={lastName}
                  onChange={(e) => setLastName(e.target.value)}
                  placeholder="Doe"
                  className="w-full h-9 px-3 rounded-lg border border-slate-300 text-xs focus:ring-2 focus:ring-indigo-500"
                />
              </div>
            </div>

            <div>
              <label className="block font-semibold text-slate-700 mb-1">Create Password *</label>
              <input
                type="password"
                required
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="••••••••"
                className="w-full h-9 px-3 rounded-lg border border-slate-300 text-xs focus:ring-2 focus:ring-indigo-500"
              />
            </div>

            <div>
              <label className="block font-semibold text-slate-700 mb-1">Confirm Password *</label>
              <input
                type="password"
                required
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                placeholder="••••••••"
                className="w-full h-9 px-3 rounded-lg border border-slate-300 text-xs focus:ring-2 focus:ring-indigo-500"
              />
            </div>

            {/* Password Validation Checklist */}
            <div className="p-2.5 bg-slate-50 rounded-lg border border-slate-200 text-2xs space-y-1">
              <span className="font-semibold text-slate-700 block mb-1">Password Requirements:</span>
              <div className="grid grid-cols-2 gap-1 text-slate-600">
                <span className={`flex items-center gap-1 ${passwordRules.minLength ? 'text-emerald-700 font-semibold' : ''}`}>
                  {passwordRules.minLength ? <Check className="w-3 h-3" /> : <X className="w-3 h-3 text-slate-400" />} 8+ Characters
                </span>
                <span className={`flex items-center gap-1 ${passwordRules.hasUpper ? 'text-emerald-700 font-semibold' : ''}`}>
                  {passwordRules.hasUpper ? <Check className="w-3 h-3" /> : <X className="w-3 h-3 text-slate-400" />} Uppercase Letter
                </span>
                <span className={`flex items-center gap-1 ${passwordRules.hasLower ? 'text-emerald-700 font-semibold' : ''}`}>
                  {passwordRules.hasLower ? <Check className="w-3 h-3" /> : <X className="w-3 h-3 text-slate-400" />} Lowercase Letter
                </span>
                <span className={`flex items-center gap-1 ${passwordRules.hasDigit ? 'text-emerald-700 font-semibold' : ''}`}>
                  {passwordRules.hasDigit ? <Check className="w-3 h-3" /> : <X className="w-3 h-3 text-slate-400" />} Number (0-9)
                </span>
                <span className={`flex items-center gap-1 ${passwordRules.hasSpecial ? 'text-emerald-700 font-semibold' : ''}`}>
                  {passwordRules.hasSpecial ? <Check className="w-3 h-3" /> : <X className="w-3 h-3 text-slate-400" />} Special Char (!@#$)
                </span>
                <span className={`flex items-center gap-1 ${passwordsMatch ? 'text-emerald-700 font-semibold' : ''}`}>
                  {passwordsMatch ? <Check className="w-3 h-3" /> : <X className="w-3 h-3 text-slate-400" />} Passwords Match
                </span>
              </div>
            </div>

            <div className="pt-2 flex justify-end gap-2">
              <Button type="button" variant="outline" size="sm" onClick={onCancel} disabled={loading}>
                Cancel
              </Button>
              <Button type="submit" size="sm" disabled={loading || !isPasswordValid} className="gap-1.5">
                {loading ? <Loader2 className="w-3.5 h-3.5 animate-spin" /> : <UserCheck className="w-3.5 h-3.5" />}
                {loading ? 'Activating Account...' : 'Complete Registration'}
              </Button>
            </div>
          </form>
        </CardContent>
      </Card>
    </div>
  )
}

