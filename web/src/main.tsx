import React from 'react'
import ReactDOM from 'react-dom/client'
import App from './app/App'
import './styles/global.css'
import i18n from './i18n'
import { offline } from './offline/bridge'
import { initServers } from './api/servers'

if (offline) {
  const { language } = JSON.parse(window.HomeCinema!.config())
  i18n.changeLanguage(String(language).startsWith('en') ? 'en' : 'es')
} else {
  initServers()
}

ReactDOM.createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <App />
  </React.StrictMode>,
)
