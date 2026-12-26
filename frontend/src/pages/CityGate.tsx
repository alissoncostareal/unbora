import { useState } from 'react';
import { useNavigate } from 'react-router-dom';

import { CityAutocomplete } from '../components/CityAutocomplete';
import { SEOHead } from '../components/SEOHead';
import type { CityPlace } from '../lib/api';
import { formatPlace, placeArea, useCity } from '../lib/city';

export function CityGate() {
  const navigate = useNavigate();
  const { city, region, country, modelCity, locating, locationError, setCity, locate } = useCity();
  const area = placeArea(city, region);
  const placeLine = area ? formatPlace(city, region) : [city, country].filter(Boolean).join(', ');

  function enter(place: CityPlace = { city, region, country: country || 'Brasil' }) {
    setCity(place);
    navigate('/home');
  }

  return (
    <main className="wall flex min-h-dvh w-full flex-col">
      <SEOHead
        title="Unbora · Escolha sua Cidade | Guia Urbano de Lugares e Rolês"
        description="Descubra onde comer, beber e passear na sua cidade por atmosfera e estilo. O guia definitivo de restaurantes, cafeterias e vida noturna com fotos reais."
        keywords="unbora, guia de cidades, onde comer hoje, onde sair hoje, restaurantes fortaleza, bares fortaleza, rolês curitiba"
        canonical="https://unbora.com.br/"
        city={city}
      />
      <div className="mx-auto flex w-full max-w-3xl flex-1 flex-col px-4 py-8 sm:px-6 sm:py-10">
        <p className="break-words px-1 text-center text-[11px] tracking-[0.12em] text-muted uppercase sm:tracking-[0.2em]">
          {modelCity ? `Cidade modelo · ${city}` : placeLine}
        </p>
        <div className="mx-auto mt-2 h-px w-12 bg-[#e7dfd8]" />

        <div className="step-in mx-auto mt-8 w-full min-w-0 max-w-xl rounded-[2rem] bg-white p-4 shadow-[0_30px_60px_-40px_rgb(58_22_80/0.45)] sm:mt-12 sm:p-8 md:p-12">
          <h1 className="font-display text-center text-4xl leading-tight font-extrabold tracking-tight text-balance sm:text-6xl">Onde você está?</h1>
          <p className="mt-2 text-center text-sm text-muted">Escolha sua cidade.</p>

          <div className="mt-8 text-center">
            <p key={city} className="city-in dusk font-display rounded-2xl px-4 py-5 text-4xl font-extrabold break-words text-white sm:text-5xl">{city.trim() || 'Sua cidade'}</p>
            <p className="mt-1 text-sm text-muted">{modelCity ? 'Cidade modelo, enquanto a sua não carrega.' : (area || country)}</p>
            <button
              type="button"
              disabled={locating}
              className="mt-6 text-sm underline decoration-ink/30 underline-offset-4 hover:decoration-ink disabled:opacity-60"
              onClick={() => void locate()}
            >
              {locating ? 'Lendo sua posição' : 'Sugerir a cidade onde estou'}
            </button>
            {locationError ? <p className="mt-3 text-sm text-coral">{locationError}</p> : null}
            <label className="mt-8 block text-left text-sm text-muted" htmlFor="written-city">
              Escreva qualquer cidade
              <CityAutocomplete onPlace={setCity} />
            </label>
          </div>
        </div>
      </div>

      <div className="border-t border-[#ecdfe6]">
        <div className="mx-auto flex w-full max-w-3xl items-center justify-end px-6 py-8">
          <button
            type="button"
            className="press dusk h-14 rounded-full px-8 text-base font-bold text-white"
            onClick={() => enter()}
          >
            Continuar →
          </button>
        </div>
      </div>
    </main>
  );
}
