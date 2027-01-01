import { useEffect, useRef } from 'react';
import { t } from '../lib/i18n';

const GOOGLE_CLIENT_ID =
  import.meta.env.VITE_GOOGLE_CLIENT_ID ||
  '133234893176-j1u7phtjse1usa5i38vm9tnk0lifqigc.apps.googleusercontent.com';

interface GoogleAccounts {
  accounts: {
    id: {
      initialize: (config: {
        client_id: string;
        callback: (response: { credential: string }) => void;
        auto_select?: boolean;
        cancel_on_tap_outside?: boolean;
      }) => void;
      renderButton: (
        parent: HTMLElement,
        options: { theme: string; size: string; shape: string; width: number; text?: string; logo_alignment?: string }
      ) => void;
      prompt?: (callback?: (notification: { isNotDisplayed: () => boolean; isSkippedMoment: () => boolean }) => void) => void;
    };
  };
}

export function GoogleAuthButton({
  onCredential,
  onError,
}: {
  onCredential: (credential: string) => void;
  onError: (message: string) => void;
}) {
  const host = useRef<HTMLDivElement>(null);
  const onCredentialRef = useRef(onCredential);
  onCredentialRef.current = onCredential;
  const onErrorRef = useRef(onError);
  onErrorRef.current = onError;

  useEffect(() => {
    if (!GOOGLE_CLIENT_ID || !host.current) return;
    let cancelled = false;

    function initGoogle() {
      const google = (window as Window & { google?: GoogleAccounts }).google;
      if (cancelled || !google || !host.current) return;
      try {
        google.accounts.id.initialize({
          client_id: GOOGLE_CLIENT_ID,
          callback: (response) => onCredentialRef.current(response.credential),
          auto_select: false,
          cancel_on_tap_outside: true,
        });
        google.accounts.id.renderButton(host.current, {
          theme: 'filled_black',
          size: 'large',
          shape: 'pill',
          width: Math.min(400, host.current.clientWidth || 320),
          text: 'continue_with',
          logo_alignment: 'center',
        });
        if (google.accounts.id.prompt) {
          google.accounts.id.prompt();
        }
      } catch (err) {
        console.warn('Google Identity initialization error:', err);
      }
    }

    const existingGoogle = (window as Window & { google?: GoogleAccounts }).google;
    if (existingGoogle) {
      initGoogle();
    } else {
      const script = document.createElement('script');
      script.src = 'https://accounts.google.com/gsi/client';
      script.async = true;
      script.defer = true;
      script.onload = initGoogle;
      script.onerror = () => onErrorRef.current(t('Falha no Google'));
      document.body.appendChild(script);
      return () => {
        cancelled = true;
      };
    }
  }, []);

  // o botao e o proprio do Google: funciona no teclado e no leitor de tela
  return <div ref={host} className="ac-google" />;
}
