import { useEffect } from 'react'

const FOCUSABLE = 'a[href], button:not([disabled]), input, select, [tabindex]:not([tabindex="-1"])'
const DIRECTIONS: Record<string, [number, number]> = {
  ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1],
}

const visible = (el: HTMLElement) => {
  const box = el.getBoundingClientRect()
  return box.width > 0 && box.height > 0 && window.getComputedStyle(el).visibility !== 'hidden'
}

/** Moves the focus to the nearest control in the direction of the arrow, for TV remotes. */
export function useSpatialNavigation() {
  useEffect(() => {
    const handleKey = (e: KeyboardEvent) => {
      const direction = DIRECTIONS[e.key]
      if (!direction || e.defaultPrevented) return
      const active = document.activeElement as HTMLElement | null
      // In a text box, left and right move the cursor.
      if (active?.tagName === 'INPUT' && direction[0] !== 0) return

      // With a dialog open, the focus stays inside it.
      const dialogs = document.querySelectorAll<HTMLElement>('[role="dialog"]')
      const scope: ParentNode = dialogs.length ? dialogs[dialogs.length - 1] : document
      const items = Array.from(scope.querySelectorAll<HTMLElement>(FOCUSABLE)).filter(visible)
      if (!items.length) return

      let next: HTMLElement | undefined
      if (!active || items.indexOf(active) < 0) {
        next = items[0]
      } else {
        const from = active.getBoundingClientRect()
        const [dx, dy] = direction
        let best = Infinity
        for (const item of items) {
          if (item === active) continue
          const to = item.getBoundingClientRect()
          const x = to.left + to.width / 2 - (from.left + from.width / 2)
          const y = to.top + to.height / 2 - (from.top + from.height / 2)
          const ahead = x * dx + y * dy
          if (ahead <= 1) continue
          // Left and right stay on the same row.
          if (dx !== 0 && (to.bottom <= from.top || to.top >= from.bottom)) continue
          const score = ahead + Math.abs(x * dy + y * dx) * (dy !== 0 ? 0.5 : 2)
          if (score < best) { best = score; next = item }
        }
      }
      if (!next) return
      e.preventDefault()
      next.focus()
      next.scrollIntoView({ block: 'nearest', inline: 'nearest' })
      // The top bar covers the first pixels of the page.
      if (e.key === 'ArrowUp' && next.getBoundingClientRect().top < 80) window.scrollBy(0, -120)
    }
    window.addEventListener('keydown', handleKey)
    return () => window.removeEventListener('keydown', handleKey)
  }, [])
}
