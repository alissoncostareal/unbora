export interface PhotonFeature {
  properties?: { osm_type?: string; osm_id?: number; name?: string; state?: string; country?: string };
  geometry?: { coordinates?: number[] };
}

const OTHER_SCRIPT = /(?!\p{Script=Latin})\p{L}/u;

const id = ({ properties }: PhotonFeature) => `${properties?.osm_type}${properties?.osm_id}`;

/** O mapa da o nome local ("თბილისი"). Quem digitou em letras latinas precisa de um nome que consiga ler. */
export function needsLatinNames(query: string, features: PhotonFeature[]): boolean {
  return !OTHER_SCRIPT.test(query) && features.some(unreadable);
}

/** Troca so os nomes em outra escrita pelos da busca em ingles; "Lisboa" continua "Lisboa". */
export function withLatinNames(features: PhotonFeature[], english: PhotonFeature[]): PhotonFeature[] {
  const byId = new Map(english.map((feature) => [id(feature), feature]));
  return features.map((feature) => (unreadable(feature) ? (byId.get(id(feature)) ?? feature) : feature));
}

function unreadable({ properties }: PhotonFeature): boolean {
  return OTHER_SCRIPT.test(`${properties?.name ?? ''} ${properties?.state ?? ''} ${properties?.country ?? ''}`);
}
