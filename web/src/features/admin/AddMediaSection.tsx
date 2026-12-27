import React, { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { formatSize, ImportableFile, mediaApi, MediaKind } from '../../api/mediaApi'
import { errorText } from './errorText'
import { card, input, primary, secondary } from './styles'

export default function AddMediaSection({ onChanged }: { onChanged: () => void }) {
  const { t } = useTranslation()
  const [kind, setKind] = useState<MediaKind>('movie')
  const [show, setShow] = useState('')
  const [folder, setFolder] = useState('')
  const [found, setFound] = useState<ImportableFile[] | null>(null)
  const [selected, setSelected] = useState<string[]>([])
  const [progress, setProgress] = useState('')
  const [message, setMessage] = useState<{ ok: boolean; text: string } | null>(null)
  const [busy, setBusy] = useState(false)

  const needsShow = kind === 'series' && !show.trim()

  const run = async (action: () => Promise<void>) => {
    setBusy(true)
    setMessage(null)
    try {
      await action()
      setMessage({ ok: true, text: t('media.added') })
    } catch (error) {
      setMessage({ ok: false, text: errorText(t, error) })
    }
    setProgress('')
    setBusy(false)
    onChanged()
  }

  const look = async () => {
    const res = await mediaApi.importable()
    setFolder(res.data.folder)
    setFound(res.data.files)
    setSelected([])
  }

  const upload = (event: React.ChangeEvent<HTMLInputElement>) => {
    const files = Array.from(event.target.files || [])
    event.target.value = ''
    if (files.length === 0) return
    run(async () => {
      for (const file of files) {
        setProgress(`${file.name} — 0%`)
        await mediaApi.upload(file, kind, show, percent => setProgress(`${file.name} — ${percent}%`))
      }
    })
  }

  const addSelected = () => run(async () => {
    await mediaApi.importFiles(selected, kind, show)
    await look()
  })

  return (
    <section className={card}>
      <h2 className="font-semibold text-white mb-4">{t('media.add')}</h2>

      <div className="flex flex-wrap gap-2 mb-4">
        {(['movie', 'series'] as MediaKind[]).map(value => (
          <button key={value} type="button" aria-pressed={kind === value} onClick={() => setKind(value)}
            className={kind === value ? primary : secondary}>
            {t(`media.kind.${value}`)}
          </button>
        ))}
        {kind === 'series' && (
          <input type="text" value={show} onChange={e => setShow(e.target.value)}
            aria-label={t('media.showName')} placeholder={t('media.showName')} className={`${input} flex-1 min-w-0`} />
        )}
      </div>

      <div className="flex flex-wrap gap-2 items-center">
        <label className={`${secondary} cursor-pointer ${busy || needsShow ? 'opacity-50' : ''}`}>
          {t('media.upload')}
          <input type="file" multiple accept="video/*,.mkv,.avi,.ts" disabled={busy || needsShow}
            onChange={upload} className="sr-only" />
        </label>
        <button type="button" disabled={busy} onClick={() => look().catch(e => setMessage({ ok: false, text: errorText(t, e) }))}
          className={secondary}>
          {t('media.fromFolder')}
        </button>
      </div>

      {needsShow && <p className="text-cinema-muted text-sm mt-3">{t('media.errors.SHOW_REQUIRED')}</p>}
      {progress && <p className="text-white text-sm mt-3 break-all" role="status">{progress}</p>}
      {message && (
        <p role="alert" className={`text-sm mt-3 ${message.ok ? 'text-green-400' : 'text-red-400'}`}>{message.text}</p>
      )}

      {found && (
        <div className="mt-4">
          <p className="text-cinema-muted text-xs mb-2 break-all">{folder}</p>
          {found.length === 0 ? (
            <p className="text-cinema-muted text-sm">{t('media.folderEmpty')}</p>
          ) : (
            <>
              <ul className="max-h-72 overflow-y-auto mb-3">
                {found.map(file => (
                  <li key={file.path}>
                    <label className="flex items-center gap-3 py-2 border-b border-cinema-border text-sm">
                      <input type="checkbox" disabled={file.added} checked={file.added || selected.includes(file.path)}
                        onChange={e => setSelected(current => e.target.checked
                          ? current.concat(file.path)
                          : current.filter(p => p !== file.path))} />
                      <span className={`flex-1 break-all ${file.added ? 'text-cinema-muted' : 'text-white'}`}>{file.path}</span>
                      <span className="text-cinema-muted whitespace-nowrap">{formatSize(file.size)}</span>
                    </label>
                  </li>
                ))}
              </ul>
              <button type="button" disabled={busy || needsShow || selected.length === 0} onClick={addSelected} className={primary}>
                {t('media.addSelected', { count: selected.length })}
              </button>
              <p className="text-cinema-muted text-xs mt-2">{t('media.folderInfo')}</p>
            </>
          )}
        </div>
      )}
    </section>
  )
}
