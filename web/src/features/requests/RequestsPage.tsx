import React, { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import client from '../../api/client'
import { requestsApi } from '../../api/requestsApi'
import PosterCard from '../../components/PosterCard'
import TitlePreviewModal from '../catalog/TitlePreviewModal'
import ConfirmDialog from '../../components/ConfirmDialog'
import type { TitleCard } from '../../api/catalogApi'

export default function RequestsPage() {
  const { t } = useTranslation()
  const [titles, setTitles] = useState<TitleCard[]>([])
  const [loading, setLoading] = useState(true)
  const [preview, setPreview] = useState<TitleCard | null>(null)
  const [removing, setRemoving] = useState<TitleCard | null>(null)

  useEffect(() => {
    client.get('/catalog/requested', { validateStatus: (s) => s < 500 })
      .then(res => { if (res.status === 200) setTitles(res.data as TitleCard[]) })
      .finally(() => setLoading(false))
  }, [])

  const remove = async (id: number) => {
    await requestsApi.remove(id)
    setTitles(current => current.filter(title => title.id !== id))
  }

  return (
    <div className="min-h-screen bg-cinema-bg px-6 md:px-10 pt-8 pb-20">
      <h1 className="text-2xl font-bold text-white mb-6">{t('requests.title')}</h1>

      {loading ? (
        <div className="grid grid-cols-3 sm:grid-cols-4 md:grid-cols-5 lg:grid-cols-6 xl:grid-cols-8 gap-4">
          {Array.from({ length: 8 }).map((_, i) => (
            <div key={i} className="poster-card rounded-lg skeleton" />
          ))}
        </div>
      ) : titles.length === 0 ? (
        <div className="text-center py-20 text-cinema-muted">
          <div className="text-5xl mb-4">📋</div>
          <p>{t('requests.empty')}</p>
        </div>
      ) : (
        <div className="grid grid-cols-3 sm:grid-cols-4 md:grid-cols-5 lg:grid-cols-6 xl:grid-cols-8 gap-4">
          {titles.map(title => (
            <div key={title.id ?? title.externalId} className="flex flex-col gap-2">
              <PosterCard title={title} onPreview={setPreview} className="!w-full" />
              {title.id !== null && (
                <button type="button" onClick={() => setRemoving(title)} data-focusable="true"
                  aria-label={`${t('requests.remove')}: ${title.title}`}
                  className="bg-cinema-surface border border-cinema-border text-cinema-muted hover:text-white hover:border-white rounded-lg py-1.5 text-sm transition">
                  {t('requests.remove')}
                </button>
              )}
            </div>
          ))}
        </div>
      )}

      {removing && (
        <ConfirmDialog
          message={t('requests.confirmRemove', { title: removing.title })}
          confirm={t('requests.remove')}
          onConfirm={() => { remove(removing.id!); setRemoving(null) }}
          onCancel={() => setRemoving(null)}
        />
      )}

      {preview && (
        <TitlePreviewModal
          title={preview}
          onClose={() => setPreview(null)}
          onRequestSuccess={() => setPreview(null)}
        />
      )}
    </div>
  )
}
