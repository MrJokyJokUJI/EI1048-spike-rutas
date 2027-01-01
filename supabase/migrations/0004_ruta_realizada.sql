-- Migración 0004: tabla ruta_realizada (HU24–HU25)
-- Fuente de verdad: ARQUITECTURA.md
-- RLS obligatoria: auth.uid() = usuario_id
-- ON DELETE CASCADE con auth.users para evitar datos huérfanos (HU04)

CREATE TABLE IF NOT EXISTS ruta_realizada (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id UUID NOT NULL DEFAULT auth.uid() REFERENCES auth.users(id) ON DELETE CASCADE,
    origen TEXT NOT NULL,
    destino TEXT NOT NULL,
    modo TEXT NOT NULL,
    distancia_km DOUBLE PRECISION NOT NULL CHECK (distancia_km > 0),
    duracion_min DOUBLE PRECISION NOT NULL CHECK (duracion_min >= 0),
    fecha TIMESTAMPTZ NOT NULL DEFAULT now(),
    trayecto JSONB NOT NULL DEFAULT '[]'::jsonb,
    vehiculo_id UUID REFERENCES vehiculo(id) ON DELETE SET NULL,
    precio_carburante DOUBLE PRECISION,
    coste DOUBLE PRECISION,
    favorito BOOLEAN NOT NULL DEFAULT FALSE
);

-- Índices para optimizar consultas de historial por usuario y fecha, y favoritos
CREATE INDEX IF NOT EXISTS idx_ruta_realizada_usuario_fecha ON ruta_realizada(usuario_id, fecha DESC);
CREATE INDEX IF NOT EXISTS idx_ruta_realizada_favorito ON ruta_realizada(usuario_id, favorito);

-- Seguridad a nivel de fila (RLS)
ALTER TABLE ruta_realizada ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "ruta_realizada_select_own" ON ruta_realizada;
CREATE POLICY "ruta_realizada_select_own"
    ON ruta_realizada FOR SELECT
    USING (auth.uid() = usuario_id);

DROP POLICY IF EXISTS "ruta_realizada_insert_own" ON ruta_realizada;
CREATE POLICY "ruta_realizada_insert_own"
    ON ruta_realizada FOR INSERT
    WITH CHECK (auth.uid() = usuario_id);

DROP POLICY IF EXISTS "ruta_realizada_update_own" ON ruta_realizada;
CREATE POLICY "ruta_realizada_update_own"
    ON ruta_realizada FOR UPDATE
    USING (auth.uid() = usuario_id)
    WITH CHECK (auth.uid() = usuario_id);

DROP POLICY IF EXISTS "ruta_realizada_delete_own" ON ruta_realizada;
CREATE POLICY "ruta_realizada_delete_own"
    ON ruta_realizada FOR DELETE
    USING (auth.uid() = usuario_id);
