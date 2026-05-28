import React, { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { requestsApi } from '../../api/requestsApi'
import type { TitleCard } from '../../api/catalogApi'

interface Props {
  title: TitleCard
  onClose: () => void
  onSuccess: () => void
}

export default function RequestModal({ title, onClose, onSuccess }: Props) {
  const { t } = useTranslation()
  const [note, setNote] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')

  const handleSubmit = async () => {
    setLoading(true)
    setError('')
    try {
      await requestsApi.createRequest(title.externalId, title.type, title.title, note)
      onSuccess()
    } catch (e: any) {
      const msg = e.response?.data?.message
      setError(msg || t('error.generic'))
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="fixed inset-0 bg-black/80 z-50 flex items-center justify-center px-4" onClick={onClose}>
      <div className="bg-cinema-surface rounded-2xl p-6 max-w-md w-full shadow-2xl" onClick={e => e.stopPropagation()}>
        <h2 className="text-xl font-bold text-white mb-2">{t('action.request')}</h2>
        <p className="text-cinema-muted text-sm mb-4">{title.title}</p>
        {error && <div className="bg-red-900/40 border border-red-700 text-red-300 text-sm px-3 py-2 rounded mb-4">{error}</div>}
        <textarea
          value={note}
          onChange={e => setNote(e.target.value)}
          placeholder={t('requests.requestNote')}
          rows={3}
          className="w-full bg-cinema-card border border-cinema-border text-white rounded-lg px-4 py-3 mb-4 focus:outline-none focus:ring-2 focus:ring-cinema-accent resize-none"
        />
        <div className="flex gap-3">
          <button onClick={onClose} className="flex-1 border border-cinema-border text-cinema-muted py-2.5 rounded-lg hover:border-white hover:text-white transition">
            {t('action.cancel')}
          </button>
          <button onClick={handleSubmit} disabled={loading}
            className="flex-1 bg-cinema-accent hover:bg-cinema-accent-hover disabled:opacity-50 text-white font-bold py-2.5 rounded-lg transition">
            {loading ? t('common.loading') : t('action.request')}
          </button>
        </div>
      </div>
    </div>
  )
}
