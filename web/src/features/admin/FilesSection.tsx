import React, { useState } from 'react'
import { Link } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { formatSize, MediaFileItem, mediaApi } from '../../api/mediaApi'
import IdentifyDialog from './IdentifyDialog'
import { errorText } from './errorText'
import { card, danger, input, primary, secondary } from './styles'

export default function FilesSection({ files, onChanged }: { files: MediaFileItem[]; onChanged: () => void }) {
  const { t } = useTranslation()
  const [filter, setFilter] = useState('')
  const [onlyUnmatched, setOnlyUnmatched] = useState(false)
  const [identifying, setIdentifying] = useState<MediaFileItem | null>(null)
  const [confirming, setConfirming] = useState<number | null>(null)
  const [problem, setProblem] = useState('')

  const shown = files.filter(file =>
    (!onlyUnmatched || !file.titleName) &&
    `${file.name} ${file.titleName || ''}`.toLowerCase().indexOf(filter.toLowerCase()) !== -1)

  const remove = async (id: number) => {
    setProblem('')
    try {
      await mediaApi.remove(id)
    } catch (error) {
      setProblem(errorText(t, error))
    }
    setConfirming(null)
    onChanged()
  }

  const label = (file: MediaFileItem) => {
    if (!file.titleName) return t('media.unidentified')
    if (file.season === undefined) return file.titleName
    return `${file.titleName} · S${file.season}E${file.episode}`
  }

  return (
    <section className={card}>
      <h2 className="font-semibold text-white mb-4">{t('media.files')} ({files.length})</h2>

      <div className="flex flex-wrap gap-2 mb-3">
        <input type="text" value={filter} onChange={e => setFilter(e.target.value)}
          aria-label={t('media.filter')} placeholder={t('media.filter')} className={`${input} flex-1 min-w-0`} />
        <button type="button" aria-pressed={onlyUnmatched} onClick={() => setOnlyUnmatched(v => !v)}
          className={onlyUnmatched ? primary : secondary}>
          {t('media.onlyUnidentified')}
        </button>
      </div>

      {problem && <p role="alert" className="text-red-400 text-sm mb-3">{problem}</p>}
      {shown.length === 0 && <p className="text-cinema-muted text-sm">{t('media.noFiles')}</p>}

      <ul>
        {shown.map(file => (
          <li key={file.id} className="py-3 border-b border-cinema-border last:border-0">
            <p className={`text-sm font-semibold ${file.titleName ? 'text-white' : 'text-yellow-300'}`}>{label(file)}</p>
            <p className="text-cinema-muted text-xs break-all" title={file.folder}>
              {file.name} · {formatSize(file.size || 0)}
              {file.status === 'FAILED' && <span className="text-red-400"> · {t('media.unreadable')}</span>}
            </p>
            <div className="flex flex-wrap gap-2 mt-2">
              <Link to={`/watch/${file.id}`} className={primary}>{t('action.play')}</Link>
              <button type="button" onClick={() => setIdentifying(file)} className={secondary}>{t('media.identify')}</button>
              {confirming === file.id ? (
                <>
                  <button type="button" onClick={() => remove(file.id)} className={danger}>{t('media.confirmDelete')}</button>
                  <button type="button" onClick={() => setConfirming(null)} className={secondary}>{t('media.cancel')}</button>
                </>
              ) : (
                <button type="button" onClick={() => setConfirming(file.id)} className={danger}>{t('media.delete')}</button>
              )}
            </div>
            {confirming === file.id && <p className="text-red-400 text-xs mt-2">{t('media.deleteWarning')}</p>}
          </li>
        ))}
      </ul>

      {identifying && (
        <IdentifyDialog file={identifying} onClose={() => setIdentifying(null)}
          onDone={() => { setIdentifying(null); onChanged() }} />
      )}
    </section>
  )
}
