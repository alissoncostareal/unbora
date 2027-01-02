'use client';

import { useCallback, useState } from 'react';

import { cn } from '@/lib/cn';

/** Miniatura decorativa. Foto que saiu do ar vira um espaco vazio com aviso, nunca o icone de imagem quebrada. */
export function Thumb({ src, className }: { src?: string; className?: string }) {
  const [broken, setBroken] = useState<string>();
  const box = cn('shrink-0 rounded-lg bg-raised', className);
  // a foto pode falhar antes de a pagina ganhar vida, e ai o onError nao e chamado
  const check = useCallback((image: HTMLImageElement | null) => {
    if (image?.complete && image.naturalWidth === 0 && image.currentSrc) setBroken(image.getAttribute('src') ?? undefined);
  }, []);
  if (!src || broken === src) return <span role="img" aria-label="Sem foto" title="Sem foto" className={box} />;
  // eslint-disable-next-line @next/next/no-img-element
  return <img ref={check} src={src} alt="" loading="lazy" onError={() => setBroken(src)} className={cn(box, 'object-cover')} />;
}
