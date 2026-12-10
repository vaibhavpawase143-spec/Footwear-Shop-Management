import React, { useState } from 'react'
import {
  ShoppingBag,
  KeyRound,
  PlusCircle,
  UserCheck,
  Eye,
  EyeOff,
  Store,
  Loader2,
  AlertCircle,
  CheckCircle2,
  Boxes,
  Receipt,
  ShieldCheck
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'

export interface AuthScreenProps {
  activeTenant: string
  onTenantChange: (tenantId: string) => void
  authMode: 'login' | 'register' | 'forgot' | 'reset'
  onAuthModeChange: (mode: 'login' | 'register' | 'forgot' | 'reset') => void
  username: string
  onUsernameChange: (val: string) => void
  password: string
  onPasswordChange: (val: string) => void
  confirmPassword: string
  onConfirmPasswordChange: (val: string) => void
  email: string
  onEmailChange: (val: string) => void
  role: string
  onRoleChange: (val: string) => void
  resetToken?: string
  onResetTokenChange?: (val: string) => void
  authLoading: boolean
  authError: string | null
  authSuccess: string | null
  onSubmit: (e: React.FormEvent) => void
  onOpenOnboarding: () => void
  onOpenAcceptInvite: () => void
}

export function AuthScreen({
  activeTenant,
  onTenantChange,
  authMode,
  onAuthModeChange,
  username,
  onUsernameChange,
  password,
  onPasswordChange,
  confirmPassword,
  onConfirmPasswordChange,
  email,
  onEmailChange,
  role,
  onRoleChange,
  resetToken = '',
  onResetTokenChange,
  authLoading,
  authError,
  authSuccess,
  onSubmit,
  onOpenOnboarding,
  onOpenAcceptInvite,
}: AuthScreenProps) {
  const [showPassword, setShowPassword] = useState(false)
  const [showConfirmPassword, setShowConfirmPassword] = useState(false)

  return (
    <div className="min-h-screen bg-slate-50 flex flex-col lg:grid lg:grid-cols-12">
      {/* Left Brand & Value Proposition Panel (Desktop) */}
      <div className="hidden lg:flex lg:col-span-5 bg-slate-900 text-slate-100 p-10 flex-col justify-between border-r border-slate-800">
        <div className="flex items-center gap-3">
          <div className="h-10 w-10 rounded-xl bg-indigo-600 flex items-center justify-center text-white shadow-xs">
            <ShoppingBag className="w-5 h-5" />
          </div>
          <div>
            <span className="text-lg font-bold tracking-tight text-white">FootwearSaaS</span>
            <span className="block text-xs text-slate-400">Retail Operations Platform</span>
          </div>
        </div>

        <div className="space-y-6 max-w-md">
          <div className="space-y-2">
            <h2 className="text-2xl font-bold tracking-tight text-white leading-snug">
              Built for multi-store footwear retail.
            </h2>
            <p className="text-sm text-slate-400 leading-relaxed">
              Manage size-matrix inventory, counter POS billing, supplier GRNs, and GST compliance from one role-scoped workspace.
            </p>
          </div>

          <div className="space-y-4 pt-2">
            <div className="flex items-start gap-3">
              <div className="p-2 rounded-lg bg-slate-800 border border-slate-700/80 text-indigo-400 shrink-0">
                <Boxes className="w-4 h-4" />
              </div>
              <div>
                <div className="text-sm font-semibold text-slate-100">Multi-Shop Inventory</div>
                <div className="text-xs text-slate-400">Size-wise stock tracking, warehouse transfers, and ledger audits.</div>
              </div>
            </div>

            <div className="flex items-start gap-3">
              <div className="p-2 rounded-lg bg-slate-800 border border-slate-700/80 text-emerald-400 shrink-0">
                <Receipt className="w-4 h-4" />
              </div>
              <div>
                <div className="text-sm font-semibold text-slate-100">Fast POS &amp; Invoicing</div>
                <div className="text-xs text-slate-400">Barcode lookup, thermal ESC/POS receipts, and digital bill sharing.</div>
              </div>
            </div>

            <div className="flex items-start gap-3">
              <div className="p-2 rounded-lg bg-slate-800 border border-slate-700/80 text-sky-400 shrink-0">
                <ShieldCheck className="w-4 h-4" />
              </div>
              <div>
                <div className="text-sm font-semibold text-slate-100">Role-Scoped Workspaces</div>
                <div className="text-xs text-slate-400">Isolated store access for owners and cashiers, plus platform oversight.</div>
              </div>
            </div>
          </div>
        </div>

        <div className="text-xs text-slate-500">
          FootwearSaaS &middot; Secure Multi-Tenant Workspace
        </div>
      </div>

      {/* Right Auth Form Column */}
      <div className="flex-1 lg:col-span-7 flex flex-col justify-between p-4 sm:p-8">
        <div className="flex-1 flex items-center justify-center">
          <div className="w-full max-w-md space-y-5">
            {/* Mobile Brand Header */}
            <div className="lg:hidden text-center space-y-1.5">
              <div className="mx-auto h-11 w-11 rounded-xl bg-indigo-600 flex items-center justify-center text-white shadow-xs">
                <ShoppingBag className="w-5 h-5" />
              </div>
              <h1 className="text-xl font-bold tracking-tight text-slate-900">FootwearSaaS</h1>
              <p className="text-xs text-slate-500">Sign in to your store or platform workspace</p>
            </div>

            <Card className="shadow-sm border-slate-200/90 bg-white">
              <CardHeader className="pb-4">
                <div className="flex items-center gap-2">
                  <KeyRound className="w-4 h-4 text-indigo-600" />
                  <CardTitle className="text-lg">
                    {authMode === 'login'
                      ? 'Sign In'
                      : authMode === 'register'
                      ? 'Create Shop User'
                      : authMode === 'forgot'
                      ? 'Forgot Password'
                      : 'Set New Password'}
                  </CardTitle>
                </div>
                <CardDescription className="text-xs">
                  {authMode === 'login'
                    ? 'Sign in with your registered email and password.'
                    : authMode === 'register'
                    ? 'Register a user under an existing shop workspace.'
                    : authMode === 'forgot'
                    ? 'Enter your registered email to receive a single-use password reset link.'
                    : 'Enter your reset token and choose a strong new password.'}
                </CardDescription>
              </CardHeader>

              <CardContent className="space-y-4">
                {/* Auth Mode Tabs */}
                <div className="grid grid-cols-3 bg-slate-100 p-1 rounded-lg text-xs">
                  <button
                    type="button"
                    onClick={() => onAuthModeChange('login')}
                    className={`py-1.5 rounded-md font-semibold transition-all duration-150 cursor-pointer ${
                      authMode === 'login'
                        ? 'bg-white text-slate-900 shadow-xs'
                        : 'text-slate-500 hover:text-slate-800'
                    }`}
                  >
                    Login
                  </button>
                  <button
                    type="button"
                    onClick={() => onAuthModeChange('register')}
                    className={`py-1.5 rounded-md font-semibold transition-all duration-150 cursor-pointer ${
                      authMode === 'register'
                        ? 'bg-white text-slate-900 shadow-xs'
                        : 'text-slate-500 hover:text-slate-800'
                    }`}
                  >
                    Register
                  </button>
                  <button
                    type="button"
                    onClick={() => onAuthModeChange('forgot')}
                    className={`py-1.5 rounded-md font-semibold transition-all duration-150 cursor-pointer ${
                      authMode === 'forgot'
                        ? 'bg-white text-slate-900 shadow-xs'
                        : 'text-slate-500 hover:text-slate-800'
                    }`}
                  >
                    Forgot Password
                  </button>
                </div>

                <form onSubmit={onSubmit} className="space-y-3.5">
                  {authMode !== 'reset' && (
                    <div>
                      <label htmlFor="shop-id-input" className="block text-xs font-semibold text-slate-700 mb-1">
                        Shop / Workspace ID{' '}
                        {authMode === 'register' ? (
                          <span className="text-red-500">*</span>
                        ) : (
                          <span className="font-normal text-slate-400">(Optional)</span>
                        )}
                      </label>
                      <div className="relative">
                        <Store className="w-4 h-4 text-slate-400 absolute left-3 top-2.5" />
                        <input
                          id="shop-id-input"
                          type="text"
                          required={authMode === 'register'}
                          value={activeTenant}
                          onChange={(e) => onTenantChange(e.target.value)}
                          placeholder={
                            authMode === 'register'
                              ? 'e.g. demo_footwear'
                              : 'Leave blank to auto-detect from email'
                          }
                          className="w-full h-9 pl-9 pr-3 rounded-lg border border-slate-300 text-sm transition-colors focus:outline-none focus:ring-2 focus:ring-indigo-500/40 focus:border-indigo-500"
                        />
                      </div>
                      <p className="text-[11px] text-slate-400 mt-1">
                        {authMode === 'register'
                          ? 'Enter the existing shop slug where this user will belong.'
                          : 'Optional for email sign-in. Required only if your email is linked to multiple shops.'}
                      </p>
                    </div>
                  )}

                  {(authMode === 'login' || authMode === 'register') && (
                    <div>
                      <label className="block text-xs font-semibold text-slate-700 mb-1">
                        {authMode === 'login' ? 'Email or Username' : 'Username'}
                      </label>
                      <input
                        type="text"
                        required
                        value={username}
                        onChange={(e) => onUsernameChange(e.target.value)}
                        placeholder={authMode === 'login' ? 'owner@yourshop.in' : 'rajesh_owner'}
                        className="w-full h-9 px-3 rounded-lg border border-slate-300 text-sm transition-colors focus:outline-none focus:ring-2 focus:ring-indigo-500/40 focus:border-indigo-500"
                      />
                    </div>
                  )}

                  {authMode === 'forgot' && (
                    <div className="space-y-2">
                      <div>
                        <label className="block text-xs font-semibold text-slate-700 mb-1">Registered Email</label>
                        <input
                          type="email"
                          required
                          value={email}
                          onChange={(e) => onEmailChange(e.target.value)}
                          placeholder="owner@yourshop.in"
                          className="w-full h-9 px-3 rounded-lg border border-slate-300 text-sm transition-colors focus:outline-none focus:ring-2 focus:ring-indigo-500/40 focus:border-indigo-500"
                        />
                      </div>
                      <div className="flex justify-end">
                        <button
                          type="button"
                          onClick={() => onAuthModeChange('reset')}
                          className="text-[11px] text-indigo-600 hover:text-indigo-800 font-medium cursor-pointer"
                        >
                          Already have a reset token?
                        </button>
                      </div>
                    </div>
                  )}

                  {authMode === 'reset' && (
                    <div>
                      <div className="flex items-center justify-between mb-1">
                        <label className="block text-xs font-semibold text-slate-700">Reset Token</label>
                        <button
                          type="button"
                          onClick={() => onAuthModeChange('login')}
                          className="text-[11px] text-indigo-600 hover:text-indigo-800 font-medium cursor-pointer"
                        >
                          Back to Sign In
                        </button>
                      </div>
                      <input
                        type="text"
                        required
                        value={resetToken}
                        onChange={(e) => onResetTokenChange?.(e.target.value)}
                        placeholder="Paste reset token from email"
                        className="w-full h-9 px-3 rounded-lg border border-slate-300 font-mono text-xs transition-colors focus:outline-none focus:ring-2 focus:ring-indigo-500/40 focus:border-indigo-500"
                      />
                    </div>
                  )}

                  {(authMode === 'register' || authMode === 'reset') && (
                    <>
                      <div>
                        <label className="block text-xs font-semibold text-slate-700 mb-1">Email</label>
                        <input
                          type="email"
                          required
                          value={email}
                          onChange={(e) => onEmailChange(e.target.value)}
                          placeholder="john@example.com"
                          className="w-full h-9 px-3 rounded-lg border border-slate-300 text-sm transition-colors focus:outline-none focus:ring-2 focus:ring-indigo-500/40 focus:border-indigo-500"
                        />
                      </div>
                      <div>
                        <label className="block text-xs font-semibold text-slate-700 mb-1">Role</label>
                        <select
                          value={role}
                          onChange={(e) => onRoleChange(e.target.value)}
                          className="w-full h-9 px-2.5 rounded-lg border border-slate-300 text-sm bg-white transition-colors focus:outline-none focus:ring-2 focus:ring-indigo-500/40 focus:border-indigo-500"
                        >
                          <option value="ROLE_SHOP_OWNER">Shop Owner</option>
                          <option value="ROLE_STAFF">Staff / Cashier</option>
                        </select>
                      </div>
                    </>
                  )}

                  {authMode !== 'forgot' && (
                    <div>
                      <div className="flex items-center justify-between mb-1">
                        <label className="block text-xs font-semibold text-slate-700">Password</label>
                        {authMode === 'login' && (
                          <button
                            type="button"
                            onClick={() => onAuthModeChange('forgot')}
                            className="text-[11px] text-indigo-600 hover:text-indigo-800 font-medium cursor-pointer"
                          >
                            Forgot Password?
                          </button>
                        )}
                      </div>
                      <div className="relative">
                        <input
                          type={showPassword ? 'text' : 'password'}
                          required
                          value={password}
                          onChange={(e) => onPasswordChange(e.target.value)}
                          placeholder="••••••••••••"
                          className="w-full h-9 pl-3 pr-10 rounded-lg border border-slate-300 text-sm transition-colors focus:outline-none focus:ring-2 focus:ring-indigo-500/40 focus:border-indigo-500"
                        />
                        <button
                          type="button"
                          onClick={() => setShowPassword(!showPassword)}
                          className="absolute right-2.5 top-2.5 text-slate-400 hover:text-slate-600 cursor-pointer"
                          aria-label="Toggle password visibility"
                        >
                          {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                        </button>
                      </div>
                    </div>
                  )}

                  {(authMode === 'register' || authMode === 'reset') && (
                    <>
                      <div className="p-2.5 rounded-lg bg-slate-50 border border-slate-200 text-[11px] space-y-1">
                        <div className="font-semibold text-slate-700">Password Requirements:</div>
                        <div className="grid grid-cols-2 gap-1 text-slate-500">
                          <span className={password.length >= 8 ? 'text-emerald-600 font-semibold' : ''}>
                            ✓ Min 8 characters
                          </span>
                          <span className={/[A-Z]/.test(password) ? 'text-emerald-600 font-semibold' : ''}>
                            ✓ Uppercase (A-Z)
                          </span>
                          <span className={/[a-z]/.test(password) ? 'text-emerald-600 font-semibold' : ''}>
                            ✓ Lowercase (a-z)
                          </span>
                          <span className={/[0-9]/.test(password) ? 'text-emerald-600 font-semibold' : ''}>
                            ✓ Number (0-9)
                          </span>
                          <span
                            className={
                              /[!@#$%^&*()_+\-=[\]{};':"\\|,.<>/?]/.test(password)
                                ? 'text-emerald-600 font-semibold'
                                : ''
                            }
                          >
                            ✓ Special character
                          </span>
                        </div>
                      </div>

                      <div>
                        <label className="block text-xs font-semibold text-slate-700 mb-1">Confirm Password</label>
                        <div className="relative">
                          <input
                            type={showConfirmPassword ? 'text' : 'password'}
                            required
                            value={confirmPassword}
                            onChange={(e) => onConfirmPasswordChange(e.target.value)}
                            placeholder="••••••••••••"
                            className={`w-full h-9 pl-3 pr-10 rounded-lg border text-sm transition-colors focus:outline-none focus:ring-2 ${
                              confirmPassword && password !== confirmPassword
                                ? 'border-red-300 focus:ring-red-500/40'
                                : 'border-slate-300 focus:ring-indigo-500/40 focus:border-indigo-500'
                            }`}
                          />
                          <button
                            type="button"
                            onClick={() => setShowConfirmPassword(!showConfirmPassword)}
                            className="absolute right-2.5 top-2.5 text-slate-400 hover:text-slate-600 cursor-pointer"
                            aria-label="Toggle confirm password visibility"
                          >
                            {showConfirmPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                          </button>
                        </div>
                      </div>
                    </>
                  )}

                  <Button type="submit" disabled={authLoading} className="w-full gap-2">
                    {authLoading && <Loader2 className="w-4 h-4 animate-spin" />}
                    {authLoading
                      ? 'Please wait...'
                      : authMode === 'login'
                      ? 'Sign In'
                      : authMode === 'register'
                      ? 'Create Account'
                      : authMode === 'forgot'
                      ? 'Send Reset Link'
                      : 'Update Password'}
                  </Button>
                </form>

                {authError && (
                  <div className="p-3 bg-red-50 border border-red-200 text-red-700 rounded-lg text-xs font-medium flex items-start gap-2">
                    <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" />
                    <span>{authError}</span>
                  </div>
                )}
                {authSuccess && (
                  <div className="p-3 bg-emerald-50 border border-emerald-200 text-emerald-800 rounded-lg text-xs font-medium flex items-start gap-2">
                    <CheckCircle2 className="w-4 h-4 shrink-0 mt-0.5" />
                    <span>{authSuccess}</span>
                  </div>
                )}

                <div className="pt-3 border-t border-slate-100 flex flex-wrap items-center justify-between gap-2">
                  <Button
                    type="button"
                    size="sm"
                    variant="outline"
                    onClick={onOpenOnboarding}
                    className="gap-1.5 text-xs border-indigo-200 text-indigo-700 hover:bg-indigo-50 flex-1"
                  >
                    <PlusCircle className="w-3.5 h-3.5" />
                    Onboard New Shop
                  </Button>
                  <Button
                    type="button"
                    size="sm"
                    variant="outline"
                    onClick={onOpenAcceptInvite}
                    className="gap-1.5 text-xs border-slate-200 text-slate-700 hover:bg-slate-50 flex-1"
                  >
                    <UserCheck className="w-3.5 h-3.5" />
                    Accept Staff Invite
                  </Button>
                </div>
              </CardContent>
            </Card>
          </div>
        </div>

        <footer className="lg:hidden text-center text-[11px] text-slate-400 pt-4">
          FootwearSaaS &middot; Multi-Tenant Retail Management
        </footer>
      </div>
    </div>
  )
}
