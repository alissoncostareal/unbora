import { useEffect, useState } from 'react';

import { fetchCityPhotos, type CityPhoto } from '../lib/cityPhotos';
import type { HeroPhoto } from '../lib/moodColor';
import './landing.css';

export function useCityPhotos(city: string) {
  const [photos, setPhotos] = useState<CityPhoto[]>([]);
  useEffect(() => {
    const control = new AbortController();
    setPhotos([]);
    if (city.trim()) fetchCityPhotos(city, control.signal).then(setPhotos).catch(() => undefined);
    return () => control.abort();
  }, [city]);
  return photos;
}

/** Fundo em movimento: fotos da cidade, ou as do admin enquanto nao houver. */
export function CitySlides({ photos, fallback }: { photos: CityPhoto[]; fallback: HeroPhoto[] }) {
  const slides: CityPhoto[] = photos.length
    ? photos
    : fallback.flatMap((item) => (item.image ? [{ image: item.image }] : [])).slice(0, 3);
  return (
    <>
      {slides.map((slide, index) => (
        <img
          key={slide.image}
          className={`lp-slide lp-slides-${slides.length}`}
          style={{ animationDelay: `${index * 6}s` }}
          src={slide.image}
          alt=""
        />
      ))}
      <div className="lp-veil" />
    </>
  );
}

export function PhotoCredits({ photos }: { photos: CityPhoto[] }) {
  if (!photos.length) return null;
  const names = [...new Set(photos.map((item) => item.credit).filter(Boolean))].join('; ');
  return <small className="lp-credit">Fotos: {names}</small>;
}
