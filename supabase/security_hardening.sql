-- =============================================================================
-- UniFocus | Hardening de Seguranca no Supabase (PostgreSQL + RLS)
-- =============================================================================
-- Execute a PARTE 1 imediatamente no SQL Editor do Supabase. Ela e 100%
-- compativel com o app atual (v1.0.0) e endurece validacoes, permissoes e RLS.
--
-- A PARTE 2 e o blueprint recomendado para a proxima versao em producao na
-- Play Store: migracao do modelo x-sync-code para Supabase Auth (JWT + auth.uid()).
-- =============================================================================

-- -----------------------------------------------------------------------------
-- PARTE 1: ENDURECIMENTO IMEDIATO (COMPATIVEIS COM A VERSAO ATUAL DO APP)
-- -----------------------------------------------------------------------------

-- 1. Garante RLS obrigatorio inclusive para owner da tabela
ALTER TABLE public.projects ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.projects FORCE ROW LEVEL SECURITY;

-- 2. Indice em sync_code para evitar full-table scan (protecao contra DoS)
CREATE INDEX IF NOT EXISTS idx_projects_sync_code ON public.projects (sync_code);

-- 3. Restricoes de formato e tamanho no banco (impede payloads abusivos e codigos fracos)
ALTER TABLE public.projects
    DROP CONSTRAINT IF EXISTS chk_projects_sync_code_format,
    ADD CONSTRAINT chk_projects_sync_code_format
        CHECK (sync_code ~ '^UF-([A-Z0-9]{4}-){2,3}[A-Z0-9]{4}$');

ALTER TABLE public.projects
    DROP CONSTRAINT IF EXISTS chk_projects_lengths,
    ADD CONSTRAINT chk_projects_lengths
        CHECK (
            char_length(nome) BETWEEN 1 AND 120
            AND char_length(disciplina) <= 120
            AND char_length(data_inicio) <= 10
            AND char_length(data_entrega) <= 10
            AND char_length(dia_estudo) <= 120
            AND char_length(horario_inicio) <= 5
            AND char_length(horario_termino) <= 5
            AND char_length(observacoes) <= 2000
        );

-- 4. Principio do menor privilegio para a role anon
REVOKE ALL ON TABLE public.projects FROM PUBLIC, anon, authenticated;
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.projects TO anon, authenticated;

-- 5. Funcao auxiliar segura para ler e validar o cabecalho x-sync-code
CREATE OR REPLACE FUNCTION public.current_sync_code()
RETURNS text
LANGUAGE sql
STABLE
SECURITY INVOKER
SET search_path = public
AS $$
    SELECT CASE
        WHEN nullif(current_setting('request.headers', true)::json->>'x-sync-code', '')
             ~ '^UF-([A-Z0-9]{4}-){2,3}[A-Z0-9]{4}$'
        THEN current_setting('request.headers', true)::json->>'x-sync-code'
        ELSE NULL
    END;
$$;

-- 6. Politicas RLS granulares (impede leitura/alteracao sem header valido e impede trocar sync_code)
DROP POLICY IF EXISTS "projects_select_by_sync_code" ON public.projects;
DROP POLICY IF EXISTS "projects_insert_by_sync_code" ON public.projects;
DROP POLICY IF EXISTS "projects_update_by_sync_code" ON public.projects;
DROP POLICY IF EXISTS "projects_delete_by_sync_code" ON public.projects;

CREATE POLICY "projects_select_by_sync_code"
    ON public.projects
    FOR SELECT
    TO anon, authenticated
    USING (
        public.current_sync_code() IS NOT NULL
        AND sync_code = public.current_sync_code()
    );

CREATE POLICY "projects_insert_by_sync_code"
    ON public.projects
    FOR INSERT
    TO anon, authenticated
    WITH CHECK (
        public.current_sync_code() IS NOT NULL
        AND sync_code = public.current_sync_code()
    );

CREATE POLICY "projects_update_by_sync_code"
    ON public.projects
    FOR UPDATE
    TO anon, authenticated
    USING (
        public.current_sync_code() IS NOT NULL
        AND sync_code = public.current_sync_code()
    )
    WITH CHECK (
        public.current_sync_code() IS NOT NULL
        AND sync_code = public.current_sync_code()
    );

CREATE POLICY "projects_delete_by_sync_code"
    ON public.projects
    FOR DELETE
    TO anon, authenticated
    USING (
        public.current_sync_code() IS NOT NULL
        AND sync_code = public.current_sync_code()
    );


-- -----------------------------------------------------------------------------
-- PARTE 2 (ROADMAP PLAY STORE): MIGRACAO PARA SUPABASE AUTH (JWT + auth.uid())
-- -----------------------------------------------------------------------------
-- Quando ativar Login (E-mail/Google ou Anonymous Sign-In) no painel Authentication:
--
-- ALTER TABLE public.projects ADD COLUMN IF NOT EXISTS user_id uuid REFERENCES auth.users(id) ON DELETE CASCADE;
-- CREATE INDEX IF NOT EXISTS idx_projects_user_id ON public.projects (user_id);
--
-- -- Revoga acesso anonimo direto a tabela: apenas usuarios autenticados via JWT
-- REVOKE ALL ON TABLE public.projects FROM anon;
-- GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE public.projects TO authenticated;
--
-- -- Substitui politicas x-sync-code por auth.uid() = user_id:
-- CREATE POLICY "projects_owner_all"
--     ON public.projects
--     FOR ALL
--     TO authenticated
--     USING (auth.uid() = user_id)
--     WITH CHECK (auth.uid() = user_id);
