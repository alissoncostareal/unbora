'use client';

import { useState, type FormEvent, type ReactNode } from 'react';

import { CitySearchInput } from '@/components/CitySearchInput';
import { Button } from '@/components/ui/Button';
import { CheckboxField, Field } from '@/components/ui/Field';
import { Panel } from '@/components/ui/Panel';
import type { BillingModel, PaymentStatus, PlanTier, PublicUser, SaveSponsoredPlaceInput } from '@/lib/api';

import { BILLING, money, PAYMENT, PLANS } from './shared';

type Form = SaveSponsoredPlaceInput;
type TextKey = 'name' | 'region' | 'type' | 'benefitText' | 'description' | 'categoryTags' | 'imageUrl' | 'mapsUrl' | 'address' | 'merchantId' | 'merchantName' | 'contactName' | 'contactPhone' | 'contactEmail' | 'cnpjCpf' | 'nextBillingDate';
type NumberKey = 'rating' | 'monthlyPrice' | 'creditBalance' | 'costPerClick';

function Group({ title, note, children }: { title: string; note?: string; children: ReactNode }) {
  return (
    <section className="grid gap-5 py-7 first:pt-0 lg:grid-cols-[14rem_minmax(0,1fr)]">
      <div>
        <h3 className="text-base">{title}</h3>
        {note ? <p className="mt-1 text-sm text-muted">{note}</p> : null}
      </div>
      <div className="grid content-start gap-4 sm:grid-cols-2">{children}</div>
    </section>
  );
}

export function PlaceForm({ initial, editing, users, submitting, onSubmit, onCancel, onDelete }: {
  initial: Form;
  editing: boolean;
  users: PublicUser[];
  submitting: boolean;
  onSubmit: (form: Form) => void;
  onCancel: () => void;
  onDelete?: () => void;
}) {
  const [form, setForm] = useState(initial);
  const set = (patch: Partial<Form>) => setForm((current) => ({ ...current, ...patch }));

  const text = (key: TextKey, type = 'text', placeholder?: string) => (
    <input type={type} placeholder={placeholder} value={form[key] ?? ''} onChange={(e) => set({ [key]: e.target.value })} className="field" />
  );
  const number = (key: NumberKey, step: string, extra?: { min?: number; max?: number }) => (
    <input type="number" step={step} {...extra} value={form[key] ?? ''} onChange={(e) => set({ [key]: e.target.value === '' ? undefined : Number(e.target.value) })} className="field" />
  );

  function choosePlan(tier: PlanTier) {
    const plan = PLANS[tier];
    set({ planTier: tier, monthlyPrice: plan.price ?? (form.monthlyPrice || 399), slotBoost: true, homeHighlight: plan.home });
  }

  function chooseMerchant(id: string) {
    const user = users.find((item) => item.id === id);
    set(user
      ? {
          merchantId: user.id,
          merchantName: user.businessName || user.name,
          merchantEmail: user.email,
          contactName: form.contactName || user.name,
          contactEmail: form.contactEmail || user.email,
        }
      : { merchantId: id });
  }

  function submit(event: FormEvent) {
    event.preventDefault();
    onSubmit(form);
  }

  const credits = form.billingModel === 'CPC_CREDITS' || form.billingModel === 'HYBRID';

  return (
    <Panel title={editing ? `Editar ${initial.name}` : 'Novo lugar patrocinado'} action={<Button variant="ghost" onClick={onCancel}>Fechar</Button>}>
      <form onSubmit={submit}>
        <div className="divide-y divide-line">
          <Group title="O lugar">
            <Field label="Nome"><input required value={form.name} onChange={(e) => set({ name: e.target.value })} className="field" /></Field>
            <Field label="Cidade">
              <CitySearchInput required value={form.city} onChange={(city) => set({ city })} onSelect={(s) => set({ city: s.city, region: s.region || form.region, country: s.country || form.country })} placeholder="Digite a cidade" />
            </Field>
            <Field label="Bairro ou região">{text('region')}</Field>
            <Field label="Tipo">{text('type', 'text', 'Bistrô, café, balada')}</Field>
            <Field label="Preço">
              <select value={form.priceLevel || 'MODERATE'} onChange={(e) => set({ priceLevel: e.target.value })} className="field">
                <option value="FREE">Gratuito</option>
                <option value="INEXPENSIVE">Econômico ($)</option>
                <option value="MODERATE">Moderado ($$)</option>
                <option value="EXPENSIVE">Sofisticado ($$$)</option>
                <option value="VERY_EXPENSIVE">Luxo ($$$$)</option>
              </select>
            </Field>
            <Field label="Nota" hint="A nota real do lugar no Google, de 1 a 5">{number('rating', '0.1', { min: 1, max: 5 })}</Field>
            <Field label="Endereço" className="sm:col-span-2">{text('address')}</Field>
            <Field label="Link da foto" hint="Foto do próprio lugar">{text('imageUrl', 'url', 'https://')}</Field>
            <Field label="Link do Google Maps">{text('mapsUrl', 'url', 'https://')}</Field>
          </Group>

          <Group title="O que a pessoa lê">
            <Field label="Descrição" className="sm:col-span-2">
              <textarea rows={3} value={form.description ?? ''} onChange={(e) => set({ description: e.target.value })} className="field resize-y" />
            </Field>
            <Field label="Benefício" hint="O que ganha quem chega pelo Unbora. Ex: 15% no jantar" className="sm:col-span-2">{text('benefitText')}</Field>
            <Field label="Combina com" hint="Separe por vírgula. Ex: romance, vinho, jantar" className="sm:col-span-2">{text('categoryTags')}</Field>
          </Group>

          <Group title="Cobrança">
            <Field label="Como paga">
              <select value={form.billingModel || 'SUBSCRIPTION'} onChange={(e) => set({ billingModel: e.target.value as BillingModel })} className="field">
                {Object.entries(BILLING).map(([key, label]) => <option key={key} value={key}>{label}</option>)}
              </select>
            </Field>
            <Field label="Plano">
              <select value={form.planTier || 'GOLD'} onChange={(e) => choosePlan(e.target.value as PlanTier)} className="field">
                {Object.entries(PLANS).map(([key, plan]) => <option key={key} value={key}>{plan.price ? `${plan.name}, ${money(plan.price)} por mês` : plan.name}</option>)}
              </select>
            </Field>
            <Field label="Valor por mês (R$)">{number('monthlyPrice', '0.01', { min: 0 })}</Field>
            <Field label="Pagamento">
              <select value={form.paymentStatus || 'PAID'} onChange={(e) => set({ paymentStatus: e.target.value as PaymentStatus })} className="field">
                {Object.entries(PAYMENT).map(([key, item]) => <option key={key} value={key}>{item.label}</option>)}
              </select>
            </Field>
            {credits ? <Field label="Saldo (R$)">{number('creditBalance', '0.01', { min: 0 })}</Field> : null}
            {credits ? <Field label="Preço por clique (R$)">{number('costPerClick', '0.01', { min: 0 })}</Field> : null}
            <Field label="Próxima renovação">{text('nextBillingDate', 'date')}</Field>
            <div className="self-end"><CheckboxField label="Renovar sozinho" checked={Boolean(form.autoRenew)} onChange={(autoRenew) => set({ autoRenew })} /></div>
          </Group>

          <Group title="Lojista" note="O lugar só aparece para as pessoas com um lojista vinculado e o pagamento em dia.">
            <Field label="Conta do lojista" className="sm:col-span-2">
              <select value={users.some((user) => user.id === form.merchantId) ? form.merchantId : ''} onChange={(e) => chooseMerchant(e.target.value)} className="field">
                <option value="">Nenhuma da lista</option>
                {users.map((user) => <option key={user.id} value={user.id}>{[user.businessName || user.name, user.email].filter(Boolean).join(', ')}</option>)}
              </select>
            </Field>
            <Field label="Código da conta" hint="Preenchido ao escolher acima">{text('merchantId')}</Field>
            <Field label="Empresa">{text('merchantName')}</Field>
            <Field label="Contato">{text('contactName')}</Field>
            <Field label="WhatsApp">{text('contactPhone', 'tel')}</Field>
            <Field label="E-mail">{text('contactEmail', 'email')}</Field>
            <Field label="CNPJ ou CPF">{text('cnpjCpf')}</Field>
          </Group>

          <Group title="Onde aparece">
            <CheckboxField label="Topo da busca" checked={Boolean(form.slotBoost)} onChange={(slotBoost) => set({ slotBoost })} />
            <CheckboxField label="Tela inicial do app" checked={Boolean(form.homeHighlight)} onChange={(homeHighlight) => set({ homeHighlight })} />
            <CheckboxField label="Anúncio ligado" checked={Boolean(form.active)} onChange={(active) => set({ active })} />
          </Group>
        </div>
        <div className="flex flex-wrap justify-end gap-2.5 border-t border-line pt-5">
          {onDelete ? <Button variant="ghost" className="mr-auto text-danger hover:text-danger" onClick={onDelete} disabled={submitting}>Excluir lugar</Button> : null}
          <Button variant="outline" onClick={onCancel} disabled={submitting}>Cancelar</Button>
          <Button type="submit" disabled={submitting}>{submitting ? 'Salvando...' : editing ? 'Salvar' : 'Cadastrar'}</Button>
        </div>
      </form>
    </Panel>
  );
}
