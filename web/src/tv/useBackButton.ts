import { useEffect } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'

/** Puts the focus on the tab of a section, at the top of the screen. */
function goToTabs(section: string) {
  // Without arrows having been used there is no frame to show where the focus is.
  document.documentElement.classList.add('remote')
  window.scrollTo(0, 0)
  // Some sections have a second link for narrow screens, which cannot take the focus.
  const links = Array.from(document.querySelectorAll<HTMLElement>(`nav a[href="${section}"]`))
  links.find(link => link.getBoundingClientRect().width > 0)?.focus()
}

/**
 * What the Back key of the TV remote does; the TV app asks before acting on it. True means it
 * was handled here, 'exit' asks to leave the app, and false lets the app go to the previous screen.
 */
export function useBackButton() {
  const { pathname } = useLocation()
  const navigate = useNavigate()

  useEffect(() => {
    window.offlineBack = () => {
      if (document.querySelector('[role="dialog"]')) {
        document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }))
        return true
      }
      // A title's own page goes back to where it was opened from.
      if (pathname.indexOf('/title/') === 0) return false
      // First up to the tabs, then to the home screen, and from there out.
      const onTabs = !!document.activeElement?.closest('nav') && window.scrollY < 10
      if (!onTabs) {
        goToTabs(pathname)
        return true
      }
      if (pathname === '/') return 'exit'
      navigate('/')
      // After the new screen is drawn and scrolled.
      window.setTimeout(() => goToTabs('/'), 50)
      return true
    }
    return () => { delete window.offlineBack }
  }, [pathname, navigate])
}
