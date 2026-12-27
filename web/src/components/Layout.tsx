import React from 'react'
import { Link, useLocation } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import clsx from 'clsx'
import { useSpatialNavigation } from '../tv/useSpatialNavigation'
import { useBackButton } from '../tv/useBackButton'
import { offline } from '../offline/bridge'
import { OfflineBadge } from '../offline/OfflineStatus'

const NAV_ITEMS = [
  { to: '/', label: 'nav.home', icon: HomeIcon },
  { to: '/search', label: 'nav.search', icon: SearchIcon },
  { to: '/library', label: 'nav.library', icon: LibraryIcon },
  { to: '/requests', label: 'nav.requests', icon: RequestsIcon },
]

export default function Layout({ children }: { children: React.ReactNode }) {
  const { t } = useTranslation()
  const location = useLocation()
  useSpatialNavigation()
  useBackButton()

  return (
    <div className="min-h-screen bg-cinema-bg">
      {/* Top nav */}
      <nav className="fixed top-0 left-0 right-0 z-50 bg-gradient-to-b from-cinema-bg to-transparent">
        <div className="flex items-center justify-between px-6 md:px-10 h-16">
          {/* Logo */}
          <div className="flex items-center gap-2">
            <img src="/icon.png" alt="HomeCinema" className="h-8 w-8 object-contain" />
            <span className="text-xl font-bold text-white">{t('app.name')}</span>
          </div>

          {/* Nav links */}
          <div className="hidden md:flex items-center gap-6">
            {NAV_ITEMS.map(({ to, label, icon: Icon }) => (
              <Link
                key={to}
                to={to}
                data-focusable="true"
                aria-current={location.pathname === to ? 'page' : undefined}
                className={clsx(
                  'flex items-center gap-1.5 text-sm font-medium transition',
                  location.pathname === to
                    ? 'text-white'
                    : 'text-cinema-muted hover:text-white'
                )}
              >
                <Icon className="w-4 h-4" />
                {t(label as any)}
              </Link>
            ))}
            <Link
              to="/admin"
              data-focusable="true"
              className={clsx(
                'flex items-center gap-1.5 text-sm font-medium transition',
                location.pathname === '/admin' ? 'text-white' : 'text-cinema-muted hover:text-white'
              )}
            >
              <AdminIcon className="w-4 h-4" />
              {t('nav.admin')}
            </Link>
          </div>

          {/* Profile and settings */}
          <div className="flex items-center gap-4">
            <Link to="/admin" title={t('nav.admin')} aria-label={t('nav.admin')} data-focusable="true"
              className="md:hidden text-cinema-muted hover:text-white transition">
              <svg className="w-5 h-5" fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24">
                <path strokeLinecap="round" strokeLinejoin="round" d="M12 4v10m0 0l-4-4m4 4l4-4M5 20h14" />
              </svg>
            </Link>
            <Link to="/profiles" title={t('profiles.title')} aria-label={t('profiles.title')}
              className="text-cinema-muted hover:text-white transition" data-focusable="true">
              <ProfileIcon className="w-5 h-5" />
            </Link>
            <Link to="/settings" className="text-cinema-muted hover:text-white transition" data-focusable="true">
              <SettingsIcon className="w-5 h-5" />
            </Link>
          </div>
        </div>
        {offline && <div className="absolute top-full right-6 md:right-10 flex"><OfflineBadge /></div>}
      </nav>

      {/* Main content */}
      <main className="pt-16">
        {children}
      </main>

      {/* Mobile bottom nav */}
      <nav className="md:hidden fixed bottom-0 left-0 right-0 bg-cinema-surface border-t border-cinema-border flex justify-around py-2 z-50">
        {NAV_ITEMS.map(({ to, label, icon: Icon }) => (
          <Link
            key={to}
            to={to}
            className={clsx(
              'flex flex-col items-center gap-1 px-3 py-1',
              location.pathname === to ? 'text-white' : 'text-cinema-muted'
            )}
          >
            <Icon className="w-5 h-5" />
            <span className="text-xs">{t(label as any)}</span>
          </Link>
        ))}
      </nav>
    </div>
  )
}

function ProfileIcon({ className }: { className?: string }) {
  return <svg className={className} fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24"><path strokeLinecap="round" strokeLinejoin="round" d="M16 7a4 4 0 11-8 0 4 4 0 018 0zM12 14a7 7 0 00-7 7h14a7 7 0 00-7-7z"/></svg>
}
function HomeIcon({ className }: { className?: string }) {
  return <svg className={className} fill="currentColor" viewBox="0 0 24 24"><path d="M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z"/></svg>
}
function SearchIcon({ className }: { className?: string }) {
  return <svg className={className} fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24"><path strokeLinecap="round" strokeLinejoin="round" d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z"/></svg>
}
function LibraryIcon({ className }: { className?: string }) {
  return <svg className={className} fill="currentColor" viewBox="0 0 24 24"><path d="M4 6H2v14c0 1.1.9 2 2 2h14v-2H4V6zm16-4H8c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h12c1.1 0 2-.9 2-2V4c0-1.1-.9-2-2-2zm-8 12.5v-9l6 4.5-6 4.5z"/></svg>
}
function RequestsIcon({ className }: { className?: string }) {
  return <svg className={className} fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24"><path strokeLinecap="round" strokeLinejoin="round" d="M12 4v16m8-8H4"/></svg>
}
function AdminIcon({ className }: { className?: string }) {
  return <svg className={className} fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24"><path strokeLinecap="round" strokeLinejoin="round" d="M10.325 4.317c.426-1.756 2.924-1.756 3.35 0a1.724 1.724 0 002.573 1.066c1.543-.94 3.31.826 2.37 2.37a1.724 1.724 0 001.065 2.572c1.756.426 1.756 2.924 0 3.35a1.724 1.724 0 00-1.066 2.573c.94 1.543-.826 3.31-2.37 2.37a1.724 1.724 0 00-2.572 1.065c-.426 1.756-2.924 1.756-3.35 0a1.724 1.724 0 00-2.573-1.066c-1.543.94-3.31-.826-2.37-2.37a1.724 1.724 0 00-1.065-2.572c-1.756-.426-1.756-2.924 0-3.35a1.724 1.724 0 001.066-2.573c-.94-1.543.826-3.31 2.37-2.37.996.608 2.296.07 2.572-1.065z"/><path strokeLinecap="round" strokeLinejoin="round" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z"/></svg>
}
function SettingsIcon({ className }: { className?: string }) {
  return <svg className={className} fill="none" stroke="currentColor" strokeWidth={2} viewBox="0 0 24 24"><path strokeLinecap="round" strokeLinejoin="round" d="M10.325 4.317c.426-1.756 2.924-1.756 3.35 0a1.724 1.724 0 002.573 1.066c1.543-.94 3.31.826 2.37 2.37a1.724 1.724 0 001.065 2.572c1.756.426 1.756 2.924 0 3.35a1.724 1.724 0 00-1.066 2.573c.94 1.543-.826 3.31-2.37 2.37a1.724 1.724 0 00-2.572 1.065c-.426 1.756-2.924 1.756-3.35 0a1.724 1.724 0 00-2.573-1.066c-1.543.94-3.31-.826-2.37-2.37a1.724 1.724 0 00-1.065-2.572c-1.756-.426-1.756-2.924 0-3.35a1.724 1.724 0 001.066-2.573c-.94-1.543.826-3.31 2.37-2.37.996.608 2.296.07 2.572-1.065z"/><path strokeLinecap="round" strokeLinejoin="round" d="M15 12a3 3 0 11-6 0 3 3 0 016 0z"/></svg>
}
