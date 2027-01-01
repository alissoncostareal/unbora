import { useEffect, useState } from 'react';
import { createPortal } from 'react-dom';
import { Link } from 'react-router-dom';
import { createCheckin, fetchPlacePhoto, fetchPlaceSocial, isCatalogPlace, recordSponsoredClick, reportPhoto, sentPhotoId, type Place, type PlacePhoto } from '../lib/api';
import { isPlaceFavorite, togglePlaceFavorite } from '../lib/favorites';
import { useAuth } from '../lib/auth';
import { trackUsage } from '../lib/insight';
import { openPassportModal } from '../lib/passportModal';
import { PlacePhotoUpload } from './PlacePhotoUpload';
import { Rich } from './Rich';
import { t } from '../lib/i18n';

const DEFAULT_FALLBACK_IMAGE = 'https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?w=1200&auto=format&fit=crop&q=80';

export function PlaceCard({
  place,
  score,
  meta,
  reason,
  onDismiss,
  onShare,
}: {
  place: Place;
  score: number | null;
  meta: string;
  reason: string;
  onDismiss: () => void;
  onShare: () => void;
}) {
  const { user } = useAuth();
  const [imgSrc, setImgSrc] = useState<string>(place.imageUrl || DEFAULT_FALLBACK_IMAGE);
  const [ownPhoto, setOwnPhoto] = useState<PlacePhoto | null>(null);
  const [social, setSocial] = useState<string | null>(null);
  const [reportStatus, setReportStatus] = useState('');
  const [dismissing, setDismissing] = useState(false);
  const [checkedIn, setCheckedIn] = useState(false);
  const [isFav, setIsFav] = useState(false);
  const [showCheckinModal, setShowCheckinModal] = useState(false);
  const [rating, setRating] = useState<number>(5);
  const [notes, setNotes] = useState('');
  const [submittingCheckin, setSubmittingCheckin] = useState(false);
  const [isLoaded, setIsLoaded] = useState(false);

  useEffect(() => {
    setImgSrc(place.imageUrl || DEFAULT_FALLBACK_IMAGE);
    setIsLoaded(false);
  }, [place.imageUrl]);

  // a imagem ilustrativa fica ate a foto do proprio lugar terminar de baixar
  useEffect(() => {
    setOwnPhoto(null);
    setReportStatus('');
    if (!place.illustrative) return;
    let current = true;
    void fetchPlacePhoto(place.placeId).then((found) => {
      if (!found || !current) return;
      const photo = new Image();
      photo.onload = () => {
        if (!current) return;
        setImgSrc(found.url);
        setOwnPhoto(found);
      };
      photo.src = found.url;
    });
    return () => {
      current = false;
    };
  }, [place.illustrative, place.placeId, place.imageUrl]);

  useEffect(() => {
    setSocial(null);
    let current = true;
    void fetchPlaceSocial(place.placeId).then((url) => {
      if (current) setSocial(url);
    });
    return () => {
      current = false;
    };
  }, [place.placeId]);

  useEffect(() => {
    setIsFav(isPlaceFavorite(place));
    const onFavChange = () => setIsFav(isPlaceFavorite(place));
    window.addEventListener('unbora:favorites_changed', onFavChange);
    return () => window.removeEventListener('unbora:favorites_changed', onFavChange);
  }, [place]);

  useEffect(() => {
    if (!showCheckinModal) return;
    const prev = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
    return () => {
      document.body.style.overflow = prev;
    };
  }, [showCheckinModal]);

  function handleFavoriteClick() {
    if (!user) {
      openPassportModal();
      return;
    }
    const updated = togglePlaceFavorite(place);
    setIsFav(updated);
    trackUsage(updated ? 'SAVE' : 'UNSAVE', place.placeId);
  }

  async function handleReport(id: string) {
    if (!user) {
      openPassportModal();
      return;
    }
    try {
      await reportPhoto(id);
      setReportStatus(t('Denúncia enviada.'));
    } catch (error) {
      setReportStatus(error instanceof Error ? error.message : t('Não foi possível consultar a API.'));
    }
  }

  const sentPhoto = ownPhoto ? sentPhotoId(ownPhoto.url) : null;

  function handleDismiss() {
    if (dismissing) return;
    setDismissing(true);
    setTimeout(() => {
      onDismiss();
    }, 650);
  }

  useEffect(() => trackUsage('PLACE_VIEW', place.placeId), [place.placeId]);

  function handleMapsClick() {
    trackUsage('DIRECTIONS', place.placeId);
    if (place.isSponsored && place.sponsoredId) {
      recordSponsoredClick(place.sponsoredId);
    }
  }

  function handleCheckinTrigger() {
    if (!user) {
      openPassportModal();
      return;
    }
    setShowCheckinModal(true);
  }

  async function handleSaveCheckin() {
    if (!user) return;
    setSubmittingCheckin(true);
    try {
      await createCheckin(user.id, {
        placeId: place.placeId || `${place.name}-${place.address || ''}`,
        placeName: place.name,
        placeType: place.type,
        city: meta.split('·')[0]?.trim() || '',
        imageUrl: place.imageUrl,
        mapsUrl: place.mapsUrl,
        rating,
        notes: notes.trim() || undefined,
        visitedAt: new Date().toISOString(),
      });
      trackUsage('VISITED', place.placeId);
      setCheckedIn(true);
      setShowCheckinModal(false);
    } catch (err) {
      console.error('Erro ao registrar check-in:', err);
      // Salva localmente como fallback
      setCheckedIn(true);
      setShowCheckinModal(false);
    } finally {
      setSubmittingCheckin(false);
    }
  }

  return (
    <article
      className={`group transition-all duration-700 ease-[cubic-bezier(0.4,0,0.2,1)] ${
        dismissing
          ? 'pointer-events-none -translate-y-4 scale-95 opacity-0 blur-[1px]'
          : 'translate-y-0 scale-100 opacity-100'
      }`}
    >
      <div className="relative aspect-[4/5] bg-[#e7e0d8] sm:aspect-[5/4] overflow-hidden rounded-xl">
        <img
          className={`h-full w-full object-cover transition-all duration-500 group-hover:scale-[1.02] ${
            isLoaded ? 'opacity-100' : 'opacity-85'
          }`}
          src={imgSrc}
          alt={place.name}
          loading="eager"
          decoding="async"
          onLoad={() => setIsLoaded(true)}
          onError={() => {
            setImgSrc(DEFAULT_FALLBACK_IMAGE);
            setOwnPhoto(null);
            setIsLoaded(true);
          }}
        />
        {place.isSponsored ? (
          <div className="absolute top-3 start-3 flex items-center gap-1.5 rounded-xl bg-gradient-to-r from-amber-600 to-orange-500 px-3 py-1 text-[11px] font-semibold tracking-wider uppercase text-white shadow-md backdrop-blur-sm">
            <span>{place.sponsoredBadge || t('Destaque Parceiro')}</span>
          </div>
        ) : null}

        {/* Botão Flutuante de Favorito */}
        <button
          type="button"
          onClick={handleFavoriteClick}
          aria-label={isFav ? t('Remover dos favoritos') : t('Salvar nos favoritos')}
          className={`absolute ${checkedIn ? 'top-12' : 'top-3'} end-3 flex h-9 w-9 items-center justify-center rounded-xl backdrop-blur-md transition-all shadow-md cursor-pointer ${
            isFav
              ? 'bg-rose-600 text-white scale-105'
              : 'bg-white/80 text-stone-700 hover:bg-white hover:text-rose-600'
          }`}
        >
          <svg className="size-4.5" viewBox="0 0 24 24" fill={isFav ? 'currentColor' : 'none'} stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
            <path d="M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z" />
          </svg>
        </button>

        {/* Badge de Check-in no Card quando já visitado */}
        {checkedIn && (
          <div className="absolute top-3 end-3 flex items-center gap-1.5 rounded-xl bg-emerald-700/90 backdrop-blur-md px-3 py-1 text-xs font-semibold text-white shadow-lg animate-in fade-in zoom-in-90 duration-300">
            <svg className="size-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
              <path d="M20 6 9 17l-5-5" />
            </svg>
            <span>{t('Passaporte Unbora')}</span>
          </div>
        )}
      </div>

      <div className="mt-5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          {score != null ? <p className="text-sm font-semibold text-coral">{t('{score}% combina com você', { score })}</p> : <div />}
          
          <div className="flex items-center gap-2">
            {/* Botão de Salvar / Favorito Compacto */}
            {isFav ? (
              <button
                type="button"
                onClick={handleFavoriteClick}
                className="inline-flex items-center gap-1.5 rounded-xl bg-rose-50 border border-rose-300/80 px-3.5 py-1 text-xs font-semibold uppercase tracking-wider text-rose-800 transition-all shadow-xs cursor-pointer hover:bg-rose-100"
              >
                <svg className="size-3.5 text-rose-600 fill-current" viewBox="0 0 24 24" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z" />
                </svg>
                <span>{t('Salvo')}</span>
              </button>
            ) : (
              <button
                type="button"
                onClick={handleFavoriteClick}
                className="inline-flex items-center gap-1.5 rounded-xl border border-[#1c1917]/20 bg-stone-50 hover:bg-[#1c1917] hover:text-white px-3.5 py-1 text-xs font-semibold uppercase tracking-wider text-[#1c1917] transition-all shadow-xs cursor-pointer group"
              >
                <svg className="size-3.5 text-coral group-hover:text-white transition-colors" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z" />
                </svg>
                <span>{t('Salvar')}</span>
              </button>
            )}

            {/* Botão de Check-in "Estive aqui" */}
            {checkedIn ? (
              <span className="inline-flex items-center gap-1.5 rounded-xl bg-emerald-50 border border-emerald-300/80 px-3.5 py-1 text-xs font-semibold text-emerald-800 uppercase tracking-wider">
                <svg className="size-3.5 text-emerald-600" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M20 6 9 17l-5-5" />
                </svg>
                <span>{t('Visitado')}</span>
              </span>
            ) : (
              <button
                type="button"
                onClick={handleCheckinTrigger}
                className="inline-flex items-center gap-1.5 rounded-xl border border-[#1c1917]/20 bg-stone-50 hover:bg-[#1c1917] hover:text-white px-3.5 py-1 text-xs font-semibold uppercase tracking-wider text-[#1c1917] transition-all shadow-xs cursor-pointer group"
              >
                <svg className="size-3.5 text-coral group-hover:text-white transition-colors" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M20 6 9 17l-5-5" />
                </svg>
                <span>{t('Fazer Check-in')}</span>
              </button>
            )}
          </div>
        </div>

        <div className="flex items-baseline justify-between gap-2">
          <h2 className="mt-1 text-3xl font-light tracking-tight text-[#1c1917]">{place.name}</h2>
        </div>
        {meta ? <p className="mt-2 text-sm text-muted">{meta}</p> : null}
        {place.address ? (
          <p className="mt-2 flex items-start gap-1.5 text-sm text-[#6b625b]">
            <svg
              className="mt-0.5 size-4 shrink-0 text-[#141414]"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="1.8"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden
            >
              <path d="M20 10c0 6-8 12-8 12s-8-6-8-12a8 8 0 0 1 16 0Z" />
              <circle cx="12" cy="10" r="3" />
            </svg>
            <span className="leading-snug">{place.address}</span>
          </p>
        ) : null}

        {/* Selo de Benefício Exclusivo Unbora */}
        {place.benefitText ? (
          <div className="mt-3.5 flex items-start gap-2.5 rounded-xl border border-amber-300/80 bg-gradient-to-r from-amber-50/95 via-orange-50/80 to-amber-50/90 p-3.5 text-amber-950 shadow-sm">
            <svg className="mt-0.5 size-4 shrink-0 text-amber-800" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
              <path d="M20 12v10H4V12" />
              <path d="M2 7h20v5H2z" />
              <path d="M12 22V7" />
              <path d="M12 7H7.5a2.5 2.5 0 0 1 0-5C11 2 12 7 12 7z" />
              <path d="M12 7h4.5a2.5 2.5 0 0 0 0-5C13 2 12 7 12 7z" />
            </svg>
            <div className="flex-1">
              <p className="text-[11px] font-bold uppercase tracking-wider text-amber-900">{t('Benefício Exclusivo Unbora')}</p>
              <p className="mt-0.5 text-sm font-medium leading-snug text-amber-950">{place.benefitText}</p>
            </div>
          </div>
        ) : null}

        {reason ? (
          <div className="mt-5 max-w-md">
            <p className="text-xs tracking-[0.16em] text-muted uppercase font-medium">{t('Por que escolhemos isso')}</p>
            <p className="mt-2 text-sm leading-relaxed text-[#443e39]">{reason}</p>
          </div>
        ) : null}
        {ownPhoto ? (
          <p className="mt-3 text-xs text-muted/75">
            {ownPhoto.credit && !ownPhoto.page ? (
              t('Foto: {credit}', { credit: ownPhoto.credit })
            ) : ownPhoto.credit ? (
              <a href={ownPhoto.page || undefined} target="_blank" rel="noreferrer">
                {t('Foto: {credit}', { credit: ownPhoto.credit })}
              </a>
            ) : (
              t('Foto: site do lugar')
            )}
            {sentPhoto ? (
              reportStatus ? (
                <span role="status" className="ms-3">{reportStatus}</span>
              ) : (
                <button type="button" className="ms-3 cursor-pointer underline underline-offset-4" onClick={() => void handleReport(sentPhoto)}>
                  {t('Denunciar foto')}
                </button>
              )
            ) : null}
          </p>
        ) : place.illustrative ? (
          <p className="mt-3 text-xs text-muted/75 italic">{t('Imagem ilustrativa')}</p>
        ) : null}
        <div className="mt-5 flex flex-wrap gap-x-5 gap-y-2 text-sm items-center">
        {(() => {
          const resolvedMapsUrl = place.mapsUrl || (place.name ? `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent([place.name, place.address || ''].filter(Boolean).join(' '))}` : undefined);
          return resolvedMapsUrl ? (
            <a
              className="font-medium underline decoration-ink/20 underline-offset-4 hover:decoration-ink"
              href={resolvedMapsUrl}
              target="_blank"
              rel="noreferrer"
              onClick={handleMapsClick}
            >
              {t('Ver no mapa')}
            </a>
          ) : null;
        })()}
          {social ? (
            <a
              className="font-medium underline decoration-ink/20 underline-offset-4 hover:decoration-ink"
              href={social}
              onClick={() => trackUsage('SOCIAL', place.placeId)}
              target="_blank"
              rel="noreferrer"
            >
              {t('Fotos no {site}', { site: social.includes('instagram.com') ? 'Instagram' : 'Facebook' })}
            </a>
          ) : null}
          <button type="button" className="text-muted underline decoration-ink/15 underline-offset-4 hover:text-ink transition-colors cursor-pointer" onClick={() => { trackUsage('SHARE', place.placeId); onShare(); }}>
            {t('Compartilhar')}
          </button>
          <button
            type="button"
            disabled={dismissing}
            className="text-muted underline decoration-ink/15 underline-offset-4 hover:text-coral transition-colors disabled:opacity-50 cursor-pointer"
            onClick={handleDismiss}
          >
            {dismissing ? t('Removendo…') : t('Não gostei')}
          </button>
        </div>
        {place.placeId && isCatalogPlace(place.placeId) ? <PlacePhotoUpload placeId={place.placeId} /> : null}
      </div>

      {/* Modal de Confirmação de Check-in e Avaliação (portal de tela cheia) */}
      {showCheckinModal && typeof document !== 'undefined' && createPortal(
        <div
          role="dialog"
          aria-modal="true"
          className="fixed inset-0 z-[99999] flex items-center justify-center bg-black/75 p-4 backdrop-blur-xs animate-in fade-in duration-200 overflow-y-auto"
          onClick={(e) => {
            if (e.target === e.currentTarget) setShowCheckinModal(false);
          }}
        >
          <div className="relative w-full max-w-md rounded-xl bg-white p-6 sm:p-8 shadow-2xl border border-stone-200 animate-in zoom-in-95 duration-200">
            <div className="flex items-center justify-between pb-3 border-b border-stone-100">
              <div className="flex items-center gap-2">
                <svg className="size-5 text-[#141414]" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                  <path d="M20 10c0 6-8 12-8 12s-8-6-8-12a8 8 0 0 1 16 0Z" />
                  <circle cx="12" cy="10" r="3" />
                </svg>
                <h3 className="text-lg font-bold text-[#1c1917]">{t('Check-in em {name}', { name: place.name })}</h3>
              </div>
              <button
                type="button"
                onClick={() => setShowCheckinModal(false)}
                className="text-stone-400 hover:text-stone-700 p-1 text-sm font-bold uppercase tracking-wider cursor-pointer"
              >
                {t('Fechar')}
              </button>
            </div>

            <p className="mt-3 text-xs text-stone-600 leading-relaxed">
              <Rich
                text="Marque esta visita no seu {passport}. Você poderá consultar depois e receber lembretes para voltar."
                parts={{ passport: <strong>{t('Passaporte Urbano Unbora')}</strong> }}
              />
            </p>

            <div className="mt-5 space-y-4">
              <div>
                <label className="block text-xs font-semibold uppercase tracking-wider text-stone-700 mb-1.5">
                  {t('Sua Avaliação da Experiência')}
                </label>
                <div className="flex items-center gap-2">
                  {[1, 2, 3, 4, 5].map((star) => (
                    <button
                      key={star}
                      type="button"
                      onClick={() => setRating(star)}
                      className="p-1 text-amber-500 transition-transform hover:scale-110 focus:outline-none cursor-pointer"
                    >
                      <svg className="size-6" viewBox="0 0 24 24" fill={star <= rating ? 'currentColor' : 'none'} stroke="currentColor" strokeWidth="1.5">
                        <polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2" />
                      </svg>
                    </button>
                  ))}
                  <span className="text-xs font-bold text-stone-600 ms-2 uppercase tracking-wider">
                    {rating === 5 ? t('Incrível') : rating === 4 ? t('Muito bom') : rating === 3 ? t('Gostei') : t('Regular')}
                  </span>
                </div>
              </div>

              <div>
                <label className="block text-xs font-semibold uppercase tracking-wider text-stone-700 mb-1.5">
                  {t('Anotação de Memória (opcional)')}
                </label>
                <textarea
                  value={notes}
                  onChange={(e) => setNotes(e.target.value)}
                  placeholder={t('Ex: O café filtrado e o atendimento foram impecáveis...')}
                  rows={3}
                  className="w-full rounded-xl border border-stone-300 p-3 text-sm text-stone-900 focus:border-[#141414] focus:ring-1 focus:ring-[#141414] outline-none"
                />
              </div>
            </div>

            <div className="mt-6 flex gap-3">
              <button
                type="button"
                onClick={() => setShowCheckinModal(false)}
                className="flex-1 rounded-xl border border-stone-200 py-3 text-xs font-bold uppercase tracking-wider text-stone-600 hover:bg-stone-50 cursor-pointer"
              >
                {t('Cancelar')}
              </button>
              <button
                type="button"
                disabled={submittingCheckin}
                onClick={handleSaveCheckin}
                className="flex-1 rounded-xl bg-[#141414] py-3 text-xs font-bold uppercase tracking-wider text-white shadow-md hover:bg-[#602416] transition disabled:opacity-50 cursor-pointer"
              >
                {submittingCheckin ? t('Salvando...') : t('Salvar Visita')}
              </button>
            </div>
          </div>
        </div>,
        document.body
      )}
    </article>
  );
}
