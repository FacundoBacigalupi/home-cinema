import { useEffect, useRef } from 'react'
import { focusRegistry } from './focusRegistry'

export function useDpadNavigation(enabled = true) {
  useEffect(() => {
    if (!enabled) return

    const handleKey = (e: KeyboardEvent) => {
      let handled = false
      switch (e.key) {
        case 'ArrowDown':  handled = focusRegistry.moveDown(); break
        case 'ArrowUp':    handled = focusRegistry.moveUp(); break
        case 'ArrowRight': handled = focusRegistry.moveRight(); break
        case 'ArrowLeft':  handled = focusRegistry.moveLeft(); break
      }
      if (handled) e.preventDefault()
    }

    window.addEventListener('keydown', handleKey)
    return () => window.removeEventListener('keydown', handleKey)
  }, [enabled])
}

export function useFocusable(row: number, col: number) {
  const ref = useRef<HTMLElement>(null)

  useEffect(() => {
    const el = ref.current
    if (!el) return
    focusRegistry.register(el, row, col)

    const onFocus = () => focusRegistry.setActive(el)
    el.addEventListener('focus', onFocus)

    return () => {
      focusRegistry.unregister(el)
      el.removeEventListener('focus', onFocus)
    }
  }, [row, col])

  return ref
}
