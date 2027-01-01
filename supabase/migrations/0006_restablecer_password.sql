-- Migración 0006: restablecimiento y cambio de contraseña mediante código de seguridad (HU05)
-- Fuente de verdad: ARQUITECTURA.md
-- Permite solicitar un código de verificación y actualizar el hash bcrypt en auth.users
-- sin sesión activa, validando el código en servidor (SECURITY DEFINER).
-- ON DELETE CASCADE con auth.users para evitar datos huérfanos (HU04).

CREATE EXTENSION IF NOT EXISTS pgcrypto WITH SCHEMA extensions;

CREATE TABLE IF NOT EXISTS public.password_reset_codes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    email TEXT NOT NULL,
    codigo TEXT NOT NULL,
    usado BOOLEAN NOT NULL DEFAULT FALSE,
    expira_en TIMESTAMPTZ NOT NULL DEFAULT (now() + interval '15 minutes'),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_password_reset_codes_email
    ON public.password_reset_codes (lower(email), usado, expira_en);

-- RLS habilitada sin políticas directas: solo las funciones SECURITY DEFINER acceden a esta tabla.
ALTER TABLE public.password_reset_codes ENABLE ROW LEVEL SECURITY;

CREATE OR REPLACE FUNCTION public.solicitar_restablecimiento_password(p_email TEXT)
RETURNS TEXT
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_usuario_id UUID;
    v_codigo TEXT;
BEGIN
    SELECT id INTO v_usuario_id
    FROM auth.users
    WHERE lower(email) = lower(trim(p_email))
    LIMIT 1;

    IF v_usuario_id IS NULL THEN
        RAISE EXCEPTION 'USUARIO_NO_ENCONTRADO' USING ERRCODE = 'P0002';
    END IF;

    UPDATE public.password_reset_codes
    SET usado = TRUE
    WHERE usuario_id = v_usuario_id AND usado = FALSE;

    v_codigo := lpad((floor(random() * 900000) + 100000)::int::text, 6, '0');

    INSERT INTO public.password_reset_codes (usuario_id, email, codigo)
    VALUES (v_usuario_id, lower(trim(p_email)), v_codigo);

    RETURN v_codigo;
END;
$$;

CREATE OR REPLACE FUNCTION public.cambiar_password_con_codigo(
    p_email TEXT,
    p_codigo TEXT,
    p_nueva_password TEXT
)
RETURNS void
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = ''
AS $$
DECLARE
    v_registro_id UUID;
    v_usuario_id UUID;
BEGIN
    IF p_nueva_password IS NULL OR length(p_nueva_password) < 6 THEN
        RAISE EXCEPTION 'CONTRASENA_INVALIDA' USING ERRCODE = '22023';
    END IF;

    SELECT id, usuario_id INTO v_registro_id, v_usuario_id
    FROM public.password_reset_codes
    WHERE lower(email) = lower(trim(p_email))
      AND codigo = trim(p_codigo)
      AND usado = FALSE
      AND expira_en > now()
    ORDER BY created_at DESC
    LIMIT 1;

    IF v_registro_id IS NULL THEN
        RAISE EXCEPTION 'CODIGO_VERIFICACION_INCORRECTO' USING ERRCODE = 'P0001';
    END IF;

    UPDATE public.password_reset_codes
    SET usado = TRUE
    WHERE id = v_registro_id;

    UPDATE auth.users
    SET encrypted_password = extensions.crypt(p_nueva_password, extensions.gen_salt('bf')),
        updated_at = now()
    WHERE id = v_usuario_id;
END;
$$;

REVOKE EXECUTE ON FUNCTION public.solicitar_restablecimiento_password(TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.solicitar_restablecimiento_password(TEXT) TO anon, authenticated;

REVOKE EXECUTE ON FUNCTION public.cambiar_password_con_codigo(TEXT, TEXT, TEXT) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION public.cambiar_password_con_codigo(TEXT, TEXT, TEXT) TO anon, authenticated;
