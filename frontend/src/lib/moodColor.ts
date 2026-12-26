/** Cor e foto padrao. O admin troca as fotos em "Formulario do Guia". `ink` garante contraste sobre `bg`. */
export interface HeroPhoto {
  label: string;
  image?: string;
}

export const photo = (id: string, width: number) =>
  `https://images.unsplash.com/photo-${id}?auto=format&fit=crop&w=${width}&q=75`;

const MOODS = [
  { bg: '#0f8a6a', ink: '#ffffff', photo: '1509042239860-f550ce710b93' },
  { bg: '#d6336c', ink: '#ffffff', photo: '1501281668745-f7f57925c3b4' },
  { bg: '#5b3fd6', ink: '#ffffff', photo: '1539635278303-d4002c07eae3' },
  { bg: '#b3204f', ink: '#ffffff', photo: '1510812431401-41d2bd2722f3' },
  { bg: '#c2560c', ink: '#ffffff', photo: '1488459716781-31db52582fe9' },
  { bg: '#0b7ea8', ink: '#ffffff', photo: '1519046904884-53103b34b206' },
];

const wrap = (index: number) => ((index % MOODS.length) + MOODS.length) % MOODS.length;

export const moodColor = (index: number) => MOODS[wrap(index)];

export const moodPhoto = (index: number) => photo(MOODS[wrap(index)].photo, 800);

export const defaultHero: HeroPhoto[] = [
  { label: 'Café com a turma', image: photo('1495474472287-4d71bcdd2085', 500) },
  { label: 'Música ao vivo', image: photo('1506157786151-b8491531f063', 500) },
  { label: 'Drinks no balcão', image: photo('1551024709-8f23befc6f87', 500) },
  { label: 'Fim de tarde', image: photo('1529333166437-7750a6dd5a70', 500) },
  { label: 'Comer junto', image: photo('1555939594-58d7cb561ad1', 500) },
  { label: 'Brinde no jantar', image: photo('1527529482837-4698179dc6ce', 500) },
  { label: 'Pé na areia', image: photo('1473116763249-2faaef81ccda', 500) },
  { label: 'Feira do bairro', image: photo('1533900298318-6b8da08a523e', 500) },
];
