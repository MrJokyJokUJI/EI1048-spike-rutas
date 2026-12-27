-- Migración 0004: función para que un usuario elimine su propia cuenta (HU04)
-- Fuente de verdad: ARQUITECTURA.md
-- Borra el usuario de auth.users; sus lugares, vehículos y rutas caen por ON DELETE CASCADE.
-- SECURITY DEFINER porque el usuario no tiene permisos sobre auth.users: solo puede borrar
-- la cuenta de su propio token (auth.uid()), nunca la de otro.

CREATE OR REPLACE FUNCTION public.eliminar_cuenta()
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
BEGIN
    IF auth.uid() IS NULL THEN
        RAISE EXCEPTION 'No hay ninguna sesión activa';
    END IF;
    DELETE FROM auth.users WHERE id = auth.uid();
END;
$$;

REVOKE EXECUTE ON FUNCTION public.eliminar_cuenta() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.eliminar_cuenta() TO authenticated;
