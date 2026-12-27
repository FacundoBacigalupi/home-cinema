import React from 'react'
import { useTranslation } from 'react-i18next'

function randomTopic() {
  const bytes = window.crypto.getRandomValues(new Uint8Array(12))
  return 'homecinema-' + Array.from(bytes, b => `0${b.toString(16)}`.slice(-2)).join('')
}

export default function NotificationsSection({ topic, onSave }: {
  topic: string
  onSave: (topic: string) => Promise<void>
}) {
  const { t } = useTranslation()
  return (
    <section className="bg-cinema-surface rounded-2xl p-6 mb-4">
      <h2 className="font-semibold text-white mb-2">{t('notifications.title')}</h2>
      <p className="text-cinema-muted text-sm mb-4">{t('notifications.info')}</p>
      {topic && (
        <>
          <p className="text-cinema-muted text-sm mb-2">{t('notifications.how')}</p>
          <p className="text-white font-mono text-sm break-all mb-1">{topic}</p>
          <a href={`https://ntfy.sh/${topic}`} target="_blank" rel="noreferrer"
            className="block text-sm text-cinema-muted underline break-all mb-4">https://ntfy.sh/{topic}</a>
        </>
      )}
      <button type="button" onClick={() => onSave(topic ? '' : randomTopic())}
        className="bg-cinema-accent hover:bg-cinema-accent-hover text-white font-semibold px-4 py-2 rounded-lg text-sm transition">
        {topic ? t('notifications.disable') : t('notifications.enable')}
      </button>
    </section>
  )
}
