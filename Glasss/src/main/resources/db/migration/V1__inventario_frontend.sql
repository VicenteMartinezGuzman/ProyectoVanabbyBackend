-- Ejecutar una sola vez en PostgreSQL antes de desplegar la nueva API.
ALTER TABLE ingrediente
    ADD COLUMN IF NOT EXISTS categoria VARCHAR(80),
    ADD COLUMN IF NOT EXISTS stock_minimo NUMERIC(12,3) NOT NULL DEFAULT 0;
