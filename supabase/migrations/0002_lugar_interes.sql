-- Migración 0002: Creación de la tabla lugar_interes (HU06–HU10, HU25)
-- Fuente de verdad: ARQUITECTURA.md
-- RLS obligatoria: auth.uid() = usuario_id
-- ON DELETE CASCADE con auth.users para evitar datos huérfanos (HU04)

CREATE TABLE IF NOT EXISTS lugar_interes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    nombre TEXT NOT NULL,
    latitud DOUBLE PRECISION NOT NULL CHECK (latitud >= -90.0 AND latitud <= 90.0),
    longitud DOUBLE PRECISION NOT NULL CHECK (longitud >= -180.0 AND longitud <= 180.0),
    favorito BOOLEAN NOT NULL DEFAULT FALSE,
    visitas INTEGER NOT NULL DEFAULT 0 CHECK (visitas >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Índices para optimizar consultas por usuario y favoritos
CREATE INDEX IF NOT EXISTS idx_lugar_interes_usuario_id ON lugar_interes(usuario_id);
CREATE INDEX IF NOT EXISTS idx_lugar_interes_favorito ON lugar_interes(usuario_id, favorito);

-- Seguridad a nivel de fila (RLS)
ALTER TABLE lugar_interes ENABLE ROW LEVEL SECURITY;

CREATE POLICY "lugar_interes_select_own"
    ON lugar_interes FOR SELECT
    USING (auth.uid() = usuario_id);

CREATE POLICY "lugar_interes_insert_own"
    ON lugar_interes FOR INSERT
    WITH CHECK (auth.uid() = usuario_id);

CREATE POLICY "lugar_interes_update_own"
    ON lugar_interes FOR UPDATE
    USING (auth.uid() = usuario_id)
    WITH CHECK (auth.uid() = usuario_id);

CREATE POLICY "lugar_interes_delete_own"
    ON lugar_interes FOR DELETE
    USING (auth.uid() = usuario_id);
