'use client';

import { useState } from 'react';

import { getApiBaseUrl, updateGuideOption, uploadGuideImage, type GuideCatalog, type GuideOptionItem } from '@/lib/api';

/** Reduz a foto no navegador antes de enviar: lado maior 1200 px, JPEG. */
async function shrink(file: File): Promise<Blob> {
  const image = await createImageBitmap(file);
  const scale = Math.min(1, 1200 / Math.max(image.width, image.height));
  const canvas = document.createElement('canvas');
  canvas.width = Math.round(image.width * scale);
  canvas.height = Math.round(image.height * scale);
  canvas.getContext('2d')?.drawImage(image, 0, 0, canvas.width, canvas.height);
  return new Promise((resolve, reject) =>
    canvas.toBlob((blob) => (blob ? resolve(blob) : reject(new Error('Foto inválida.'))), 'image/jpeg', 0.8),
  );
}

export function GuidePhoto({
  item,
  onChange,
  onError,
}: {
  item: GuideOptionItem;
  onChange: (catalog: GuideCatalog) => void;
  onError: (message: string) => void;
}) {
  const [busy, setBusy] = useState(false);
  const src = item.image?.startsWith('/') ? `${getApiBaseUrl()}${item.image}` : item.image;

  async function pick(file: File | undefined) {
    if (!file) return;
    setBusy(true);
    try {
      const { url } = await uploadGuideImage(await shrink(file));
      onChange(await updateGuideOption(item.id, { image: url }));
    } catch (err) {
      onError(err instanceof Error ? err.message : 'Não foi possível enviar a foto.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <label className="group relative block h-16 w-20 shrink-0 cursor-pointer overflow-hidden rounded-lg bg-raised focus-within:outline-2 focus-within:outline-ink">
      {src ? <img src={src} alt={`Foto de ${item.label}`} className="h-full w-full object-cover" /> : null}
      <span className="absolute inset-x-0 bottom-0 bg-black/70 py-0.5 text-center text-sm font-medium">
        {busy ? 'Enviando' : src ? 'Trocar' : 'Pôr foto'}
      </span>
      <input
        type="file"
        accept="image/jpeg,image/png,image/webp"
        className="sr-only"
        disabled={busy}
        onChange={(event) => void pick(event.target.files?.[0])}
      />
    </label>
  );
}
