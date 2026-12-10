import { useState } from 'react'
import { CheckCircle2, KeyRound, LogOut, Mail, ShieldCheck, Store, UserCircle2 } from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { forgotPassword } from '@/api/auth'
import { extractApiErrorMessage } from '@/api/client'
import type { UserSummaryDto } from '@/types'

interface StaffProfileViewProps {
  user: UserSummaryDto
  onLogout: () => void
}

export function StaffProfileView({ user, onLogout }: StaffProfileViewProps) {
  const [sendingReset, setSendingReset] = useState(false)
  const [message, setMessage] = useState<{ type: 'success' | 'error'; text: string } | null>(null)

  const handleSendReset = async () => {
    setSendingReset(true)
    setMessage(null)
    try {
      const msg = await forgotPassword(user.email, user.tenantId)
      setMessage({ type: 'success', text: msg || 'Password reset link sent to your email.' })
    } catch (err) {
      setMessage({ type: 'error', text: extractApiErrorMessage(err, 'Unable to send reset link.') })
    } finally {
      setSendingReset(false)
    }
  }

  return (
    <div className="max-w-2xl space-y-6" data-testid="staff-profile-panel">
      <div>
        <h1 className="text-xl font-bold text-slate-900 tracking-tight flex items-center gap-2">
          <UserCircle2 className="w-5 h-5 text-indigo-600" />
          My Staff Profile
        </h1>
        <p className="text-xs text-slate-500 mt-0.5">
          Your active session details, shop assignment, and password security.
        </p>
      </div>

      <Card className="border-slate-200">
        <CardHeader className="pb-3">
          <div className="flex items-center justify-between gap-2">
            <div>
              <CardTitle className="text-base">{user.username}</CardTitle>
              <CardDescription className="text-xs">{user.email}</CardDescription>
            </div>
            <div className="flex items-center gap-2">
              <Badge variant="secondary" className="bg-indigo-50 text-indigo-700 border-indigo-200">
                Staff / Salesperson
              </Badge>
              {user.emailVerified && (
                <Badge variant="outline" className="bg-emerald-50 text-emerald-700 border-emerald-200 gap-1">
                  <ShieldCheck className="w-3 h-3" />
                  Verified
                </Badge>
              )}
            </div>
          </div>
        </CardHeader>
        <CardContent className="space-y-4 text-xs">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 p-3.5 rounded-xl bg-slate-50 border border-slate-200">
            <div className="flex items-center gap-2">
              <Store className="w-4 h-4 text-slate-400" />
              <div>
                <div className="text-[11px] text-slate-500">Assigned Shop ID</div>
                <div className="font-mono font-semibold text-slate-800">{user.tenantId}</div>
              </div>
            </div>
            <div className="flex items-center gap-2">
              <Mail className="w-4 h-4 text-slate-400" />
              <div>
                <div className="text-[11px] text-slate-500">Registered Email</div>
                <div className="font-medium text-slate-800">{user.email}</div>
              </div>
            </div>
          </div>

          {message && (
            <div
              className={`p-3 rounded-lg border text-xs font-medium flex items-center gap-2 ${
                message.type === 'success'
                  ? 'bg-emerald-50 border-emerald-200 text-emerald-800'
                  : 'bg-red-50 border-red-200 text-red-700'
              }`}
            >
              <CheckCircle2 className="w-4 h-4 shrink-0" />
              <span>{message.text}</span>
            </div>
          )}

          <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-slate-100">
            <Button type="button" variant="outline" size="sm" onClick={handleSendReset} disabled={sendingReset} className="gap-1.5">
              <KeyRound className="w-3.5 h-3.5" />
              {sendingReset ? 'Sending Reset Link...' : 'Send Password Reset Link'}
            </Button>
            <Button type="button" variant="outline" size="sm" onClick={onLogout} className="gap-1.5 text-red-600 border-red-200 hover:bg-red-50">
              <LogOut className="w-3.5 h-3.5" />
              Sign Out
            </Button>
          </div>
        </CardContent>
      </Card>
    </div>
  )
}
