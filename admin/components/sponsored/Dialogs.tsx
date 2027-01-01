'use client';

import { useState, type FormEvent } from 'react';

import { Button } from '@/components/ui/Button';
import { Field } from '@/components/ui/Field';
import { Modal } from '@/components/ui/Modal';
import { Segment } from '@/components/ui/Segment';
import type { PaymentMethod, SponsoredPlaceItem } from '@/lib/api';

import { METHOD, money } from './shared';

const AMOUNTS = [50, 100, 250, 500].map((value) => ({ value, label: `R$ ${value}` }));

function Actions({ busy, onClose, children }: { busy: boolean; onClose: () => void; children: string }) {
  return (
    <div className="mt-3 flex flex-wrap justify-end gap-2.5">
      <Button variant="outline" onClick={onClose} disabled={busy}>Cancelar</Button>
      <Button type="submit" disabled={busy}>{busy ? 'Enviando...' : children}</Button>
    </div>
  );
}

/** Trava o botao enquanto envia, para um clique duplo nao cobrar duas vezes. */
function useBusy(run: () => Promise<void>) {
  const [busy, setBusy] = useState(false);
  async function submit(event: FormEvent) {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    try {
      await run();
    } finally {
      setBusy(false);
    }
  }
  return { busy, submit };
}

export function RechargeDialog({ place, onClose, onConfirm }: {
  place: SponsoredPlaceItem;
  onClose: () => void;
  onConfirm: (amount: number, method: PaymentMethod) => Promise<void>;
}) {
  const [amount, setAmount] = useState(100);
  const [method, setMethod] = useState<PaymentMethod>('PIX');
  const { busy, submit } = useBusy(() => onConfirm(amount, method));
  return (
    <Modal title="Recarregar créditos" onClose={onClose} busy={busy}>
      <form onSubmit={submit} className="grid gap-5">
        <p className="text-muted">Saldo para {place.name} gastar em cliques.</p>
        <Segment label="Valores prontos" options={AMOUNTS} value={amount} onChange={setAmount} />
        <Field label="Valor (R$)">
          <input type="number" required min={1} step="0.01" value={amount || ''} onChange={(e) => setAmount(Number(e.target.value))} className="field" />
        </Field>
        <Field label="Forma de pagamento">
          <select value={method} onChange={(e) => setMethod(e.target.value as PaymentMethod)} className="field">
            {Object.entries(METHOD).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
          </select>
        </Field>
        <Actions busy={busy} onClose={onClose}>Recarregar</Actions>
      </form>
    </Modal>
  );
}

export function InvoiceDialog({ place, onClose, onConfirm }: {
  place: SponsoredPlaceItem;
  onClose: () => void;
  onConfirm: (amount: number, period: string) => Promise<void>;
}) {
  const [amount, setAmount] = useState(place.monthlyPrice || 199);
  const [period, setPeriod] = useState(() => `${new Date().getMonth() + 1}/${new Date().getFullYear()}`);
  const { busy, submit } = useBusy(() => onConfirm(amount, period));
  return (
    <Modal title="Cobrar mensalidade" onClose={onClose} busy={busy}>
      <form onSubmit={submit} className="grid gap-5">
        <p className="text-muted">Gera uma fatura com PIX para {place.name}.</p>
        <Field label="Valor (R$)">
          <input type="number" required min={1} step="0.01" value={amount || ''} onChange={(e) => setAmount(Number(e.target.value))} className="field" />
        </Field>
        <Field label="Mês de referência">
          <input type="text" required placeholder="10/2026" value={period} onChange={(e) => setPeriod(e.target.value)} className="field" />
        </Field>
        <Actions busy={busy} onClose={onClose}>Gerar fatura</Actions>
      </form>
    </Modal>
  );
}

export type PixCharge = { name: string; amount: number; code: string };

export function PixDialog({ charge, onClose }: { charge: PixCharge; onClose: () => void }) {
  const [copied, setCopied] = useState<boolean | null>(null);
  async function copy() {
    try {
      await navigator.clipboard.writeText(charge.code);
      setCopied(true);
    } catch {
      setCopied(false);
    }
  }
  return (
    <Modal title="Código PIX" onClose={onClose}>
      <p className="text-muted">{money(charge.amount)} de {charge.name}.</p>
      <p className="mt-4 rounded-lg bg-raised p-4 break-all select-all">{charge.code}</p>
      <p role="status" className="mt-2 min-h-6 text-sm text-muted">{copied ? 'Copiado.' : copied === false ? 'O navegador não deixou copiar. Selecione o código acima.' : ''}</p>
      <div className="mt-3 flex justify-end"><Button onClick={() => void copy()}>Copiar código</Button></div>
    </Modal>
  );
}
