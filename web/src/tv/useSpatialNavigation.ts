import { useEffect } from 'react'
import { focusQuietly, isTextBox, openKeyboard } from './remoteKeyboard'

const FOCUSABLE = 'a[href], button:not([disabled]), input:not([disabled]), select, [tabindex]:not([tabindex="-1"])'
const DIRECTIONS: Record<string, [number, number]> = {
  ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1],
}

const visible = (el: HTMLElement) => {
  const box = el.getBoundingClientRect()
  return box.width > 0 && box.height > 0 && window.getComputedStyle(el).visibility !== 'hidden'
}

/** The bar an element belongs to, or null for the page itself. */
function barOf(el: Element | null): Element | null {
  while (el && el.tagName !== 'NAV') el = el.parentElement
  return el
}

function nearest(from: HTMLElement, items: HTMLElement[], [dx, dy]: [number, number]) {
  const box = from.getBoundingClientRect()
  let best = Infinity
  let found: HTMLElement | undefined
  for (const item of items) {
    if (item === from) continue
    const to = item.getBoundingClientRect()
    const x = to.left + to.width / 2 - (box.left + box.width / 2)
    const y = to.top + to.height / 2 - (box.top + box.height / 2)
    const ahead = x * dx + y * dy
    if (ahead <= 1) continue
    // Left and right stay on the same row.
    if (dx !== 0 && (to.bottom <= box.top || to.top >= box.bottom)) continue
    const score = ahead + Math.abs(x * dy + y * dx) * (dy !== 0 ? 0.5 : 2)
    if (score < best) { best = score; found = item }
  }
  return found
}

/**
 * Moves the focus with the arrows of a TV remote. The bars and the page are separate areas: left and
 * right stay inside one, and up or down only leave it when there is nothing else that way.
 */
export function useSpatialNavigation() {
  useEffect(() => {
    // The focus outline is only drawn while the arrows are being used.
    const pointer = (e: MouseEvent) => {
      document.documentElement.classList.remove('remote')
      const target = e.target as HTMLElement
      if (isTextBox(target) && target.readOnly) openKeyboard(target)
    }

    const handleKey = (e: KeyboardEvent) => {
      const active = document.activeElement as HTMLElement | null
      if (isTextBox(active) && active.readOnly) {
        // OK, or typing on a real keyboard, starts writing.
        if (e.key === 'Enter') {
          e.preventDefault()
          openKeyboard(active)
          return
        }
        if (e.key.length === 1) active.readOnly = false
      }
      const direction = DIRECTIONS[e.key]
      if (!direction || e.defaultPrevented) return
      // In a text box, left and right move the cursor.
      if (isTextBox(active) && !active.readOnly && direction[0] !== 0) return
      document.documentElement.classList.add('remote')

      // With a dialog open, the focus stays inside it.
      const dialogs = document.querySelectorAll<HTMLElement>('[role="dialog"]')
      const dialog = dialogs.length ? dialogs[dialogs.length - 1] : null
      const scope: ParentNode = dialog || document
      // Things taken out of the tab order are not for the remote either.
      const items = Array.from(scope.querySelectorAll<HTMLElement>(FOCUSABLE))
        .filter(item => item.getAttribute('tabindex') !== '-1' && visible(item))
      if (!items.length) return
      const page = items.filter(item => !barOf(item))
      const [dx, dy] = direction

      // In a dialog, up and down read the text first and leave it once it is at its end.
      const text = dialog?.querySelector<HTMLElement>('[data-scroll]')
      if (text && dy !== 0) {
        const rest = dy > 0 ? text.scrollHeight - text.clientHeight - text.scrollTop : text.scrollTop
        if (rest > 1) {
          e.preventDefault()
          text.scrollTop += dy * 80
          return
        }
      }

      // A screen may say where down should lead from one of its buttons.
      const target = dy > 0 ? active?.getAttribute('data-down') : null
      let next: HTMLElement | undefined = (target && document.querySelector<HTMLElement>(target)) || undefined
      if (next) {
        // Already decided.
      } else if (!active || items.indexOf(active) < 0) {
        next = page.find(item => item.getBoundingClientRect().bottom > 80) || items[0]
      } else {
        const bar = barOf(active)
        next = nearest(active, items.filter(item => barOf(item) === bar), direction)
        if (!next && !dialog && dy !== 0) {
          if (!bar) {
            // Leaving the page: up to the tab of the current section, down to the bottom bar.
            const bars = items.filter(item => {
              const its = barOf(item)
              return !!its && (its.getBoundingClientRect().top < window.innerHeight / 2) === (dy < 0)
            })
            next = bars.find(item => item.getAttribute('aria-current') === 'page') || bars[0]
          } else {
            next = nearest(active, page.filter(item => item.getBoundingClientRect().bottom > 80), direction)
          }
        }
      }

      e.preventDefault()
      if (!next) {
        // Nothing to focus, but there may still be text to read.
        if (dy !== 0 && !dialog) window.scrollBy(0, dy * 200)
        return
      }
      focusQuietly(next)
      if (barOf(next)) {
        if (dy < 0) window.scrollTo(0, 0)
        return
      }
      next.scrollIntoView({ block: 'nearest', inline: 'nearest' })
      if (dialog) return
      // Near an edge (the top bar covers the first one) it is brought to the middle, so that the
      // whole card and its frame are in sight.
      const box = next.getBoundingClientRect()
      if (box.top < 96 || box.bottom > window.innerHeight - 48) {
        window.scrollBy(0, box.top + box.height / 2 - window.innerHeight / 2 - 20)
      }
    }
    window.addEventListener('keydown', handleKey)
    window.addEventListener('mousedown', pointer)
    return () => {
      window.removeEventListener('keydown', handleKey)
      window.removeEventListener('mousedown', pointer)
    }
  }, [])
}
