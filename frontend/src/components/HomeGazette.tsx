import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';

import { fetchTestimonialSettings, type TestimonialSettings } from '../lib/api';
import { goToSection, homeSections } from '../lib/scrollSection';


const DEFAULT_TESTIMONIALS: TestimonialSettings = {
  id: 'default',
  enabled: true,
  kicker: 'Perspectivas reais',
  headline: 'A cidade redigida por quem caminha nela',
  description: 'Nossos correspondentes e leitores ativos compartilham a percepção sensorial de suas rotinas semanais por Fortaleza.',
  items: [
    {
      id: 'default-1',
      name: 'Lívia Vasconcelos',
      role: 'Arquiteta',
      city: 'Fortaleza',
      mark: 'L',
      rating: 5,
      active: true,
      text: 'No Unbora encontrei cafés e refúgios com acústica e iluminação perfeitas para debater projetos sem disputar volume.',
    },
    {
      id: 'default-2',
      name: 'Matheus Alencar',
      role: 'Designer gráfico',
      city: 'Fortaleza',
      mark: 'M',
      rating: 5,
      active: true,
      text: 'O filtro por intenção mudou minhas noites. Quando quero apenas vinho e conversa sem pressa, a curadoria é certeira.',
    },
    {
      id: 'default-3',
      name: 'Dra. Clara Mendes',
      role: 'Pesquisadora',
      city: 'Fortaleza',
      mark: 'C',
      rating: 5,
      active: true,
      text: 'O ritmo das recomendações foge do óbvio comercial. É uma curadoria editorial com alma e contexto local.',
    },
  ],
};

export function HomeGazette({ city }: { city: string }) {
  const placeName = city.trim() || 'sua cidade';
  const [testimonialSettings, setTestimonialSettings] = useState<TestimonialSettings | null>(DEFAULT_TESTIMONIALS);

  useEffect(() => {
    let cancelled = false;
    fetchTestimonialSettings()
      .then((data) => {
        if (!cancelled && data) {
          setTestimonialSettings(data);
        }
      })
      .catch(() => {});
    return () => {
      cancelled = true;
    };
  }, []);

  const activeItems = testimonialSettings?.items?.filter((item) => item.active !== false) ?? [];
  const showTestimonials = Boolean(testimonialSettings?.enabled !== false && activeItems.length > 0);

  return (
    <div>
      <section id="como-funciona" className="mx-3 rounded-[2rem] bg-[#2a1240] px-6 py-20 text-white sm:mx-5 lg:py-28">
        <div className="mx-auto max-w-7xl">
          <div>
            <h2 className="max-w-[18ch] font-display font-extrabold leading-[1.05] tracking-tight text-4xl sm:text-6xl">
              {placeName === 'sua cidade' ? 'Sua cidade' : placeName} tem lugar de sobra. Você não precisa ver todos.
            </h2>
            <p className="mt-6 max-w-3xl text-[17px] leading-8">
              Diz como você está, com quem vai e quanto tempo tem. O Unbora indica um lugar real, com endereço e o motivo da escolha.
            </p>
          </div>
        </div>
        <div className="relative mx-auto mt-16 grid max-w-7xl gap-10 pt-8 md:grid-cols-3">
          <div className="thread absolute inset-x-0 top-0 h-px bg-[#ffd27a]" aria-hidden />
          <Principle
            title="Pelo momento"
            text="A primeira pergunta é como você quer passar a próxima hora: quieto, animado, com alguém ou sozinho. A sugestão começa por aí."
          />
          <Principle
            title="Um lugar, não uma lista"
            text="A resposta vem com nome e endereço. Do endereço você abre o mapa e vê como chegar antes de decidir se sai."
          />
          <Principle
            title="Com o motivo"
            text="Junto da sugestão vem o porquê daquele lugar. Se não fizer sentido, pede outra. A decisão de sair continua sua."
          />
        </div>
      </section>

      {showTestimonials ? (
        <section id="perspectivas" className="px-6 py-20 lg:py-28">
          <div className="mx-auto grid max-w-7xl items-baseline gap-8 lg:grid-cols-12">
            <div className="lg:col-span-8">
              <p className="flex items-center gap-2 text-[11px] font-semibold tracking-[0.16em] text-[#8a1c9c] uppercase">
                <span className="grid h-4 w-4 place-items-center rounded-xl bg-[#8a1c9c] text-[10px] text-white">”</span>
                {testimonialSettings?.kicker || 'Perspectivas reais'}
              </p>
              <h2 className="mt-2 font-display font-extrabold leading-[1.05] tracking-tight text-4xl sm:text-6xl">
                {testimonialSettings?.headline || 'A cidade redigida por quem caminha nela'}
              </h2>
            </div>
            {testimonialSettings?.description ? (
              <p className="text-sm leading-6 text-[#55433e] lg:col-span-4">
                {testimonialSettings.description}
              </p>
            ) : null}
          </div>
          <div className="mx-auto mt-12 grid max-w-7xl gap-6 md:grid-cols-3">
            {activeItems.map((voice, index) => (
              <article key={voice.id || voice.name || index} className="flex flex-col justify-between rounded-xl rounded-3xl bg-white p-6 shadow-[0_24px_50px_-36px_rgb(58_22_80/0.5)]">
                <div>
                  <p className="mb-4 flex gap-1 text-[#8a1c9c]" aria-label="Avaliação cinco estrelas">
                    {Array.from({ length: voice.rating || 5 }, (_, i) => <Star key={i} />)}
                  </p>
                  <p className="text-[15px] leading-7 text-[#1e1b19] italic">“{voice.text}”</p>
                </div>
                <div className="mt-8 flex items-center gap-3 border-t border-[#eee7e3] pt-4">
                  <span className="grid h-10 w-10 place-items-center rounded-xl bg-[#e8d2c8] font-medium text-[#8a1c9c]">
                    {voice.mark || (voice.name ? voice.name.charAt(0).toUpperCase() : 'U')}
                  </span>
                  <span>
                    <span className="block text-[18px] leading-6">{voice.name}</span>
                    <span className="text-[11px] font-semibold tracking-[0.1em] text-[#55433e] uppercase">
                      {[voice.role, voice.city || 'Fortaleza'].filter(Boolean).join(' · ')}
                    </span>
                  </span>
                </div>
              </article>
            ))}
          </div>
        </section>
      ) : null}

      <section className="dusk mx-3 rounded-[2rem] px-6 py-20 text-white sm:mx-5 lg:py-28">
        <div className="mx-auto max-w-7xl text-center">
          <h2 className="mx-auto max-w-[18ch] font-display font-extrabold leading-[1.05] tracking-tight text-4xl sm:text-6xl">
            Pronto para viver {placeName === 'sua cidade' ? 'a cidade' : placeName} fora dos feeds genéricos?
          </h2>
          <p className="mx-auto mt-4 max-w-xl text-[17px] leading-8">
            Crie uma conta e volte aos lugares que combinaram com você.
          </p>
          <div className="mt-8 flex flex-col items-center justify-center gap-3 sm:flex-row">
            <Link to="/register" className="inline-flex press h-12 items-center rounded-full bg-white px-8 text-base font-bold text-[#3a1650]">
              Criar conta gratuita
            </Link>
            <a
              href="#intencao"
              onClick={(event) => {
                event.preventDefault();
                goToSection('intencao');
              }}
              className="inline-flex press h-12 items-center rounded-full border border-white/60 px-8 text-base font-bold"
            >
              Escolher um humor
            </a>
          </div>
        </div>
      </section>

      <footer className="bg-paper px-6 pt-16 pb-10">
        <div className="mx-auto grid max-w-7xl gap-10 md:grid-cols-12">
          <div className="md:col-span-5">
            <p className="text-[22px]">
              Unbora <span className="ml-2 text-[11px] font-semibold tracking-[0.14em] text-[#8a1c9c] uppercase">Edição {placeName}</span>
            </p>
            <p className="mt-3 max-w-sm text-sm leading-6 text-[#55433e]">
              Guia independente de lugares, arquitetura cotidiana e cultura gastronômica, onde você estiver.
            </p>
          </div>
          <div className="flex flex-col gap-2 text-sm md:col-span-3">
            <p className="mb-1 text-[11px] font-semibold tracking-[0.14em] text-[#55433e] uppercase">Cadernos</p>
            {homeSections.filter((s) => s.id !== 'perspectivas' || showTestimonials).map((section) => (
              <a
                key={section.id}
                href={`#${section.id}`}
                onClick={(event) => {
                  event.preventDefault();
                  goToSection(section.id);
                }}
                className="hover:text-[#8a1c9c]"
              >
                {section.label}
              </a>
            ))}
          </div>
          <div className="text-sm text-[#55433e] md:col-span-4">
            <p className="mb-2 text-[11px] font-semibold tracking-[0.14em] uppercase">Expediente</p>
            <p>Redigido a partir da cidade de quem lê.</p>
            <p className="mt-3">
              <Link to="/login" className="hover:text-[#8a1c9c]">Entrar</Link>
              <span className="mx-2">·</span>
              <Link to="/register" className="hover:text-[#8a1c9c]">Cadastrar</Link>
            </p>
          </div>
        </div>
        <div className="mx-auto mt-10 flex max-w-7xl flex-col justify-between gap-2 border-t border-[#e3dbd2] pt-4 text-[11px] font-semibold tracking-[0.1em] text-[#55433e] uppercase sm:flex-row">
          <p>© {new Date().getFullYear()} Unbora. Circulação aberta.</p>
          <p>Lugares: colaboradores do OpenStreetMap.</p>
        </div>
      </footer>
    </div>
  );
}

function Principle({ title, text }: { title: string; text: string }) {
  return (
    <article>
      <h3 className="font-display text-2xl font-bold text-[#ffd27a]">{title}</h3>
      <p className="mt-3 max-w-[38ch] text-base leading-7 text-white/80">{text}</p>
    </article>
  );
}

function Star() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor" aria-hidden>
      <path d="M12 3l2.7 5.5 6.1.9-4.4 4.3 1 6.1L12 16.9 6.6 19.8l1-6.1L3.2 9.4l6.1-.9L12 3z" />
    </svg>
  );
}
