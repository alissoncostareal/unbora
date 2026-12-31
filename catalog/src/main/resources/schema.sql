CREATE TABLE IF NOT EXISTS catalog_place (
  id            text PRIMARY KEY,
  city          text NOT NULL,
  name          text NOT NULL,
  type          text NOT NULL,
  cuisine       text,
  address       text,
  latitude      double precision NOT NULL,
  longitude     double precision NOT NULL,
  opening_hours text,
  website       text,
  source        text NOT NULL DEFAULT 'osm',
  updated_at    timestamptz NOT NULL DEFAULT now()
);
-- foto achada no site do proprio lugar
ALTER TABLE catalog_place ADD COLUMN IF NOT EXISTS photo_url text;
ALTER TABLE catalog_place ADD COLUMN IF NOT EXISTS photo_checked_at timestamptz;
CREATE INDEX IF NOT EXISTS catalog_place_website ON catalog_place (website) WHERE website IS NOT NULL;
CREATE INDEX IF NOT EXISTS catalog_place_city ON catalog_place (lower(city));
CREATE INDEX IF NOT EXISTS catalog_place_position ON catalog_place (latitude, longitude);
-- regioes ja importadas; a chave e a celula de ~11 km do centro pedido
CREATE TABLE IF NOT EXISTS catalog_region (
  cell        text PRIMARY KEY,
  imported_at timestamptz NOT NULL DEFAULT now(),
  places      integer NOT NULL
);
