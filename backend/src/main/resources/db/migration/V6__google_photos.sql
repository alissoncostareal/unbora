-- Fotos do Google Maps: so o codigo do lugar e guardado, nunca a foto, e o uso do mes e contado.
CREATE TABLE IF NOT EXISTS google_place_match (
    place_id TEXT PRIMARY KEY,
    google_id TEXT,
    checked_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS google_usage (
    month TEXT NOT NULL,
    kind TEXT NOT NULL,
    used INTEGER NOT NULL,
    PRIMARY KEY (month, kind)
);
