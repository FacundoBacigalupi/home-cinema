import React, { useEffect, useRef } from 'react'
import { useTranslation } from 'react-i18next'

interface Props {
  message: string
  /** What the button that goes ahead says. */
  confirm: string
  onConfirm: () => void
  onCancel: () => void
}

/** Asks before something that cannot be undone. The remote starts on Cancel. */
export default function ConfirmDialog({ message, confirm, onConfirm, onCancel }: Props) {
  const { t } = useTranslation()
  const cancel = useRef<HTMLButtonElement>(null)

  useEffect(() => {
    const opener = document.activeElement as HTMLElement | null
    cancel.current?.focus()
    return () => { if (opener && document.contains(opener)) opener.focus() }
  }, [])

  useEffect(() => {
    const handler = (e: KeyboardEvent) => { if (e.key === 'Escape') onCancel() }
    document.addEventListener('keydown', handler)
    return () => document.removeEventListener('keydown', handler)
  }, [onCancel])

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 px-4" onClick={onCancel}>
      <div role="dialog" aria-label={message} className="w-full max-w-md rounded-2xl bg-cinema-surface p-6 shadow-2xl"
        onClick={e => e.stopPropagation()}>
        <p className="text-white text-lg mb-6">{message}</p>
        <div className="flex gap-4">
          <button ref={cancel} type="button" onClick={onCancel}
            className="flex-1 rounded-lg border border-cinema-border py-2.5 text-white hover:border-white">
            {t('action.cancel')}
          </button>
          <button type="button" onClick={onConfirm}
            className="flex-1 rounded-lg bg-cinema-accent py-2.5 font-bold text-white hover:bg-cinema-accent-hover">
            {confirm}
          </button>
        </div>
      </div>
    </div>
  )
}
