import React, { useState } from 'react'
import {
  ShoppingBag,
  KeyRound,
  PlusCircle,
  UserCheck,
  Eye,
  EyeOff,
  Store
} from 'lucide-react'
import { Card, CardHeader, CardTitle, CardDescription, CardContent } from '@/components/ui/card'
import { Button } from '@/components/ui/button'

export interface AuthScreenProps {
  activeTenant: string
  onTenantChange: (tenantId: string) => void
  authMode: 'login' | 'register' | 'forgot'
  onAuthModeChange: (mode: 'login' | 'register' | 'forgot') => void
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
    <div className="min-h-screen bg-gradient-to-br from-slate-50 via-indigo-50/40 to-slate-100 flex flex-col justify-between p-4 sm:p-6">
      <div className="flex-1 flex items-center justify-center">
        <div className="w-full max-w-md space-y-5">
          {/* Brand Header */}
          <div className="text-center space-y-2">
            <div className="mx-auto h-12 w-12 rounded-2xl bg-indigo-600 flex items-center justify-center text-white shadow-md">
              <ShoppingBag className="w-6 h-6" />
            </div>
            <h1 className="text-2xl font-extrabold tracking-tight text-slate-900">FootwearSaaS</h1>
            <p className="text-xs text-slate-500">
              Sign in to access your footwear store or platform workspace
            </p>
          </div>

          <Card className="shadow-lg border-slate-200/80 bg-white">
            <CardHeader className="pb-3">
              <div className="flex items-center gap-2">
                <KeyRound className="w-4 h-4 text-indigo-600" />
                <CardTitle className="text-lg">
                  {authMode === 'login'
                    ? 'Sign In'
                    : authMode === 'register'
                    ? 'Create Account'
                    : 'Reset Password'}
                </CardTitle>
              </div>
              <CardDescription className="text-xs">
                {authMode === 'login'
                  ? 'Enter your shop ID and credentials to continue.'
                  : authMode === 'register'
                  ? 'Register a new user under your shop workspace.'
                  : 'Request a single-use password reset link.'}
              </CardDescription>
            </CardHeader>

            <CardContent className="space-y-4">
              {/* Auth Mode Tabs */}
              <div className="flex gap-2 border-b border-slate-200 text-xs">
                <button
                  type="button"
                  onClick={() => onAuthModeChange('login')}
                  className={`pb-2 px-3 font-semibold transition-colors cursor-pointer ${
                    authMode === 'login'
                      ? 'border-b-2 border-indigo-600 text-indigo-600'
                      : 'text-slate-500 hover:text-slate-700'
                  }`}
                >
                  Login
                </button>
                <button
                  type="button"
                  onClick={() => onAuthModeChange('register')}
                  className={`pb-2 px-3 font-semibold transition-colors cursor-pointer ${
                    authMode === 'register'
                      ? 'border-b-2 border-indigo-600 text-indigo-600'
                      : 'text-slate-500 hover:text-slate-700'
                  }`}
                >
                  Register
                </button>
                <button
                  type="button"
                  onClick={() => onAuthModeChange('forgot')}
                  className={`pb-2 px-3 font-semibold transition-colors cursor-pointer ${
                    authMode === 'forgot'
                      ? 'border-b-2 border-indigo-600 text-indigo-600'
                      : 'text-slate-500 hover:text-slate-700'
                  }`}
                >
                  Forgot Password
                </button>
              </div>

              <form onSubmit={onSubmit} className="space-y-3">
                {/* Shop / Workspace ID */}
                <div>
                  <label htmlFor="shop-id-input" className="block text-xs font-semibold text-slate-700 mb-1">
                    Shop / Workspace ID
                  </label>
                  <div className="relative">
                    <Store className="w-4 h-4 text-slate-400 absolute left-3 top-2.5" />
                    <input
                      id="shop-id-input"
                      type="text"
                      required
                      value={activeTenant}
                      onChange={(e) => onTenantChange(e.target.value)}
                      placeholder="e.g. demo_footwear or platform"
                      className="w-full h-9 pl-9 pr-3 rounded-lg border border-slate-300 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                    />
                  </div>
                </div>

                {authMode !== 'forgot' && (
                  <div>
                    <label className="block text-xs font-semibold text-slate-700 mb-1">
                      {authMode === 'login' ? 'Username or Email' : 'Username'}
                    </label>
                    <input
                      type="text"
                      required
                      value={username}
                      onChange={(e) => onUsernameChange(e.target.value)}
                      placeholder={authMode === 'login' ? 'Enter username or email' : 'john_shop'}
                      className="w-full h-9 px-3 rounded-lg border border-slate-300 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                    />
                  </div>
                )}

                {authMode === 'forgot' && (
                  <div>
                    <label className="block text-xs font-semibold text-slate-700 mb-1">Registered Email</label>
                    <input
                      type="email"
                      required
                      value={email}
                      onChange={(e) => onEmailChange(e.target.value)}
                      placeholder="owner@example.com"
                      className="w-full h-9 px-3 rounded-lg border border-slate-300 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                    />
                  </div>
                )}

                {authMode === 'register' && (
                  <>
                    <div>
                      <label className="block text-xs font-semibold text-slate-700 mb-1">Email</label>
                      <input
                        type="email"
                        required
                        value={email}
                        onChange={(e) => onEmailChange(e.target.value)}
                        placeholder="john@example.com"
                        className="w-full h-9 px-3 rounded-lg border border-slate-300 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                      />
                    </div>
                    <div>
                      <label className="block text-xs font-semibold text-slate-700 mb-1">Role</label>
                      <select
                        value={role}
                        onChange={(e) => onRoleChange(e.target.value)}
                        className="w-full h-9 px-2 rounded-lg border border-slate-300 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500 bg-white"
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
                          className="text-2xs text-indigo-600 hover:text-indigo-800 font-medium cursor-pointer"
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
                        className="w-full h-9 pl-3 pr-10 rounded-lg border border-slate-300 text-sm focus:outline-none focus:ring-2 focus:ring-indigo-500"
                      />
                      <button
                        type="button"
                        onClick={() => setShowPassword(!showPassword)}
                        className="absolute right-2.5 top-2 text-slate-400 hover:text-slate-600"
                        aria-label="Toggle password visibility"
                      >
                        {showPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                      </button>
                    </div>
                  </div>
                )}

                {authMode === 'register' && (
                  <>
                    <div className="p-2.5 rounded-lg bg-slate-50 border border-slate-200 text-2xs space-y-1">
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
                          className={`w-full h-9 pl-3 pr-10 rounded-lg border text-sm focus:outline-none focus:ring-2 ${
                            confirmPassword && password !== confirmPassword
                              ? 'border-red-300 focus:ring-red-500'
                              : 'border-slate-300 focus:ring-indigo-500'
                          }`}
                        />
                        <button
                          type="button"
                          onClick={() => setShowConfirmPassword(!showConfirmPassword)}
                          className="absolute right-2.5 top-2 text-slate-400 hover:text-slate-600"
                          aria-label="Toggle confirm password visibility"
                        >
                          {showConfirmPassword ? <EyeOff className="w-4 h-4" /> : <Eye className="w-4 h-4" />}
                        </button>
                      </div>
                    </div>
                  </>
                )}

                <Button type="submit" disabled={authLoading} className="w-full">
                  {authLoading
                    ? 'Processing...'
                    : authMode === 'login'
                    ? 'Sign In'
                    : authMode === 'register'
                    ? 'Create Account'
                    : 'Send Reset Link'}
                </Button>
              </form>

              {authError && (
                <div className="p-3 bg-red-50 border border-red-200 text-red-700 rounded-lg text-xs font-medium">
                  {authError}
                </div>
              )}
              {authSuccess && (
                <div className="p-3 bg-emerald-50 border border-emerald-200 text-emerald-800 rounded-lg text-xs font-medium">
                  {authSuccess}
                </div>
              )}

              {/* Onboarding / Invite Secondary Actions */}
              <div className="pt-3 border-t border-slate-100 flex flex-wrap items-center justify-between gap-2">
                <Button
                  type="button"
                  size="sm"
                  variant="outline"
                  onClick={onOpenOnboarding}
                  className="gap-1 text-xs border-indigo-200 text-indigo-700 hover:bg-indigo-50 flex-1"
                >
                  <PlusCircle className="w-3.5 h-3.5" />
                  Onboard New Shop
                </Button>
                <Button
                  type="button"
                  size="sm"
                  variant="outline"
                  onClick={onOpenAcceptInvite}
                  className="gap-1 text-xs border-slate-200 text-slate-700 hover:bg-slate-50 flex-1"
                >
                  <UserCheck className="w-3.5 h-3.5" />
                  Accept Staff Invite
                </Button>
              </div>
            </CardContent>
          </Card>
        </div>
      </div>

      <footer className="text-center text-[11px] text-slate-400 pt-4">
        FootwearSaaS — Multi-Tenant Retail Management
      </footer>
    </div>
  )
}
