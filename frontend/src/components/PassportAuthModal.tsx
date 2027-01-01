import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { OPEN_PASSPORT_MODAL_EVENT, CLOSE_PASSPORT_MODAL_EVENT } from '../lib/passportModal';
import { t } from '../lib/i18n';
import './account.css';

interface PassportAuthModalProps {
  isOpen?: boolean;
  onClose?: () => void;
}

export function PassportAuthModal({ isOpen: controlledIsOpen, onClose }: PassportAuthModalProps) {
  const [internalOpen, setInternalOpen] = useState(false);

  const dialog = useRef<HTMLDialogElement>(null);
  const isControlled = typeof controlledIsOpen === 'boolean';
  const open = isControlled ? controlledIsOpen : internalOpen;

  const handleClose = () => {
    if (onClose) {
      onClose();
    }
    if (!isControlled) {
      setInternalOpen(false);
    }
  };

  useEffect(() => {
    const handleGlobalOpen = () => {
      setInternalOpen(true);
    };
    const handleGlobalClose = () => {
      setInternalOpen(false);
    };

    window.addEventListener(OPEN_PASSPORT_MODAL_EVENT, handleGlobalOpen);
    window.addEventListener(CLOSE_PASSPORT_MODAL_EVENT, handleGlobalClose);

    return () => {
      window.removeEventListener(OPEN_PASSPORT_MODAL_EVENT, handleGlobalOpen);
      window.removeEventListener(CLOSE_PASSPORT_MODAL_EVENT, handleGlobalClose);
    };
  }, []);

  useEffect(() => {
    if (open) dialog.current?.showModal();
  }, [open]);

  if (!open) return null;

  return (
    <dialog
      ref={dialog}
      onClose={handleClose}
      aria-labelledby="passport-title"
      onClick={(event) => { if (event.target === event.currentTarget) event.currentTarget.close(); }}
      className="m-auto w-[calc(100%-2rem)] max-w-md rounded-2xl border border-line bg-surface p-0 text-ink backdrop:bg-black/75"
    >
      <div className="p-7 sm:p-9">
        <h2 id="passport-title" className="font-display text-2xl text-balance">{t('Entre na sua conta para continuar.')}</h2>
        <p className="mt-3 leading-relaxed text-muted">{t('Guarde o momento e volte aos lugares que combinaram com você.')}</p>
        <div className="ac-stack">
          <Link to="/login" onClick={handleClose} className="ac-btn">{t('Entrar')}</Link>
          <Link to="/register" onClick={handleClose} className="ac-btn is-quiet">{t('Criar Conta')}</Link>
          <button type="button" onClick={() => dialog.current?.close()} className="ac-link mx-auto mt-2 text-[0.95rem]">{t('Continuar navegando sem salvar')}</button>
        </div>
      </div>
    </dialog>
  );
}
