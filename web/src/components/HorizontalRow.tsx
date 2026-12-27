import React, { useRef, useState, useEffect, useCallback } from 'react'
import PosterCard from './PosterCard'
import type { TitleCard } from '../api/catalogApi'

interface Props {
  title: string
  items: TitleCard[]
  onPreview: (title: TitleCard) => void
  loading?: boolean
}

export default function HorizontalRow({ title: rowTitle, items, onPreview, loading }: Props) {
  const rowRef = useRef<HTMLDivElement>(null)
  const sectionRef = useRef<HTMLElement>(null)
  const [canScroll, setCanScroll] = useState(false)
  // A screen holds two or three rows: making the cards of all of them at once stalls a TV.
  const [near, setNear] = useState(!window.IntersectionObserver)

  useEffect(() => {
    const el = sectionRef.current
    if (near || !el) return
    const observer = new IntersectionObserver(entries => {
      if (entries.some(entry => entry.isIntersecting)) setNear(true)
    }, { rootMargin: '600px 0px' })
    observer.observe(el)
    return () => observer.disconnect()
  }, [near, items.length])

  const updateArrows = useCallback(() => {
    const el = rowRef.current
    if (!el) return
    setCanScroll(el.scrollWidth > el.clientWidth + 4)
  }, [])

  useEffect(() => {
    const el = rowRef.current
    if (!el) return
    updateArrows()
    window.addEventListener('resize', updateArrows)
    return () => window.removeEventListener('resize', updateArrows)
  }, [items, near, updateArrows])

  const scroll = (dir: 'left' | 'right') => {
    const el = rowRef.current
    if (!el) return
    const step = el.clientWidth * 0.8
    el.scrollBy({ left: dir === 'right' ? step : -step, behavior: 'smooth' })
  }

  if (!loading && items.length === 0) return null

  return (
    <section ref={sectionRef} className="mb-8">
      <h2 className="text-lg font-bold text-white px-6 md:px-10 mb-3">{rowTitle}</h2>

      <div className="relative group/row">
        {canScroll && (
          <button
            onClick={() => scroll('left')}
            className="absolute left-0 top-1/2 -translate-y-1/2 z-20
                       w-10 h-full bg-gradient-to-r from-cinema-bg to-transparent
                       flex items-center justify-center
                       opacity-0 group-hover/row:opacity-100 transition-opacity duration-200"
            tabIndex={-1}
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
            tabIndex={-1}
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
          // Room for the frame around the selected card, which the scrolling box would cut.
          style={{ paddingTop: 24, paddingBottom: 24, marginTop: -16, marginBottom: -16, scrollPaddingLeft: 40, scrollPaddingRight: 40 }}
        >
          {loading || !near
            ? Array.from({ length: 6 }).map((_, i) => (
                <div key={i} className="flex-shrink-0 w-44 poster-card rounded-lg skeleton" />
              ))
            : items.map(item => (
                <PosterCard
                  key={`${item.type}_${item.externalId}`}
                  title={item}
                  onPreview={onPreview}
                />
              ))}
        </div>
      </div>
    </section>
  )
}
