import React, { useEffect, useState, useCallback } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router-dom'
import { catalogApi, type HomeData, type TitleCard } from '../../api/catalogApi'
import HeroBanner from '../../components/HeroBanner'
import HorizontalRow from '../../components/HorizontalRow'
import ContinueWatchingRow from './ContinueWatchingRow'
import TitlePreviewModal from './TitlePreviewModal'

export default function HomePage() {
  const { t, i18n } = useTranslation()
  const navigate = useNavigate()
  const [homeData, setHomeData] = useState<HomeData>({})
  const [loading, setLoading] = useState(true)
  const [hero, setHero] = useState<TitleCard | null>(null)
  const [previewTitle, setPreviewTitle] = useState<TitleCard | null>(null)

  const fetchHome = useCallback(async () => {
    try {
      const res = await catalogApi.getHome(i18n.language === 'es' ? 'es-ES' : 'en-US')
      const data = res.data
      setHomeData(data)
      const heroSource = [data.trendingMovies, data.popularMovies, data.trendingSeries, data.availableMovies, data.availableSeries]
        .find(arr => arr && arr.length > 0) || []
      if (heroSource.length > 0) {
        setHero(heroSource[Math.floor(Math.random() * Math.min(5, heroSource.length))])
      }
    } catch (err) {
      console.error('Failed to load home', err)
    } finally {
      setLoading(false)
    }
  }, [i18n.language])

  useEffect(() => { fetchHome() }, [fetchHome])

  const sections = [
    { key: 'availableMovies',  label: t('home.availableMovies'),  items: homeData.availableMovies  || [] },
    { key: 'availableSeries',  label: t('home.availableSeries'),  items: homeData.availableSeries  || [] },
    { key: 'trendingMovies',   label: t('home.trendingMovies'),   items: homeData.trendingMovies   || [] },
    { key: 'trendingSeries',   label: t('home.trendingSeries'),   items: homeData.trendingSeries   || [] },
    { key: 'newMovies',        label: t('home.newMovies'),        items: homeData.newMovies        || [] },
    { key: 'newSeries',        label: t('home.newSeries'),        items: homeData.newSeries        || [] },
    { key: 'popularMovies',    label: t('home.popularMovies'),    items: homeData.popularMovies    || [] },
    { key: 'popularSeries',    label: t('home.popularSeries'),    items: homeData.popularSeries    || [] },
    { key: 'actionMovies',     label: t('home.actionMovies'),     items: homeData.actionMovies     || [] },
    { key: 'comedyMovies',     label: t('home.comedyMovies'),     items: homeData.comedyMovies     || [] },
    { key: 'scifiMovies',      label: t('home.scifiMovies'),      items: homeData.scifiMovies      || [] },
    { key: 'horrorMovies',     label: t('home.horrorMovies'),     items: homeData.horrorMovies     || [] },
    { key: 'thrillerMovies',   label: t('home.thrillerMovies'),   items: homeData.thrillerMovies   || [] },
    { key: 'dramaSeries',      label: t('home.dramaSeries'),      items: homeData.dramaSeries      || [] },
    { key: 'animeSeries',      label: t('home.animeSeries'),      items: homeData.animeSeries      || [] },
    { key: 'crimeSeries',      label: t('home.crimeSeries'),      items: homeData.crimeSeries      || [] },
    { key: 'topUruguay',       label: t('home.topUruguay'),       items: homeData.topUruguay       || [] },
    { key: 'topUruguayTv',     label: t('home.topUruguayTv'),     items: homeData.topUruguayTv     || [] },
    { key: 'upcomingMovies',   label: t('home.upcomingMovies'),   items: homeData.upcomingMovies   || [] },
    { key: 'upcomingSeries',   label: t('home.upcomingSeries'),   items: homeData.upcomingSeries   || [] },
    { key: 'requestedByUsers', label: t('home.requestedByUsers'), items: homeData.requestedByUsers || [] },
  ]

  return (
    <div className="min-h-screen bg-cinema-bg">
      {hero && <HeroBanner title={hero} onRequest={() => setPreviewTitle(hero)} />}
      {!hero && loading && <div className="w-full h-[60vh] skeleton" />}

      <div className="py-6 -mt-8 relative z-10">
        <ContinueWatchingRow />
        {sections.map(s => (
          <HorizontalRow
            key={s.key}
            title={s.label}
            items={s.items}
            loading={loading && s.items.length === 0}
            onPreview={setPreviewTitle}
          />
        ))}

        {!loading && sections.every(s => s.items.length === 0) && (
          <div className="text-center py-20 text-cinema-muted">
            <div className="text-6xl mb-4">🎬</div>
            <p className="text-lg">{t('home.emptyLibrary')}</p>
          </div>
        )}
      </div>

      {previewTitle && (
        <TitlePreviewModal
          title={previewTitle}
          onClose={() => setPreviewTitle(null)}
          onRequestSuccess={() => {
            setPreviewTitle(null)
            fetchHome()
          }}
        />
      )}
    </div>
  )
}
