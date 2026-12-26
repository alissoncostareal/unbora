import { useState } from 'react';
import { useNavigate } from 'react-router-dom';

import { CityAutocomplete } from '../components/CityAutocomplete';
import { SEOHead } from '../components/SEOHead';
import type { CityPlace } from '../lib/api';
import { useCity } from '../lib/city';
import { WORLD } from '../lib/worldCities';

const GATE_PHOTO = 'https://images.unsplash.com/photo-1528605248644-14dd04022da1?auto=format&fit=crop&w=1400&q=80';

export function CityGate() {
  const navigate = useNavigate();
  const { locating, locationError, setCity, locate } = useCity();
  function enter(place: CityPlace) {
    setCity(place);
    navigate('/home');
  }

  async function here() {
    if (await locate()) navigate('/home');
  }

  return (
    <main className="lp lp-gate">
      <SEOHead
        title="Unbora · Escolha sua Cidade | Guia Urbano de Lugares e Rolês"
        description="Descubra onde comer, beber e passear na sua cidade por atmosfera e estilo. O guia definitivo de restaurantes, cafeterias e vida noturna com fotos reais."
        keywords="unbora, guia de cidades, onde comer hoje, onde sair hoje, restaurantes fortaleza, bares fortaleza, rolês curitiba"
        canonical="https://unbora.com.br/"
        city=""
      />
      <section className="lp-gate-panel">
        <span className="lp-brand">unbora<b>.</b></span>

        <div className="lp-gate-body">
          <h1>Onde vai ser o rolê de hoje?</h1>
          <p className="lp-gate-sub">Digite sua cidade e veja o que está aberto agora, perto de você.</p>

          <label className="lp-gate-field" htmlFor="written-city">
            <span className="lp-sr">Sua cidade</span>
            <CityAutocomplete onPlace={enter} />
          </label>

          <button type="button" className="lp-gate-locate" disabled={locating} onClick={() => void here()}>
            <svg viewBox="0 0 24 24" aria-hidden><path d="M12 2v3M12 19v3M2 12h3M19 12h3" /><circle cx="12" cy="12" r="6" /></svg>
            {locating ? 'Lendo sua posição' : 'Usar minha localização'}
          </button>
          {locationError ? <p className="lp-gate-error" role="alert">{locationError}</p> : null}
        </div>

        <div className="lp-world">
          <p>Funciona em qualquer cidade do mundo</p>
          <div className="lp-world-track" aria-hidden>
            {[0, 1].map((copy) => (
              <span key={copy}>
                {WORLD.map((place) => (
                  <span key={place.name} lang={place.lang} dir="auto">{place.name}</span>
                ))}
              </span>
            ))}
          </div>
        </div>
      </section>

      <img className="lp-gate-photo" src={GATE_PHOTO} alt="" />
    </main>
  );
}
