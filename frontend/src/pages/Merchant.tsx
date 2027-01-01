import { useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';

import { PageHead } from '../components/GuideShell';
import { SEOHead } from '../components/SEOHead';
import { getPartnerPageSettings, type PartnerPageSettings } from '../lib/api';
import { useAuth } from '../lib/auth';
import { useCity } from '../lib/city';

/** Cadastro de lugares, planos e faturas ficam neste painel; aqui so a apresentacao e a ativacao da conta. */
const PANEL = 'https://business.unbora.com.br';

/** Textos usados enquanto os do painel da equipe nao chegam. */
const STANDARD: Partial<PartnerPageSettings> = {
  headline: 'Coloque seu estabelecimento no radar de quem decide onde ir agora.',
  subheadline: 'Cadastre seu restaurante, bar, café ou evento e apareça para quem está escolhendo onde ir na sua cidade.',
  feature1Title: 'Destaque nas buscas',
  feature1Description: 'Seu lugar aparece no topo quando alguém procura por algo do seu estilo na sua cidade.',
  feature2Title: 'Benefício para quem chega pelo Unbora',
  feature2Description: 'Ofereça um desconto ou uma cortesia e dê um motivo a mais para a visita.',
  feature3Title: 'Pagamento por PIX',
  feature3Description: 'Escolha um plano mensal ou créditos por clique. O destaque começa quando o PIX é confirmado.',
  ctaPrimaryText: 'Criar conta de lojista',
  ctaSecondaryText: 'Já tenho conta',
};

const FAQS = [
  {
    question: 'Quais são as opções de planos e modelos de cobrança?',
    answer: 'Há planos mensais com destaque nas buscas da sua cidade e créditos pré-pagos por clique. O pagamento é por PIX.',
  },
  {
    question: 'Como ofereço um benefício aos clientes?',
    answer: 'No painel do lojista você escreve o benefício, como um desconto ou uma cortesia, e ele aparece junto do seu lugar.',
  },
];

export function MerchantPage() {
  const { user } = useAuth();
  const { city } = useCity();
  const [texts, setTexts] = useState(STANDARD);

  useEffect(() => {
    getPartnerPageSettings()
      .then((saved) => setTexts({ ...STANDARD, ...Object.fromEntries(Object.entries(saved ?? {}).filter(([, value]) => value)) }))
      .catch(() => undefined);
  }, []);

  const features = [
    [texts.feature1Title, texts.feature1Description],
    [texts.feature2Title, texts.feature2Description],
    [texts.feature3Title, texts.feature3Description],
  ];

  return (
    <>
      <SEOHead
        title="Anuncie seu Restaurante, Bar ou Estabelecimento · Unbora Business"
        description="Cadastre seu restaurante, bar ou cafeteria no Unbora e apareça para quem está decidindo onde ir na sua cidade."
        keywords="anunciar restaurante fortaleza, cadastrar bar fortaleza, divulgar restaurante, unbora parceiros, unbora business"
        canonical="https://unbora.com.br/merchant"
        city={city || 'Fortaleza'}
        faqs={FAQS}
        breadcrumbs={[{ name: 'Início', url: '/' }, { name: 'Lojistas', url: '/merchant' }]}
      />
      {user?.role === 'merchant' ? (
        <PageHead title={user.businessName || user.name} lead="Seus lugares, planos, benefícios e faturas ficam no painel do lojista.">
          <div className="pg-acts"><a className="btn" href={PANEL}>Abrir o painel</a></div>
        </PageHead>
      ) : user ? (
        <Activate />
      ) : (
        <>
          <PageHead title={texts.headline ?? ''} lead={texts.subheadline}>
            <div className="pg-acts">
              <a className="btn" href={`${PANEL}/register`}>{texts.ctaPrimaryText}</a>
              <a className="btn is-quiet" href={`${PANEL}/login`}>{texts.ctaSecondaryText}</a>
            </div>
          </PageHead>
          <dl className="pg-part pg-terms">
            {features.map(([title, text]) => (
              <div key={title}>
                <dt>{title}</dt>
                <dd>{text}</dd>
              </div>
            ))}
          </dl>
        </>
      )}
    </>
  );
}

/** Quem ja tem conta de visitante vira lojista sem criar outra. */
function Activate() {
  const { user, upgradeToMerchantRole } = useAuth();
  const [name, setName] = useState(user?.businessName || '');
  const [phone, setPhone] = useState('');
  const [document, setDocument] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');

  async function activate(event: FormEvent) {
    event.preventDefault();
    setBusy(true);
    setError('');
    try {
      await upgradeToMerchantRole(name.trim(), document.trim(), phone.trim());
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Não foi possível ativar a conta de lojista.');
      setBusy(false);
    }
  }

  return (
    <div className="pg-narrow">
      <PageHead title="Ativar conta de lojista" lead={`Você está usando a conta ${user?.email}. Ela continua a mesma e passa a abrir também o painel do lojista.`} />
      <form className="pg-form" onSubmit={activate}>
        <label className="field-label">Nome do estabelecimento<input className="field" required value={name} onChange={(event) => setName(event.target.value)} autoComplete="organization" /></label>
        <label className="field-label">WhatsApp ou telefone<input className="field" type="tel" value={phone} onChange={(event) => setPhone(event.target.value)} autoComplete="tel" /></label>
        <label className="field-label">CNPJ ou CPF (opcional)<input className="field" inputMode="numeric" value={document} onChange={(event) => setDocument(event.target.value)} /></label>
        {error ? <p className="pg-error" role="alert">{error}</p> : null}
        <button className="btn" type="submit" disabled={busy || !name.trim()}>{busy ? 'Ativando...' : 'Ativar conta de lojista'}</button>
        <Link className="link is-soft justify-self-start" to="/profile">Voltar ao perfil</Link>
      </form>
    </div>
  );
}
