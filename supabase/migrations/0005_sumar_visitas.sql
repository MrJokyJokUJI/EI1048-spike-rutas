-- Migración 0005: suma atómica de visitas a lugares de interés (HU10)
-- Fuente de verdad: ARQUITECTURA.md
-- Requiere 0002_lugar_interes.sql.
-- SECURITY INVOKER: se aplica la RLS de lugar_interes, cada usuario solo suma en sus lugares.

CREATE OR REPLACE FUNCTION public.sumar_visitas(lugar_ids UUID[])
RETURNS void
LANGUAGE sql
SECURITY INVOKER
SET search_path = ''
AS $$
    UPDATE public.lugar_interes
    SET visitas = visitas + 1
    WHERE id = ANY(lugar_ids) AND usuario_id = auth.uid();
$$;

REVOKE EXECUTE ON FUNCTION public.sumar_visitas(UUID[]) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.sumar_visitas(UUID[]) TO authenticated;
