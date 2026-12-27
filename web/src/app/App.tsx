import React, { useEffect } from 'react'
import { BrowserRouter, Routes, Route, useLocation } from 'react-router-dom'
import Layout from '../components/Layout'

import HomePage from '../features/catalog/HomePage'
import SearchPage from '../features/catalog/SearchPage'
import TitleDetailPage from '../features/catalog/TitleDetailPage'
import LibraryPage from '../features/library/LibraryPage'
import PlayerPage from '../features/playback/PlayerPage'
import RequestsPage from '../features/requests/RequestsPage'
import SettingsPage from '../features/settings/SettingsPage'
import AdminDashboard from '../features/admin/AdminDashboard'
import ProfilesPage from '../features/profiles/ProfilesPage'
import { offline } from '../offline/bridge'
import { NeedsServer } from '../offline/OfflineStatus'

function ScrollToTop() {
  const { pathname } = useLocation()
  useEffect(() => { window.scrollTo(0, 0) }, [pathname])
  return null
}

function AppRoutes() {
  return (
    <Routes>
      <Route path="/watch/:mediaFileId" element={<PlayerPage />} />
      <Route path="*" element={
        <Layout>
          <Routes>
            <Route path="/" element={<HomePage />} />
            <Route path="/search" element={<SearchPage />} />
            <Route path="/title/:id" element={<TitleDetailPage />} />
            <Route path="/library" element={<LibraryPage />} />
            <Route path="/requests" element={<RequestsPage />} />
            <Route path="/settings" element={offline ? <NeedsServer /> : <SettingsPage />} />
            <Route path="/admin" element={offline ? <NeedsServer /> : <AdminDashboard />} />
            <Route path="/profiles" element={offline ? <NeedsServer /> : <ProfilesPage />} />
          </Routes>
        </Layout>
      } />
    </Routes>
  )
}

export default function App() {
  return (
    <BrowserRouter>
      <ScrollToTop />
      <AppRoutes />
    </BrowserRouter>
  )
}
