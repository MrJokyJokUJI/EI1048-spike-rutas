-- Migración 0003: tabla ruta_guardada (HU21–HU23, HU25)
-- Fuente de verdad: ARQUITECTURA.md
-- La tabla ya existía en el spike (supabase/schema.sql): se crea si no existe
-- y se añaden las columnas nuevas (trayecto y favorito) si faltan.
-- RLS obligatoria: auth.uid() = usuario_id
-- ON DELETE CASCADE con auth.users para evitar datos huérfanos (HU04)

CREATE TABLE IF NOT EXISTS ruta_guardada (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id UUID NOT NULL DEFAULT auth.uid() REFERENCES auth.users(id) ON DELETE CASCADE,
    origen TEXT NOT NULL,
    destino TEXT NOT NULL,
    modo TEXT NOT NULL,
    distancia_km DOUBLE PRECISION NOT NULL CHECK (distancia_km > 0),
    duracion_min DOUBLE PRECISION NOT NULL CHECK (duracion_min >= 0),
    creada_en TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- Geometría del trayecto: lista de puntos [{"lat": ..., "lon": ...}, ...]
ALTER TABLE ruta_guardada ADD COLUMN IF NOT EXISTS trayecto JSONB NOT NULL DEFAULT '[]'::jsonb;
ALTER TABLE ruta_guardada ADD COLUMN IF NOT EXISTS favorito BOOLEAN NOT NULL DEFAULT FALSE;

-- Índices para optimizar consultas por usuario y favoritos
CREATE INDEX IF NOT EXISTS idx_ruta_guardada_usuario_id ON ruta_guardada(usuario_id);
CREATE INDEX IF NOT EXISTS idx_ruta_guardada_favorito ON ruta_guardada(usuario_id, favorito);

-- Seguridad a nivel de fila (RLS)
ALTER TABLE ruta_guardada ENABLE ROW LEVEL SECURITY;

-- La política única del spike se sustituye por una por operación, como en el resto de tablas
DROP POLICY IF EXISTS "solo las mias" ON ruta_guardada;

DROP POLICY IF EXISTS "ruta_guardada_select_own" ON ruta_guardada;
CREATE POLICY "ruta_guardada_select_own"
    ON ruta_guardada FOR SELECT
    USING (auth.uid() = usuario_id);

DROP POLICY IF EXISTS "ruta_guardada_insert_own" ON ruta_guardada;
CREATE POLICY "ruta_guardada_insert_own"
    ON ruta_guardada FOR INSERT
    WITH CHECK (auth.uid() = usuario_id);

DROP POLICY IF EXISTS "ruta_guardada_update_own" ON ruta_guardada;
CREATE POLICY "ruta_guardada_update_own"
    ON ruta_guardada FOR UPDATE
    USING (auth.uid() = usuario_id)
    WITH CHECK (auth.uid() = usuario_id);

DROP POLICY IF EXISTS "ruta_guardada_delete_own" ON ruta_guardada;
CREATE POLICY "ruta_guardada_delete_own"
    ON ruta_guardada FOR DELETE
    USING (auth.uid() = usuario_id);
