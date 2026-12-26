import { useState } from 'react';
import { useNavigate } from 'react-router-dom';

import { CityAutocomplete } from '../components/CityAutocomplete';
import { CitySlides, PhotoCredits, useCityPhotos } from '../components/CitySlides';
import { SEOHead } from '../components/SEOHead';
import type { CityPlace } from '../lib/api';
import { formatPlace, placeArea, useCity } from '../lib/city';
import { getGuide } from '../lib/guide';

export function CityGate() {
  const navigate = useNavigate();
  const { city, region, country, modelCity, locating, locationError, setCity, locate } = useCity();
  const photos = useCityPhotos(city);
  const area = placeArea(city, region);
  const placeLine = area ? formatPlace(city, region) : [city, country].filter(Boolean).join(', ');

  function enter(place: CityPlace = { city, region, country: country || 'Brasil' }) {
    setCity(place);
    navigate('/home');
  }

  return (
    <main className="lp lp-hero lp-gate">
      <SEOHead
        title="Unbora · Escolha sua Cidade | Guia Urbano de Lugares e Rolês"
        description="Descubra onde comer, beber e passear na sua cidade por atmosfera e estilo. O guia definitivo de restaurantes, cafeterias e vida noturna com fotos reais."
        keywords="unbora, guia de cidades, onde comer hoje, onde sair hoje, restaurantes fortaleza, bares fortaleza, rolês curitiba"
        canonical="https://unbora.com.br/"
        city={city}
      />
      <CitySlides photos={photos} fallback={getGuide().hero} />
      <div className="lp-w lp-nav">
        <span className="lp-brand">unbora<b>.</b></span>
      </div>

      <div className="lp-w lp-gate-body">
        <p className="lp-gate-kicker">{modelCity ? 'Cidade modelo, enquanto a sua não carrega' : placeLine}</p>
        <h1>Onde você está?</h1>
        <p key={city} className="city-in lp-gate-city">{city.trim() || 'Sua cidade'}<b>.</b></p>

        <div className="lp-gate-actions">
          <button type="button" className="lp-go" onClick={() => enter()}>
            Continuar
          </button>
          <button type="button" className="lp-gate-locate" disabled={locating} onClick={() => void locate()}>
            {locating ? 'Lendo sua posição' : 'Usar onde estou'}
          </button>
        </div>
        {locationError ? <p className="lp-gate-error" role="alert">{locationError}</p> : null}

        <label className="lp-gate-field" htmlFor="written-city">
          Ou escreva qualquer cidade
          <CityAutocomplete onPlace={setCity} />
        </label>
      </div>
      <PhotoCredits photos={photos} />
    </main>
  );
}
