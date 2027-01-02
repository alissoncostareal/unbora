import { Link } from 'react-router-dom';

/** Contato de privacidade: defina VITE_PRIVACY_EMAIL no build. */
const CONTACT = import.meta.env.VITE_PRIVACY_EMAIL || '';

const SECTIONS = [
  ['A quem se aplica', 'Esta política vale para o site unbora.com.br e para o aplicativo Unbora para Android.'],
  ['No site', 'Se você criar uma conta, guardamos nome, e-mail e senha (apenas como código irreversível), além das visitas, avaliações e favoritos que registrar. Se você for lojista, guardamos também o nome do negócio e o CNPJ informado.'],
  ['Fotos que você envia', 'No site, quem tem conta pode enviar fotos de lugares. Guardamos a imagem na Cloudflare, sem a localização nem os dados do aparelho que a câmera grava no arquivo. Depois de aprovada pela nossa equipe, ela aparece para todos com o seu primeiro nome. As fotos são apagadas junto com a sua conta.'],
  ['No aplicativo Android', 'A partir da versão 2.1, o aplicativo pede uma conta: nome, e-mail e senha, guardados como no site. A cidade escolhida, os lugares salvos e os marcados como "Já fui" ficam no seu aparelho. Se o backup do Android estiver ligado, eles também entram na cópia da sua conta Google, que é gerenciada lá. Em Configurações você sai, apaga o histórico de uso ou exclui a conta.'],
  ['Localização', 'Só usamos sua posição quando você autoriza. Para descobrir sua cidade, as coordenadas passam pelo nosso servidor e seguem para o Photon, serviço de mapas baseado no OpenStreetMap.'],
  ['Localização no aplicativo', 'A posição é aproximada, lida apenas quando você toca no botão e mantida só na memória do aparelho. Não a gravamos em nosso banco de dados. A distância até um lugar é calculada no próprio aparelho.'],
  ['Localização no site', 'A posição fica salva no seu navegador, junto com a cidade, e vai ao nosso servidor nas buscas e sugestões para trazer lugares próximos. Para apagá-la do navegador, limpe os dados do site.'],
  ['Buscas', 'O nome de cidade que você digita é enviado ao Photon e ao nosso servidor. No site, a busca por lugares também vai ao nosso servidor. No aplicativo, ela acontece no próprio aparelho, sobre a lista de lugares já baixada.'],
  ['O que medimos no site e no aplicativo', 'Contamos quais lugares são abertos, salvos e compartilhados, os toques em "Ver no mapa" e nas redes do lugar, e quanto cada página demora para aparecer. Esses registros levam a cidade escolhida, um código sorteado no seu navegador ou aparelho e, se você entrou, a sua conta. Não guardamos neles o endereço IP, a sua posição nem o texto das buscas. Servem para melhorar o Unbora e para mostrar primeiro os tipos de lugar de que você gosta. São apagados depois de um ano e, se você excluir a conta, na hora.'],
  ['Com quem compartilhamos', 'Photon, para encontrar cidades, com as coordenadas ou o texto da busca. Google, quando você entra com a conta Google. Groq, que recebe o que você respondeu no guia do site para montar a sugestão. Sentry, que recebe os erros do site, do aplicativo e do servidor, sem nome nem e-mail. Mapas e imagens podem vir direto de outros serviços, como o OpenFreeMap, o Unsplash, a Wikipedia, o Pexels e o site do próprio lugar: eles recebem o endereço IP do seu aparelho, como em qualquer acesso à internet. Não vendemos seus dados.'],
  ['Story e compartilhamento', 'Quando você toca em "Postar no story" ou "Compartilhar" no aplicativo, a imagem ou o texto do lugar vai para o aplicativo que você escolher. Nada é publicado sem você confirmar nele.'],
  ['Segurança e registros', 'A comunicação com o nosso servidor é criptografada. Guardamos o endereço IP por pouco tempo para bloquear abuso e tentativas de invasão. Para encontrar falhas, registramos por 14 dias cada pedido ao servidor: a função usada, o resultado, o tempo e o código da conta, sem nome, e-mail, IP completo ou texto digitado.'],
  ['Seus direitos', 'Você pode pedir acesso, correção ou exclusão dos dados, conforme a LGPD. A conta do site é excluída na hora pela página Excluir conta. Faturas de anúncios são mantidas pelo prazo legal.'],
] as const;

export function PrivacyPage() {
  return (
    <div className="max-w-2xl">
      <h1 className="font-display text-4xl">Política de privacidade</h1>
      <p className="mt-3 text-sm text-muted">Atualizada em 1 de janeiro de 2027.</p>
      {SECTIONS.map(([title, body]) => (
        <section key={title} className="mt-8">
          <h2 className="font-display text-xl">{title}</h2>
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
    </div>
  );
}
