import React from 'react'
import clsx from 'clsx'

interface Props extends React.HTMLAttributes<HTMLDivElement> {
  onActivate?: () => void
  children: React.ReactNode
}

export default function Focusable({ onActivate, children, className, onKeyDown, ...props }: Props) {
  const handleKeyDown = (e: React.KeyboardEvent<HTMLDivElement>) => {
    if ((e.key === 'Enter' || e.key === ' ') && onActivate) {
      e.preventDefault()
      onActivate()
    }
    onKeyDown?.(e)
  }

  return (
    <div
      tabIndex={0}
      data-focusable="true"
      role="button"
      className={clsx('focus:outline-none focus:ring-2 focus:ring-cinema-accent', className)}
      onKeyDown={handleKeyDown}
      onClick={onActivate}
      {...props}
    >
      {children}
    </div>
  )
}
