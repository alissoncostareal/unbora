import { Link } from 'react-router-dom';

/** Contato de privacidade: defina VITE_PRIVACY_EMAIL no build. */
const CONTACT = import.meta.env.VITE_PRIVACY_EMAIL || '';

const SECTIONS = [
  ['O que guardamos', 'Nome, e-mail e senha (guardada apenas como código irreversível). Se você for lojista, o nome do negócio e o CNPJ informado. Visitas, avaliações e favoritos que você registrar.'],
  ['Localização', 'Quando você autoriza, usamos sua posição para sugerir a cidade e lugares próximos. Coordenadas são enviadas ao serviço de mapas para identificar a cidade.'],
  ['Com quem compartilhamos', 'Google, quando você entra com a conta Google. Groq, que recebe o que você respondeu no guia para montar a sugestão. Serviços baseados no OpenStreetMap (Photon), para cidades. Imagens de capa podem vir do Unsplash. Não vendemos seus dados.'],
  ['Segurança e registros', 'Guardamos o endereço IP por pouco tempo para bloquear abuso e tentativas de invasão.'],
  ['Seus direitos', 'Você pode pedir acesso, correção ou exclusão dos dados, conforme a LGPD. A exclusão da conta é feita na hora pela página Excluir conta ou no aplicativo. Faturas de anúncios são mantidas pelo prazo legal.'],
] as const;

export function PrivacyPage() {
  return (
    <main className="mx-auto max-w-2xl px-5 py-14">
      <h1 className="font-display text-4xl font-extrabold">Política de privacidade</h1>
      <p className="mt-3 text-sm text-muted">Atualizada em 26 de dezembro de 2026.</p>
      {SECTIONS.map(([title, body]) => (
        <section key={title} className="mt-8">
          <h2 className="font-display text-xl font-bold">{title}</h2>
          <p className="mt-2 leading-7">{body}</p>
        </section>
      ))}
      {CONTACT ? (
        <p className="mt-8">
          Contato: <a className="underline" href={`mailto:${CONTACT}`}>{CONTACT}</a>
        </p>
      ) : null}
      <p className="mt-10">
        <Link className="underline" to="/excluir-conta">Excluir minha conta</Link>
      </p>
    </main>
  );
}
