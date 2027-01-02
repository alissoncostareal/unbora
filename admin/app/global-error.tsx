'use client';

import { useEffect } from 'react';

import { reportError } from '@/lib/errors';

import './globals.css';

/** Ultima barreira: a pagina quebrou inteira. Substitui o layout, por isso tem html e body. */
export default function GlobalError({ error }: { error: Error }) {
  useEffect(() => reportError(error), [error]);
  return (
    <html lang="pt-BR">
      <body style={{ background: '#0b0a0a', color: '#faf7f2', minHeight: '100vh', display: 'grid', placeContent: 'center', gap: '1rem', padding: '1.5rem' }}>
        <h1 style={{ fontSize: '1.5rem', fontWeight: 700 }}>Esta página parou de funcionar</h1>
        <p>O erro já foi avisado à equipe.</p>
        <button type="button" onClick={() => window.location.reload()} style={{ justifySelf: 'start', minHeight: '2.75rem', fontWeight: 600, textDecoration: 'underline' }}>
          Abrir de novo
        </button>
      </body>
    </html>
  );
}
