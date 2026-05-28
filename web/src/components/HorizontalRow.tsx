import React, { useRef, useState, useEffect, useCallback, useMemo } from 'react'
import PosterCard from './PosterCard'
import type { TitleCard } from '../api/catalogApi'

interface Props {
  title: string
  items: TitleCard[]
  onPreview: (title: TitleCard) => void
  loading?: boolean
}

const COPIES = 3
// Only loop when there are enough items that duplicates are never visible at once
const LOOP_THRESHOLD = 12

export default function HorizontalRow({ title: rowTitle, items, onPreview, loading }: Props) {
  const rowRef = useRef<HTMLDivElement>(null)
  const [canScroll, setCanScroll] = useState(false)
  const suppressLoop = useRef(false)

  const looping = items.length >= LOOP_THRESHOLD

  const displayItems = useMemo(
    () => (looping ? [...items, ...items, ...items] : items),
    [items, looping]
  )

  const updateArrows = useCallback(() => {
    const el = rowRef.current
    if (!el) return
    setCanScroll(el.scrollWidth > el.clientWidth + 4)
  }, [])

  // When items load/change, jump to middle copy so scrolling left is possible from the start
  useEffect(() => {
    const el = rowRef.current
    if (!el || !looping) return
    requestAnimationFrame(() => {
      if (rowRef.current) {
        rowRef.current.scrollLeft = rowRef.current.scrollWidth / COPIES
      }
    })
  }, [items, looping])

  // Silently keep the viewport inside the middle copy (fires during natural scroll/touch)
  const loopCheck = useCallback(() => {
    if (suppressLoop.current || !looping) return
    const el = rowRef.current
    if (!el) return
    const third = el.scrollWidth / COPIES
    if (el.scrollLeft < third) {
      el.scrollLeft += third
    } else if (el.scrollLeft >= 2 * third) {
      el.scrollLeft -= third
    }
  }, [looping])

  useEffect(() => {
    const el = rowRef.current
    if (!el) return
    updateArrows()
    const onScroll = () => { loopCheck(); updateArrows() }
    el.addEventListener('scroll', onScroll, { passive: true })
    const ro = new ResizeObserver(updateArrows)
    ro.observe(el)
    return () => { el.removeEventListener('scroll', onScroll); ro.disconnect() }
  }, [displayItems, updateArrows, loopCheck])

  const scroll = (dir: 'left' | 'right') => {
    const el = rowRef.current
    if (!el) return
    const step = el.clientWidth * 0.8
    // Suppress loopCheck while smooth scroll is running so it doesn't snap mid-animation
    suppressLoop.current = true
    el.scrollBy({ left: dir === 'right' ? step : -step, behavior: 'smooth' })
    setTimeout(() => { suppressLoop.current = false }, 500)
  }

  if (!loading && items.length === 0) return null

  return (
    <section className="mb-8">
      <h2 className="text-lg font-bold text-white px-6 md:px-10 mb-3">{rowTitle}</h2>

      <div className="relative group/row">
        {canScroll && (
          <button
            onClick={() => scroll('left')}
            className="absolute left-0 top-1/2 -translate-y-1/2 z-20
                       w-10 h-full bg-gradient-to-r from-cinema-bg to-transparent
                       flex items-center justify-center
                       opacity-0 group-hover/row:opacity-100 transition-opacity duration-200"
            aria-label="Scroll left"
          >
            <div className="bg-black/70 hover:bg-black rounded-full w-8 h-8 flex items-center justify-center text-white shadow-lg">
              ‹
            </div>
          </button>
        )}

        {canScroll && (
          <button
            onClick={() => scroll('right')}
            className="absolute right-0 top-1/2 -translate-y-1/2 z-20
                       w-10 h-full bg-gradient-to-l from-cinema-bg to-transparent
                       flex items-center justify-center
                       opacity-0 group-hover/row:opacity-100 transition-opacity duration-200"
            aria-label="Scroll right"
          >
            <div className="bg-black/70 hover:bg-black rounded-full w-8 h-8 flex items-center justify-center text-white shadow-lg">
              ›
            </div>
          </button>
        )}

        <div
          ref={rowRef}
          className="flex gap-3 px-6 md:px-10 overflow-x-auto scrollbar-hide"
          style={{ paddingTop: 16, paddingBottom: 16, marginTop: -8, marginBottom: -8 }}
        >
          {loading
            ? Array.from({ length: 6 }).map((_, i) => (
                <div key={i} className="flex-shrink-0 w-44 poster-card rounded-lg skeleton" />
              ))
            : displayItems.map((item, i) => (
                <PosterCard
                  key={`${item.id ?? item.externalId}_${i}`}
                  title={item}
                  onPreview={onPreview}
                />
              ))}
        </div>
      </div>
    </section>
  )
}
