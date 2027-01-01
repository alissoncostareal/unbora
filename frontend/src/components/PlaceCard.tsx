import { useEffect, useId, useRef, useState } from 'react';
import { createCheckin, fetchPlacePhoto, fetchPlaceSocial, isCatalogPlace, recordSponsoredClick, reportPhoto, sentPhotoId, type Place, type PlacePhoto } from '../lib/api';
import { isPlaceFavorite, togglePlaceFavorite } from '../lib/favorites';
import { useAuth } from '../lib/auth';
import { trackUsage } from '../lib/insight';
import { openPassportModal } from '../lib/passportModal';
import { PlacePhotoUpload } from './PlacePhotoUpload';
import { Rich } from './Rich';
import './page.css';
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
  const checkinDialog = useRef<HTMLDialogElement>(null);
  const checkinTitle = useId();
  const [checkinError, setCheckinError] = useState('');
  const [rating, setRating] = useState<number>(5);
  const [notes, setNotes] = useState('');
  const [submittingCheckin, setSubmittingCheckin] = useState(false);

  useEffect(() => {
    setImgSrc(place.imageUrl || DEFAULT_FALLBACK_IMAGE);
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
    setCheckinError('');
    checkinDialog.current?.showModal();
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
      checkinDialog.current?.close();
    } catch (err) {
      setCheckinError(err instanceof Error ? err.message : t('Não foi possível consultar a API.'));
    } finally {
      setSubmittingCheckin(false);
    }
  }

  const mapsUrl = place.mapsUrl || `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent([place.name, place.address].filter(Boolean).join(' '))}`;

  return (
    <article className={`transition duration-500 ${dismissing ? 'pointer-events-none -translate-y-3 opacity-0' : ''}`}>
      <div className="spot-photo">
        <img
          src={imgSrc}
          alt={place.name}
          decoding="async"
          onError={() => {
            setImgSrc(DEFAULT_FALLBACK_IMAGE);
            setOwnPhoto(null);
          }}
        />
        {place.isSponsored ? <span className="spot-ad">{t('Patrocinado')}</span> : null}
      </div>
      {ownPhoto ? (
        <p className="spot-credit">
          {ownPhoto.credit && ownPhoto.page ? (
            <a href={ownPhoto.page} target="_blank" rel="noreferrer">{t('Foto: {credit}', { credit: ownPhoto.credit })}</a>
          ) : ownPhoto.credit ? t('Foto: {credit}', { credit: ownPhoto.credit }) : t('Foto: site do lugar')}
          {sentPhoto && !reportStatus ? <button type="button" className="link is-soft ms-3" onClick={() => void handleReport(sentPhoto)}>{t('Denunciar foto')}</button> : null}
          {reportStatus ? <span role="status" className="ms-3">{reportStatus}</span> : null}
        </p>
      ) : place.illustrative ? <p className="spot-credit">{t('Imagem ilustrativa')}</p> : null}

      <div className="spot-head">
        <h2>{place.name}</h2>
        <button type="button" className="spot-heart" aria-pressed={isFav} onClick={handleFavoriteClick} aria-label={isFav ? t('Remover dos favoritos') : t('Salvar nos favoritos')}>
          <svg viewBox="0 0 24 24" aria-hidden><path d="M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z" /></svg>
        </button>
      </div>
      {meta ? <p className="spot-meta">{meta}</p> : null}
      {place.address ? <p className="spot-meta">{place.address}</p> : null}
      {score != null ? <p className="mt-3 font-semibold">{t('{score}% combina com você', { score })}</p> : null}
      {reason ? <p className="spot-why">{reason}</p> : null}
      {place.benefitText ? <p className="spot-perk"><b>{t('Benefício Exclusivo Unbora')}</b>{place.benefitText}</p> : null}

      <div className="spot-acts">
        <a className="btn is-small" href={mapsUrl} target="_blank" rel="noreferrer" onClick={handleMapsClick}>{t('Ver no mapa')}</a>
        {checkedIn ? <span className="font-semibold text-open">{t('Visitado')}</span> : <button type="button" className="btn is-quiet is-small" onClick={handleCheckinTrigger}>{t('Fazer Check-in')}</button>}
        {social ? (
          <a className="link" href={social} onClick={() => trackUsage('SOCIAL', place.placeId)} target="_blank" rel="noreferrer">
            {t('Fotos no {site}', { site: social.includes('instagram.com') ? 'Instagram' : 'Facebook' })}
          </a>
        ) : null}
        <button type="button" className="link is-soft" onClick={() => { trackUsage('SHARE', place.placeId); onShare(); }}>{t('Compartilhar')}</button>
        <button type="button" className="link is-soft" disabled={dismissing} onClick={handleDismiss}>{dismissing ? t('Removendo…') : t('Não gostei')}</button>
      </div>
      {place.placeId && isCatalogPlace(place.placeId) ? <PlacePhotoUpload placeId={place.placeId} /> : null}

      <dialog
        ref={checkinDialog}
        className="pg-dialog"
        aria-labelledby={checkinTitle}
        onClick={(event) => { if (event.target === event.currentTarget) event.currentTarget.close(); }}
      >
        <h3 id={checkinTitle} className="text-2xl">{t('Check-in em {name}', { name: place.name })}</h3>
        <p className="mt-3 leading-relaxed text-muted">
          <Rich
            text="Marque esta visita no seu {passport}. Você poderá consultar depois e receber lembretes para voltar."
            parts={{ passport: <strong>{t('Passaporte Urbano Unbora')}</strong> }}
          />
        </p>
        <div className="pg-form">
          <div className="field-label">
            {t('Sua Avaliação da Experiência')}
            <div className="spot-stars">
              {[1, 2, 3, 4, 5].map((star) => (
                <button key={star} type="button" aria-pressed={star <= rating} aria-label={t('Sua nota: {rating} de 5', { rating: star })} onClick={() => setRating(star)}>
                  <svg viewBox="0 0 24 24" aria-hidden><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2" /></svg>
                </button>
              ))}
            </div>
          </div>
          <label className="field-label">
            {t('Anotação de Memória (opcional)')}
            <textarea className="field" rows={3} value={notes} onChange={(event) => setNotes(event.target.value)} placeholder={t('Ex: O café filtrado e o atendimento foram impecáveis...')} />
          </label>
          {checkinError ? <p className="pg-error" role="alert">{checkinError}</p> : null}
        </div>
        <div className="pg-acts">
          <button type="button" className="btn" disabled={submittingCheckin} onClick={handleSaveCheckin}>{submittingCheckin ? t('Salvando...') : t('Salvar Visita')}</button>
          <button type="button" className="btn is-quiet" onClick={() => checkinDialog.current?.close()}>{t('Cancelar')}</button>
        </div>
      </dialog>
    </article>
  );
}
