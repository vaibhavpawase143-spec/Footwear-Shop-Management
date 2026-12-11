import React, { useState } from 'react'
import { ShoppingBag, LogOut, Menu, X, Store, Shield } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'

export interface NavItem {
  id: string
  label: string
  group: string
  icon: React.ReactNode
}

interface AppShellProps {
  title: string
  subtitle: string
  roleLabel: string
  isSuperAdmin: boolean
  shopId: string
  shopName?: string
  username: string
  ownerName?: string
  navItems: NavItem[]
  activeView: string
  onSelectView: (id: string) => void
  onLogout: () => void
  authLoading?: boolean
  inspectedTenant?: string | null
  onExitInspect?: () => void
  children: React.ReactNode
}

export function AppShell({
  title,
  subtitle,
  roleLabel,
  isSuperAdmin,
  shopId,
  shopName,
  username,
  ownerName,
  navItems,
  activeView,
  onSelectView,
  onLogout,
  authLoading = false,
  inspectedTenant,
  onExitInspect,
  children,
}: AppShellProps) {
  const [mobileOpen, setMobileOpen] = useState(false)

  const groups = Array.from(new Set(navItems.map((n) => n.group)))
  const activeItem = navItems.find((n) => n.id === activeView)
  const displayOwner = ownerName || username
  const displayShop = isSuperAdmin && !inspectedTenant ? 'Platform' : shopName || shopId
  const initials = (displayOwner || 'U').slice(0, 2).toUpperCase()

  const sidebarContent = (
    <div className="flex flex-col h-full bg-slate-900 text-slate-100 select-none">
      <div className="h-16 px-4 flex items-center justify-between border-b border-slate-800/90">
        <div className="flex items-center gap-2.5">
          <div className="h-9 w-9 rounded-lg bg-indigo-600 flex items-center justify-center text-white shadow-xs">
            <ShoppingBag className="w-4 h-4" />
          </div>
          <div>
            <div className="text-sm font-bold tracking-tight text-white leading-tight">{title}</div>
            <div className="text-[11px] text-slate-400 leading-tight">{subtitle}</div>
          </div>
        </div>
        <button
          type="button"
          onClick={() => setMobileOpen(false)}
          className="lg:hidden p-1.5 rounded-lg text-slate-400 hover:text-white hover:bg-slate-800 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-400"
          aria-label="Close navigation"
        >
          <X className="w-4 h-4" />
        </button>
      </div>

      <nav aria-label="Workspace navigation" className="flex-1 overflow-y-auto px-3 py-4 space-y-5">
        {groups.map((group) => (
          <div key={group} className="space-y-1">
            <div className="px-3 pb-0.5 text-[10px] font-bold uppercase tracking-widest text-slate-400/90">
              {group}
            </div>
            {navItems
              .filter((item) => item.group === group)
              .map((item) => {
                const isActive = item.id === activeView
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => {
                      onSelectView(item.id)
                      setMobileOpen(false)
                    }}
                    className={`w-full flex items-center gap-2.5 px-3 py-2 rounded-lg text-xs font-medium transition-colors duration-150 cursor-pointer focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-400 ${
                      isActive
                        ? 'bg-indigo-600 text-white shadow-xs'
                        : 'text-slate-300 hover:bg-slate-800/80 hover:text-white'
                    }`}
                  >
                    <span className={`shrink-0 ${isActive ? 'text-white' : 'text-slate-400'}`}>{item.icon}</span>
                    <span className="truncate">{item.label}</span>
                  </button>
                )
              })}
          </div>
        ))}
      </nav>

      <div className="p-3 border-t border-slate-800/90 text-xs">
        <div className="p-2 rounded-lg bg-slate-800/70 border border-slate-700/50 flex items-center justify-between gap-2">
          <div className="flex items-center gap-2.5 min-w-0">
            <div className="h-7 w-7 rounded-md bg-indigo-500/20 border border-indigo-400/30 text-indigo-300 flex items-center justify-center text-[11px] font-bold shrink-0">
              {initials}
            </div>
            <div className="min-w-0">
              <div className="font-semibold text-white truncate">{displayOwner}</div>
              <div className="text-[11px] text-slate-400 truncate">{displayShop}</div>
            </div>
          </div>
          <Badge variant="outline" className="text-[10px] border-indigo-400/40 text-indigo-300 shrink-0">
            {roleLabel}
          </Badge>
        </div>
      </div>
    </div>
  )

  return (
    <div className="min-h-screen bg-slate-50 flex text-slate-800 overflow-x-hidden">
      {/* Desktop Sidebar */}
      <aside className="hidden lg:block w-64 shrink-0 border-r border-slate-200 sticky top-0 h-screen">
        {sidebarContent}
      </aside>

      {/* Mobile Drawer */}
      {mobileOpen && (
        <div className="fixed inset-0 z-50 lg:hidden flex">
          <div className="fixed inset-0 bg-slate-950/50 backdrop-blur-xs" onClick={() => setMobileOpen(false)} />
          <aside className="relative w-64 max-w-[80vw] h-full z-10">{sidebarContent}</aside>
        </div>
      )}

      {/* Main Column */}
      <div className="flex-1 min-w-0 flex flex-col">
        <header className="h-16 bg-white/95 backdrop-blur-xs border-b border-slate-200/90 sticky top-0 z-30 px-4 sm:px-6 flex items-center justify-between gap-3">
          <div className="flex items-center gap-3 min-w-0">
            <button
              type="button"
              onClick={() => setMobileOpen(true)}
              className="lg:hidden p-2 rounded-lg text-slate-600 hover:bg-slate-100 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-indigo-500/40"
              aria-label="Open navigation"
            >
              <Menu className="w-5 h-5" />
            </button>
            <div className="min-w-0">
              <h2 className="text-base sm:text-lg font-bold tracking-tight text-slate-900 truncate">
                {inspectedTenant ? `Inspecting Shop: ${inspectedTenant}` : activeItem?.label || title}
              </h2>
            </div>
          </div>

          <div className="flex items-center gap-2 sm:gap-3 shrink-0">
            {inspectedTenant && onExitInspect && (
              <Button
                size="sm"
                variant="outline"
                onClick={onExitInspect}
                className="text-xs border-amber-300 text-amber-800 bg-amber-50 hover:bg-amber-100"
              >
                Back to Super Admin
              </Button>
            )}

            <div className="hidden sm:flex items-center gap-2 bg-slate-100/90 rounded-lg px-2.5 py-1 border border-slate-200 text-xs max-w-[320px]">
              {isSuperAdmin ? (
                <Shield className="w-3.5 h-3.5 text-amber-600 shrink-0" />
              ) : (
                <Store className="w-3.5 h-3.5 text-indigo-600 shrink-0" />
              )}
              <span className="font-semibold text-slate-800 truncate">{displayShop}</span>
              <span className="text-slate-300">|</span>
              <span className="text-slate-600 truncate">{displayOwner}</span>
            </div>

            <Button
              size="sm"
              variant="outline"
              onClick={onLogout}
              disabled={authLoading}
              className="gap-1.5 text-xs border-slate-200 text-slate-700 hover:text-rose-700 hover:border-rose-200 hover:bg-rose-50"
            >
              <LogOut className="w-3.5 h-3.5" />
              Sign Out
            </Button>
          </div>
        </header>

        <main className="flex-1 min-w-0 max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-6 space-y-6">
          {children}
        </main>
      </div>
    </div>
  )
}
