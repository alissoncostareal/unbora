import { useEffect, useState, type CSSProperties } from 'react';

import type { GuideData } from '../lib/guide';
import { moodColor, moodPhoto, type HeroPhoto } from '../lib/moodColor';
import { goToSection } from '../lib/scrollSection';

/** O que a pessoa pode sair pra fazer. O titulo e a foto em destaque acompanham. */
const PLANS = ['um café', 'um bar', 'a praia', 'um show', 'jantar'];

/** Primeira tela da home. */
export function NightOut({
  city,
  hero,
  moods,
  selected,
  onPick,
}: {
  city: string;
  hero: HeroPhoto[];
  moods: GuideData['moods'];
  selected: string;
  onPick: (label: string) => void;
}) {
  const place = city.trim() || 'sua cidade';
  const plan = useRotation(PLANS.length, 2600);
  const columns = [hero.filter((_, i) => i % 2 === 0), hero.filter((_, i) => i % 2 === 1)];

  return (
    <section id="intencao" className="px-3 pt-3 pb-16 sm:px-5 sm:pt-5">
      <div className="dusk relative mx-auto grid max-w-7xl overflow-hidden rounded-[2rem] text-white lg:grid-cols-2">
        <div className="relative z-10 flex flex-col justify-center px-6 py-12 sm:px-12 lg:py-20">
          <p className="rise flex items-center gap-2 text-sm font-medium">
            <span className="live-dot h-2 w-2 rounded-full bg-[#ffd27a]" aria-hidden />
            Lugares em {place}
          </p>
          <h1 className="font-display mt-5 text-[clamp(2.9rem,7vw,5.5rem)] leading-[1] font-extrabold tracking-[-0.03em]">
            <span className="rise block" style={{ animationDelay: '80ms' }}>Unbora pra</span>
            <span key={plan} className="swap block text-[#ffd27a]">{PLANS[plan]}?</span>
          </h1>
          <p className="rise mt-6 max-w-md text-lg leading-8 text-white/85" style={{ animationDelay: '180ms' }}>
            Conta como você quer se sentir e a gente sugere onde ir, com o motivo.
          </p>
          <div className="rise mt-8 flex flex-wrap items-center gap-4" style={{ animationDelay: '260ms' }}>
            <button
              type="button"
              className="press cta rounded-full bg-white px-7 py-4 text-base font-bold text-[#3a1650]"
              onClick={() => document.getElementById('humores')?.scrollIntoView({ behavior: 'smooth' })}
            >
              Escolher meu rolê
            </button>
            <button type="button" className="text-sm font-medium underline underline-offset-4" onClick={() => goToSection('como-funciona')}>
              Como funciona
            </button>
          </div>
        </div>

        <div className="reel h-[380px] sm:h-[480px] lg:h-[660px]" aria-hidden>
          <div className="reel-tilt grid grid-cols-2 gap-3 px-3">
            {columns.map((column, index) => (
              <div key={index} className={`drift flex flex-col ${index === 1 ? 'drift-down' : ''}`}>
                {[...column, ...column].map((card, cardIndex) => (
                  <figure key={cardIndex} className="relative mb-3 shrink-0 overflow-hidden rounded-3xl">
                    <img src={card.image} alt="" className="aspect-[3/4] w-full object-cover" />
                    <figcaption className="absolute bottom-3 left-5 rounded-full bg-white px-3 py-1.5 text-xs font-bold text-[#3a1650]">
                      {card.label}
                    </figcaption>
                  </figure>
                ))}
              </div>
            ))}
          </div>
        </div>
      </div>

      <div id="humores" className="mx-auto max-w-7xl scroll-mt-24 pt-14">
        <h2 className="font-display text-3xl font-bold tracking-tight sm:text-5xl">Como você quer se sentir hoje?</h2>
        <div className="mt-7 grid grid-cols-2 gap-3 sm:gap-4 lg:grid-cols-3" role="group" aria-label="Como você quer se sentir depois de sair?">
          {moods.map((mood, index) => (
            <button
              key={mood.label}
              type="button"
              aria-pressed={selected === mood.label}
              onClick={() => onPick(mood.label)}
              style={{ '--i': index % 3, '--mood': moodColor(index).bg } as CSSProperties}
              className="tile reveal press group relative flex aspect-[4/5] min-w-0 flex-col justify-end overflow-hidden rounded-3xl p-4 text-left text-white sm:aspect-[5/4] sm:p-6"
            >
              <img src={mood.image ?? moodPhoto(index)} alt="" loading="lazy" className="tile-photo absolute inset-0 h-full w-full object-cover" />
              <span className="tile-wash absolute inset-0" aria-hidden />
              <span className="font-display relative block text-2xl leading-tight font-extrabold break-words sm:text-4xl">{mood.label}</span>
              <span className="relative mt-1 block text-xs leading-snug text-white sm:text-sm">{mood.note}</span>
            </button>
          ))}
        </div>
      </div>
    </section>
  );
}

function useRotation(count: number, ms: number) {
  const [index, setIndex] = useState(0);
  useEffect(() => {
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return undefined;
    const timer = window.setInterval(() => setIndex((current) => (current + 1) % count), ms);
    return () => window.clearInterval(timer);
  }, [count, ms]);
  return index;
}
