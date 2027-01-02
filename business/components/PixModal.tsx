'use client';

import { QRCodeSVG } from 'qrcode.react';
import { useCallback, useEffect, useRef, useState } from 'react';

import { getInvoicePix } from '@/lib/api';
import type { BusinessInvoice } from '@/lib/types';

interface PixModalProps {
  invoice: BusinessInvoice | null;
  onClose: () => void;
  onPaid?: () => void;
}

const CHECK_EVERY_MS = 8000;

export function PixModal({ invoice, onClose, onPaid }: PixModalProps) {
  if (!invoice) return null;
  return <PixDialog key={invoice.id} invoice={invoice} onClose={onClose} onPaid={onPaid} />;
}

function PixDialog({ invoice, onClose, onPaid }: PixModalProps & { invoice: BusinessInvoice }) {
  const [current, setCurrent] = useState(invoice);
  const [error, setError] = useState('');
  const [checking, setChecking] = useState(false);
  const [message, setMessage] = useState('');
  const [copied, setCopied] = useState(false);
  const dialog = useRef<HTMLDialogElement>(null);
  const paidCallback = useRef(onPaid);
  paidCallback.current = onPaid;

  const paid = current.status === 'PAID';
  const code = current.pixCopyPaste;

  const check = useCallback(async () => {
    const found = await getInvoicePix(invoice.id);
    setCurrent(found);
    setError('');
    if (found.status === 'PAID') paidCallback.current?.();
    return found;
  }, [invoice.id]);

  useEffect(() => {
    dialog.current?.showModal();
    if (invoice.status === 'PAID') return;
    check().catch((err: unknown) => setError(err instanceof Error ? err.message : 'Não foi possível gerar o PIX.'));
  }, [check, invoice.status]);

  useEffect(() => {
    if (!code || paid) return;
    const timer = setInterval(() => {
      if (!document.hidden) check().catch(() => undefined);
    }, CHECK_EVERY_MS);
    return () => clearInterval(timer);
  }, [check, code, paid]);

  async function checkNow() {
    setChecking(true);
    setMessage('');
    try {
      const found = await check();
      if (found.status !== 'PAID') setMessage('O pagamento ainda não chegou. Costuma levar alguns segundos.');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Não foi possível conferir agora.');
    } finally {
      setChecking(false);
    }
  }

  async function copyCode() {
    if (!code) return;
    try {
      await navigator.clipboard.writeText(code);
      setCopied(true);
      setTimeout(() => setCopied(false), 3000);
    } catch {
      setMessage('Não deu para copiar sozinho. Selecione o código e copie.');
    }
  }

  return (
    <dialog
      ref={dialog}
      onClose={onClose}
      aria-labelledby="pix-title"
      className="m-auto max-h-[94vh] w-[calc(100%-1.5rem)] max-w-md overflow-y-auto border border-slate-200 bg-white p-5 text-slate-900 backdrop:bg-black/60 sm:p-8"
    >
      <div className="flex items-center justify-between gap-4">
        <h3 id="pix-title" className="text-lg font-bold tracking-tight">{paid ? 'Fatura paga' : 'Pagar com PIX'}</h3>
        <button type="button" onClick={() => dialog.current?.close()} className="p-1 text-sm font-semibold text-slate-600 hover:text-slate-900">Fechar</button>
      </div>

      <p className="mt-4 text-3xl font-bold tabular-nums">
        {current.amount.toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' })}
      </p>
      <p className="mt-1 text-sm text-slate-600">{current.placeName}, {current.referencePeriod || 'assinatura'}</p>

      {paid ? (
        <p role="status" className="mt-6 border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-900">
          Pagamento confirmado{current.paidAt ? ` em ${new Date(current.paidAt).toLocaleString('pt-BR')}` : ''}.
        </p>
      ) : error ? (
        <div role="alert" className="mt-6 border border-red-200 bg-red-50 p-4 text-sm text-red-900">
          <p>{error}</p>
          <button type="button" onClick={checkNow} disabled={checking} className="mt-3 font-semibold underline underline-offset-4 disabled:opacity-60">
            {checking ? 'Tentando...' : 'Tentar de novo'}
          </button>
        </div>
      ) : !code ? (
        <p role="status" className="mt-6 text-sm text-slate-600">Gerando o código PIX...</p>
      ) : (
        <>
          <div className="mt-6 flex justify-center border border-slate-200 bg-white p-5">
            <QRCodeSVG value={code} size={190} title="QR Code do PIX" />
          </div>
          <label htmlFor="pix-code" className="mt-5 block text-sm font-semibold">PIX copia e cola</label>
          <div className="mt-2 flex gap-2">
            <input id="pix-code" readOnly value={code} onFocus={(event) => event.target.select()} className="h-11 min-w-0 flex-1 border border-slate-300 bg-slate-50 px-3 font-mono text-xs" />
            <button type="button" onClick={copyCode} className="h-11 shrink-0 bg-[#7c2f1d] px-4 text-sm font-semibold text-white hover:bg-[#602416]">
              {copied ? 'Copiado' : 'Copiar'}
            </button>
          </div>
          <p className="mt-4 text-sm leading-relaxed text-slate-600">Assim que o banco confirmar, esta tela avisa e o anúncio entra no ar.</p>
          <button type="button" onClick={checkNow} disabled={checking} className="mt-4 h-11 w-full border border-slate-300 text-sm font-semibold hover:border-slate-900 disabled:opacity-60">
            {checking ? 'Conferindo...' : 'Já paguei'}
          </button>
          <p role="status" className="mt-3 min-h-5 text-sm text-slate-600">{message}</p>
        </>
      )}
    </dialog>
  );
}
