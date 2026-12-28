/**
 * Cada cidade no nome e na escrita de quem mora nela (name/lang),
 * com o nome em portugues e o pais para buscar a foto real e abrir a cidade.
 */
export interface WorldCity {
  name: string;
  lang: string;
  city: string;
  country: string;
  latitude: number;
  longitude: number;
}

export const WORLD: WorldCity[] = [
  { name: 'São Paulo', lang: 'pt', city: 'São Paulo', country: 'Brasil', latitude: -23.55, longitude: -46.63 },
  { name: '東京', lang: 'ja', city: 'Tóquio', country: 'Japão', latitude: 35.68, longitude: 139.69 },
  { name: 'Lisboa', lang: 'pt', city: 'Lisboa', country: 'Portugal', latitude: 38.72, longitude: -9.14 },
  { name: 'القاهرة', lang: 'ar', city: 'Cairo', country: 'Egito', latitude: 30.04, longitude: 31.24 },
  { name: 'Москва', lang: 'ru', city: 'Moscou', country: 'Rússia', latitude: 55.76, longitude: 37.62 },
  { name: 'Ciudad de México', lang: 'es', city: 'Cidade do México', country: 'México', latitude: 19.43, longitude: -99.13 },
  { name: '서울', lang: 'ko', city: 'Seul', country: 'Coreia do Sul', latitude: 37.57, longitude: 126.98 },
  { name: 'मुंबई', lang: 'hi', city: 'Mumbai', country: 'Índia', latitude: 19.08, longitude: 72.88 },
  { name: 'Αθήνα', lang: 'el', city: 'Atenas', country: 'Grécia', latitude: 37.98, longitude: 23.73 },
  { name: 'New York', lang: 'en', city: 'Nova Iorque', country: 'Estados Unidos', latitude: 40.71, longitude: -74.01 },
  { name: 'กรุงเทพฯ', lang: 'th', city: 'Bangkok', country: 'Tailândia', latitude: 13.76, longitude: 100.5 },
  { name: 'İstanbul', lang: 'tr', city: 'Istambul', country: 'Turquia', latitude: 41.01, longitude: 28.98 },
  { name: 'תל אביב', lang: 'he', city: 'Tel Aviv', country: 'Israel', latitude: 32.09, longitude: 34.78 },
  { name: '北京', lang: 'zh', city: 'Pequim', country: 'China', latitude: 39.9, longitude: 116.41 },
  { name: 'Paris', lang: 'fr', city: 'Paris', country: 'França', latitude: 48.86, longitude: 2.35 },
  { name: 'Hà Nội', lang: 'vi', city: 'Hanói', country: 'Vietnã', latitude: 21.03, longitude: 105.85 },
  { name: 'Nairobi', lang: 'sw', city: 'Nairóbi', country: 'Quênia', latitude: -1.29, longitude: 36.82 },
  { name: 'Berlin', lang: 'de', city: 'Berlim', country: 'Alemanha', latitude: 52.52, longitude: 13.4 },
  { name: 'Buenos Aires', lang: 'es', city: 'Buenos Aires', country: 'Argentina', latitude: -34.6, longitude: -58.38 },
  { name: 'Київ', lang: 'uk', city: 'Kiev', country: 'Ucrânia', latitude: 50.45, longitude: 30.52 },
];
