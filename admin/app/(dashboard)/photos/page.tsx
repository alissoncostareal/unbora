'use client';

import { useEffect, useState } from 'react';

import { PageHeader } from '@/components/PageHeader';
import { Alert } from '@/components/ui/Alert';
import { Badge } from '@/components/ui/Badge';
import { Button } from '@/components/ui/Button';
import { Panel } from '@/components/ui/Panel';
import { getPlaceUploadImage, getPlaceUploads, reviewPlaceUpload, type PlaceUploadItem } from '@/lib/api';

/** A imagem ainda nao e publica: vem com a sessao do admin, e nao por um endereco aberto. */
function PendingImage({ id, alt }: { id: string; alt: string }) {
  const [src, setSrc] = useState<string | null>(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let url: string | null = null;
    let current = true;
    getPlaceUploadImage(id)
      .then((blob) => {
        if (!current) return;
        url = URL.createObjectURL(blob);
        setSrc(url);
      })
      .catch(() => {
        if (current) setFailed(true);
      });
    return () => {
      current = false;
      if (url) URL.revokeObjectURL(url);
    };
  }, [id]);

  return (
    <div className="flex aspect-[4/3] items-center justify-center bg-[#f6f2ec] text-xs text-[#8a8178]">
      {src ? (
        // eslint-disable-next-line @next/next/no-img-element
        <img src={src} alt={alt} className="h-full w-full object-contain" />
      ) : failed ? 'Não foi possível abrir a foto.' : 'Carregando foto…'}
    </div>
  );
}

export default function PhotosPage() {
  const [items, setItems] = useState<PlaceUploadItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState<string | null>(null);

  useEffect(() => {
    getPlaceUploads()
      .then(setItems)
      .catch((err: unknown) => setError(err instanceof Error ? err.message : 'Não foi possível carregar as fotos.'))
      .finally(() => setLoading(false));
  }, []);

  async function review(id: string, decision: 'approve' | 'reject') {
    setBusy(id);
    setError(null);
    try {
      await reviewPlaceUpload(id, decision);
      setItems((current) => current.filter((item) => item.id !== id));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Não foi possível salvar a decisão.');
    } finally {
      setBusy(null);
    }
  }

  return (
    <>
      <PageHeader
        title="Fotos dos Lugares"
        description="Fotos enviadas pelo site. Nenhuma aparece antes da aprovação. Recusar apaga a imagem, e a mesma foto não pode ser enviada de novo."
      />
      {error ? <Alert variant="error">{error}</Alert> : null}
      <Panel title={`Aguardando decisão (${items.length})`} subtitle="As denunciadas vêm primeiro">
        {loading ? (
          <p className="py-8 text-center text-sm text-[#8a8178]">Carregando fotos…</p>
        ) : items.length === 0 ? (
          <p className="py-8 text-center text-sm text-[#8a8178]">Nenhuma foto esperando.</p>
        ) : (
          <div className="grid gap-5 sm:grid-cols-2 xl:grid-cols-3">
            {items.map((item) => (
              <article key={item.id} className="border border-[#e8e0d7] bg-white">
                <PendingImage id={item.id} alt={`Foto enviada de ${item.placeName}`} />
                <div className="grid gap-2 p-4">
                  <a
                    className="font-semibold text-[#1c1917] underline underline-offset-4"
                    href={`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(`${item.placeName} ${item.city ?? ''}`)}`}
                    target="_blank"
                    rel="noreferrer"
                  >
                    {item.placeName}
                  </a>
                  <p className="text-xs text-[#8a8178]">
                    {item.city} · enviada por {item.author} em {new Date(item.createdAt).toLocaleDateString('pt-BR')}
                  </p>
                  {item.reports > 0 ? (
                    <p><Badge variant="coral">{item.reports === 1 ? '1 denúncia' : `${item.reports} denúncias`}</Badge></p>
                  ) : null}
                  <div className="mt-2 flex gap-2">
                    <Button disabled={busy === item.id} onClick={() => review(item.id, 'approve')}>
                      {item.status === 'APPROVED' ? 'Manter no ar' : 'Aprovar'}
                    </Button>
                    <Button variant="danger" disabled={busy === item.id} onClick={() => review(item.id, 'reject')}>
                      Recusar e apagar
                    </Button>
                  </div>
                </div>
              </article>
            ))}
          </div>
        )}
      </Panel>
    </>
  );
}
