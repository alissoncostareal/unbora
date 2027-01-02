'use client';

import { useEffect, useState, type FormEvent } from 'react';

import { PageHeader } from '@/components/PageHeader';
import { InvoiceDialog, PixDialog, RechargeDialog, type PixCharge } from '@/components/sponsored/Dialogs';
import { InvoicesTab } from '@/components/sponsored/InvoicesTab';
import { PartnerPageTab } from '@/components/sponsored/PartnerPageTab';
import { PlaceForm } from '@/components/sponsored/PlaceForm';
import { PlacesTab } from '@/components/sponsored/PlacesTab';
import { PlansTab } from '@/components/sponsored/PlansTab';
import { emptyForm, formFrom, money } from '@/components/sponsored/shared';
import { Alert } from '@/components/ui/Alert';
import { Button } from '@/components/ui/Button';
import { ConfirmModal } from '@/components/ui/ConfirmModal';
import { Segment } from '@/components/ui/Segment';
import { Stats } from '@/components/ui/StatCard';
import {
  createSponsoredInvoice,
  createSponsoredPlace,
  deleteSponsoredPlace,
  getPartnerPageSettings,
  getSponsoredFinancialOverview,
  getSponsoredInvoices,
  getSponsoredPlaces,
  getUsers,
  paySponsoredInvoice,
  rechargeSponsoredCredits,
  toggleSponsoredPlaceActive,
  updatePartnerPageSettings,
  updateSponsoredPlace,
  type PartnerPageSettings,
  type PaymentMethod,
  type PublicUser,
  type SaveSponsoredPlaceInput,
  type SponsoredFinancialOverview,
  type SponsoredInvoiceItem,
  type SponsoredPlaceItem,
} from '@/lib/api';
import { can } from '@/lib/permissions';
import { useSession } from '@/lib/useSession';

type Tab = 'places' | 'invoices' | 'plans' | 'page';
type Editing = { id: string | null; form: SaveSponsoredPlaceInput };

export default function SponsoredPlacesPage() {
  const canManage = can(useSession()?.role, 'manageEvents');
  const [tab, setTab] = useState<Tab>('places');
  const [items, setItems] = useState<SponsoredPlaceItem[]>([]);
  const [invoices, setInvoices] = useState<SponsoredInvoiceItem[]>([]);
  const [financial, setFinancial] = useState<SponsoredFinancialOverview | null>(null);
  const [users, setUsers] = useState<PublicUser[]>([]);
  const [texts, setTexts] = useState<PartnerPageSettings | null>(null);

  const [editing, setEditing] = useState<Editing | null>(null);
  const [recharge, setRecharge] = useState<SponsoredPlaceItem | null>(null);
  const [billing, setBilling] = useState<SponsoredPlaceItem | null>(null);
  const [removing, setRemoving] = useState<SponsoredPlaceItem | null>(null);
  const [pix, setPix] = useState<PixCharge | null>(null);

  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);

  async function load() {
    try {
      const [places, bills, overview, settings, people] = await Promise.all([
        getSponsoredPlaces(),
        getSponsoredInvoices(),
        getSponsoredFinancialOverview().catch(() => null),
        getPartnerPageSettings().catch(() => null),
        getUsers().catch(() => []),
      ]);
      setItems(places);
      setInvoices(bills);
      setFinancial(overview);
      setTexts(settings);
      setUsers(Array.isArray(people) ? people : []);
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Não foi possível carregar os patrocinados.');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void load();
  }, []);

  /** Roda uma acao, mostra o resultado e diz se deu certo. */
  async function act(run: () => Promise<string>, failure: string): Promise<boolean> {
    if (!canManage) return false;
    setError(null);
    setSuccess(null);
    setSaving(true);
    try {
      setSuccess(await run());
      return true;
    } catch (e) {
      setError(e instanceof Error ? e.message : failure);
      return false;
    } finally {
      setSaving(false);
    }
  }

  function open(next: Editing) {
    setError(null);
    setSuccess(null);
    setEditing(next);
    window.scrollTo({ top: 0 });
  }

  const save = (form: SaveSponsoredPlaceInput) => act(async () => {
    if (editing?.id) await updateSponsoredPlace(editing.id, form);
    else await createSponsoredPlace(form);
    setEditing(null);
    await load();
    return `${form.name} salvo.`;
  }, 'Não foi possível salvar o lugar.');

  const toggle = (id: string) => act(async () => {
    const updated = await toggleSponsoredPlaceActive(id);
    setItems((current) => current.map((item) => (item.id === id ? updated : item)));
    return `${updated.name}: anúncio ${updated.active ? 'ligado' : 'pausado'}.`;
  }, 'Não foi possível mudar o anúncio.');

  const remove = (place: SponsoredPlaceItem) => act(async () => {
    await deleteSponsoredPlace(place.id);
    setEditing(null);
    await load();
    return `${place.name} excluído.`;
  }, 'Não foi possível excluir o lugar.').finally(() => setRemoving(null));

  async function confirmRecharge(place: SponsoredPlaceItem, amount: number, paymentMethod: PaymentMethod) {
    await act(async () => {
      const invoice = await rechargeSponsoredCredits(place.id, { amount, paymentMethod, notes: `Recarga de ${money(amount)} pelo painel` });
      await load();
      if (invoice.pixCopyPaste) setPix({ name: place.name, amount, code: invoice.pixCopyPaste });
      return `Recarga de ${money(amount)} registrada para ${place.name}.`;
    }, 'Não foi possível recarregar.');
    setRecharge(null);
  }

  async function confirmInvoice(place: SponsoredPlaceItem, amount: number, referencePeriod: string) {
    await act(async () => {
      const invoice = await createSponsoredInvoice(place.id, { amount, referencePeriod, paymentMethod: 'PIX', notes: `Mensalidade de ${place.name}` });
      await load();
      if (invoice.pixCopyPaste) setPix({ name: place.name, amount, code: invoice.pixCopyPaste });
      return `Fatura de ${money(amount)} gerada para ${place.name}.`;
    }, 'Não foi possível gerar a fatura.');
    setBilling(null);
  }

  const markPaid = (id: string) => act(async () => {
    await paySponsoredInvoice(id);
    await load();
    return 'Fatura marcada como paga.';
  }, 'Não foi possível marcar a fatura como paga.');

  function saveTexts(event: FormEvent) {
    event.preventDefault();
    if (!texts) return;
    void act(async () => {
      setTexts(await updatePartnerPageSettings(texts));
      return 'Textos salvos. A página já mostra os novos.';
    }, 'Não foi possível salvar os textos.');
  }

  const messages = (
    <>
      {error ? <Alert variant="error">{error}</Alert> : null}
      {success ? <Alert variant="success">{success}</Alert> : null}
    </>
  );

  const confirmRemoval = (
    <ConfirmModal
      isOpen={Boolean(removing)}
      onClose={() => setRemoving(null)}
      onConfirm={async () => { if (removing) await remove(removing); }}
      title="Excluir lugar patrocinado"
      description={<>Excluir {removing?.name}? O anúncio sai do ar na hora.</>}
      isLoading={saving}
    />
  );

  if (editing) {
    return (
      <>
        {messages}
        <PlaceForm key={editing.id ?? 'novo'} initial={editing.form} editing={Boolean(editing.id)} users={users} submitting={saving} onSubmit={(form) => void save(form)} onCancel={() => setEditing(null)} onDelete={editing.id ? () => setRemoving(items.find((item) => item.id === editing.id) ?? null) : undefined} />
        {confirmRemoval}
      </>
    );
  }

  return (
    <>
      <PageHeader
        description="Lugares que pagam para aparecer, as faturas e os textos da página de parceiros."
        action={canManage ? <Button onClick={() => open({ id: null, form: emptyForm() })}>Novo lugar</Button> : null}
      />
      {messages}

      <Stats
        items={[
          { label: 'Por mês', value: money(financial?.monthlyRecurringRevenue), note: 'em mensalidades' },
          { label: 'A receber', value: money(financial?.totalPendingReceivables), note: `${financial?.pendingInvoicesCount ?? 0} faturas abertas` },
          { label: 'Já recebido', value: money(financial?.totalRevenueAllTime) },
          { label: 'Saldo de cliques', value: money(financial?.totalWalletBalance) },
        ]}
      />

      <div className="mb-5">
        <Segment<Tab>
          label="Parte da página"
          value={tab}
          onChange={setTab}
          options={[
            { value: 'places', label: `Lugares (${items.length})` },
            { value: 'invoices', label: `Faturas (${invoices.length})` },
            { value: 'plans', label: 'Planos' },
            { value: 'page', label: 'Página de parceiros' },
          ]}
        />
      </div>

      {tab === 'places' ? (
        <PlacesTab
          items={items}
          loading={loading}
          canManage={canManage}
          onToggle={(id) => void toggle(id)}
          onEdit={(item) => open({ id: item.id, form: formFrom(item) })}
          onRecharge={setRecharge}
          onInvoice={setBilling}
        />
      ) : null}
      {tab === 'invoices' ? (
        <InvoicesTab invoices={invoices} loading={loading} canManage={canManage} onPaid={(id) => void markPaid(id)} onPix={(invoice) => setPix({ name: invoice.placeName, amount: Number(invoice.amount), code: invoice.pixCopyPaste ?? '' })} />
      ) : null}
      {tab === 'plans' ? <PlansTab /> : null}
      {tab === 'page' ? (
        texts ? <PartnerPageTab value={texts} onChange={setTexts} onSave={saveTexts} saving={saving} canManage={canManage} /> : <p className="text-muted">{loading ? 'Carregando...' : 'Não foi possível carregar os textos.'}</p>
      ) : null}

      {recharge ? <RechargeDialog place={recharge} onClose={() => setRecharge(null)} onConfirm={(amount, method) => confirmRecharge(recharge, amount, method)} /> : null}
      {billing ? <InvoiceDialog place={billing} onClose={() => setBilling(null)} onConfirm={(amount, period) => confirmInvoice(billing, amount, period)} /> : null}
      {pix ? <PixDialog charge={pix} onClose={() => setPix(null)} /> : null}
    </>
  );
}
