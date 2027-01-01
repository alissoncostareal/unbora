import type { BillingModel, InvoiceStatus, PaymentMethod, PaymentStatus, PlanTier, SaveSponsoredPlaceInput, SponsoredPlaceItem } from '@/lib/api';

export const money = (value: number | undefined) => (value ?? 0).toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });

/** Aceita "2026-10-09" sem deslocar o dia pelo fuso. */
export const day = (value?: string) => (value ? value.slice(0, 10).split('-').reverse().join('/') : 'Sem data');

const today = (plusDays = 0) => new Date(Date.now() + plusDays * 86_400_000).toISOString().slice(0, 10);

export type Tone = 'active' | 'guest' | 'pending' | 'danger' | 'inactive';

export const PAYMENT: Record<PaymentStatus, { label: string; tone: Tone }> = {
  PAID: { label: 'Em dia', tone: 'active' },
  TRIAL: { label: 'Teste grátis', tone: 'guest' },
  PENDING: { label: 'Fatura aberta', tone: 'pending' },
  OVERDUE: { label: 'Atrasado', tone: 'danger' },
  EXPIRED: { label: 'Vencido', tone: 'inactive' },
  CANCELED: { label: 'Cancelado', tone: 'inactive' },
};

export const INVOICE: Record<InvoiceStatus, { label: string; tone: Tone }> = {
  PAID: { label: 'Paga', tone: 'active' },
  PENDING: { label: 'Aguardando', tone: 'pending' },
  OVERDUE: { label: 'Atrasada', tone: 'danger' },
  CANCELED: { label: 'Cancelada', tone: 'inactive' },
};

export const METHOD: Record<PaymentMethod, string> = {
  PIX: 'PIX',
  CREDIT_CARD: 'Cartão',
  BOLETO: 'Boleto',
  BANK_TRANSFER: 'Transferência',
  MANUAL: 'Acerto manual',
};

export const BILLING: Record<BillingModel, string> = {
  SUBSCRIPTION: 'Mensalidade',
  CPC_CREDITS: 'Créditos por clique',
  HYBRID: 'Mensalidade e créditos',
  COURTESY: 'Cortesia',
};

type Plan = { name: string; price: number | null; home: boolean; text: string; gives: string[] };

export const PLANS: Record<PlanTier, Plan> = {
  BRONZE: {
    name: 'Bronze',
    price: 99,
    home: false,
    text: 'Para cafés e bares pequenos ganharem visibilidade.',
    gives: ['Topo da busca na cidade', 'Selo de patrocinado', 'Relatório de visualizações e cliques'],
  },
  SILVER: {
    name: 'Prata',
    price: 179,
    home: false,
    text: 'Para quem quer atrair com um benefício.',
    gives: ['Topo da busca, com mais prioridade', 'Benefício para quem chega pelo Unbora', 'Combina com o humor da pessoa', 'Relatório de visualizações e cliques'],
  },
  GOLD: {
    name: 'Ouro',
    price: 299,
    home: true,
    text: 'Aparece também na tela inicial do app.',
    gives: ['Primeiro lugar no topo da busca', 'Destaque na tela inicial do app', 'Benefício para quem chega pelo Unbora', 'Atendimento direto e relatório de conversão'],
  },
  CUSTOM: { name: 'Personalizado', price: null, home: true, text: '', gives: [] },
};

export const emptyForm = (): SaveSponsoredPlaceInput => ({
  name: '',
  city: 'Fortaleza',
  region: 'Grande Fortaleza',
  country: 'Brasil',
  type: 'Restaurante & Bar',
  description: '',
  benefitText: '',
  categoryTags: '',
  imageUrl: '',
  mapsUrl: '',
  address: '',
  placeId: '',
  priceLevel: 'MODERATE',
  slotBoost: true,
  homeHighlight: true,
  active: true,
  sortOrder: 0,
  billingModel: 'SUBSCRIPTION',
  planTier: 'GOLD',
  monthlyPrice: 299,
  creditBalance: 0,
  costPerClick: 0.75,
  costPerImpression: 0.015,
  dailyBudget: 0,
  paymentStatus: 'PAID',
  currentCycleStart: today(),
  nextBillingDate: today(30),
  merchantId: '',
  merchantName: '',
  merchantEmail: '',
  contactName: '',
  contactPhone: '',
  contactEmail: '',
  cnpjCpf: '',
  billingNotes: '',
  autoRenew: true,
});

/** O que falta no lugar salvo fica vazio, nunca com o valor padrao de um cadastro novo. */
export function formFrom(item: SponsoredPlaceItem): SaveSponsoredPlaceInput {
  const base: SaveSponsoredPlaceInput = { ...emptyForm(), region: '', type: '', currentCycleStart: '', nextBillingDate: '', monthlyPrice: 199 };
  const saved = item as unknown as Record<string, unknown>;
  const form: Record<string, unknown> = { ...base, rating: undefined };
  for (const key of Object.keys(form)) form[key] = saved[key] ?? form[key];
  return form as unknown as SaveSponsoredPlaceInput;
}

/** Por que um lugar marcado como ativo ainda nao aparece para as pessoas. */
export function blockedBy(item: SponsoredPlaceItem): string | null {
  if (!item.active) return null;
  if (!item.merchantId) return 'Falta vincular o lojista';
  return item.paymentStatus === 'PAID' ? null : 'Esperando pagamento';
}
