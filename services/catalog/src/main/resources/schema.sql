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
-- foto da Wikimedia, achada pelo item do Wikidata; o credito e obrigatorio
ALTER TABLE catalog_place ADD COLUMN IF NOT EXISTS photo_credit text;
ALTER TABLE catalog_place ADD COLUMN IF NOT EXISTS photo_page text;
ALTER TABLE catalog_place ADD COLUMN IF NOT EXISTS wikidata text;
ALTER TABLE catalog_place ADD COLUMN IF NOT EXISTS wikidata_checked_at timestamptz;
CREATE INDEX IF NOT EXISTS catalog_place_wikidata ON catalog_place (wikidata) WHERE wikidata IS NOT NULL;
CREATE INDEX IF NOT EXISTS catalog_place_unseen_site ON catalog_place (website) WHERE website IS NOT NULL AND photo_checked_at IS NULL;
CREATE INDEX IF NOT EXISTS catalog_place_website ON catalog_place (website) WHERE website IS NOT NULL;
-- nenhuma consulta busca pelo nome da cidade
DROP INDEX IF EXISTS catalog_place_city;
CREATE INDEX IF NOT EXISTS catalog_place_position ON catalog_place (latitude, longitude);
-- regioes ja importadas; a chave e a celula de ~11 km do centro pedido
CREATE TABLE IF NOT EXISTS catalog_region (
  cell        text PRIMARY KEY,
  imported_at timestamptz NOT NULL DEFAULT now(),
  places      integer NOT NULL
);
-- versao da consulta que trouxe a regiao; as antigas sao refeitas em segundo plano
ALTER TABLE catalog_region ADD COLUMN IF NOT EXISTS import_version integer NOT NULL DEFAULT 1;
-- ultima busca na regiao; as paradas saem do banco (RegionCleanup)
ALTER TABLE catalog_region ADD COLUMN IF NOT EXISTS used_at timestamptz NOT NULL DEFAULT now();
-- Instagram ou Facebook do lugar, e quando a regiao foi completada com a Overture Maps
ALTER TABLE catalog_place ADD COLUMN IF NOT EXISTS social text;
ALTER TABLE catalog_region ADD COLUMN IF NOT EXISTS overture_at timestamptz;
-- nome e cozinha sem acento, prontos para a busca por palavra; a regra e a de Ranker.mentions
ALTER TABLE catalog_place ADD COLUMN IF NOT EXISTS words text GENERATED ALWAYS AS (' ' || lower(regexp_replace(normalize(name || ' ' || replace(coalesce(cuisine, ''), '_', ' '), NFD), '[\u0300-\u036f]', '', 'g'))) STORED;
-- limpa as linhas mortas aos poucos: no padrao (20%), uma tabela de milhoes acumularia centenas de milhares
ALTER TABLE catalog_place SET (autovacuum_vacuum_scale_factor = 0.05, autovacuum_analyze_scale_factor = 0.02);
