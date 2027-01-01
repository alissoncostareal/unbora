import { useEffect, useRef, useState, type ChangeEvent } from 'react';
import { photoUploadOpen, sendPlacePhoto } from '../lib/api';
import { useAuth } from '../lib/auth';
import { t } from '../lib/i18n';
import { openPassportModal } from '../lib/passportModal';
import { shrinkPhoto } from '../lib/photoUpload';

const LINK = 'cursor-pointer font-medium underline decoration-ink/20 underline-offset-4 hover:decoration-ink disabled:opacity-50';

/** Quem tem conta manda uma foto do lugar; ela so aparece depois que a equipe aprova. */
export function PlacePhotoUpload({ placeId }: { placeId: string }) {
  const { user } = useAuth();
  const input = useRef<HTMLInputElement>(null);
  const [available, setAvailable] = useState(false);
  const [asking, setAsking] = useState(false);
  const [sending, setSending] = useState(false);
  const [message, setMessage] = useState('');

  useEffect(() => {
    let current = true;
    void photoUploadOpen().then((open) => {
      if (current) setAvailable(open);
    });
    return () => {
      current = false;
    };
  }, []);

  useEffect(() => {
    setAsking(false);
    setMessage('');
  }, [placeId]);

  if (!available) return null;

  function start() {
    if (!user) {
      openPassportModal();
      return;
    }
    setMessage('');
    setAsking(true);
  }

  async function send(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    // limpa para a mesma foto poder ser escolhida de novo depois de um erro
    event.target.value = '';
    if (!file) return;
    setSending(true);
    setMessage('');
    try {
      await sendPlacePhoto(placeId, await shrinkPhoto(file));
      setAsking(false);
      setMessage(t('Foto enviada. Ela aparece aqui depois da aprovação.'));
    } catch (error) {
      setMessage(error instanceof Error ? error.message : t('Não foi possível consultar a API.'));
    } finally {
      setSending(false);
    }
  }

  return (
    <div className="mt-4 text-sm">
      {asking ? (
        <>
          <p className="max-w-md leading-relaxed text-muted">
            {t('Envie só foto sua e deste lugar. Ela aparece com o seu primeiro nome depois que a equipe aprovar.')}
          </p>
          <button type="button" className={`mt-2 ${LINK}`} disabled={sending} onClick={() => input.current?.click()}>
            {sending ? t('Enviando foto…') : t('Escolher foto')}
          </button>
          <input ref={input} type="file" accept="image/*" className="hidden" onChange={send} />
        </>
      ) : (
        <button type="button" className={LINK} onClick={start}>
          {t('Enviar foto do lugar')}
        </button>
      )}
      <p role="status" className="mt-2 text-muted">{message}</p>
    </div>
  );
}
