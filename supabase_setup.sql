-- =============================================================================
--  GENOBOI / GENIA — Setup completo do banco Supabase
--  Script unico e idempotente. Substitui:
--    supabase_schema.sql + supabase_migrations.sql + supabase_migration_android_fields.sql
--
--  COMO USAR:
--    1. Supabase Dashboard -> SQL Editor -> New Query
--    2. Cole este arquivo inteiro e clique em RUN
--    3. Authentication -> Sign In / Providers -> Email -> desmarque "Confirm email"
--
--  RLS: HABILITADO. O app faz login real via GoTrue (email/senha), entao o JWT
--  esta presente e as policies por auth.uid() funcionam. Cada produtor so ve
--  os seus proprios dados.
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. Extensoes
-- -----------------------------------------------------------------------------
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- -----------------------------------------------------------------------------
-- 2. Tipos enumerados (reservados para uso futuro; as tabelas usam text)
-- -----------------------------------------------------------------------------
DO $$ BEGIN
  CREATE TYPE genia_especie_enum AS ENUM ('bovino', 'ovino', 'caprino');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
  CREATE TYPE genia_sexo_enum AS ENUM ('macho', 'femea');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
  CREATE TYPE genia_evento_tipo_enum AS ENUM ('cio', 'inseminacao', 'diagnostico', 'parto', 'desmame');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
  CREATE TYPE genia_match_status_enum AS ENUM ('pendente', 'aceito', 'recusado', 'concluido');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

DO $$ BEGIN
  CREATE TYPE genia_risco_enum AS ENUM ('baixo', 'medio', 'alto');
EXCEPTION WHEN duplicate_object THEN NULL; END $$;

-- -----------------------------------------------------------------------------
-- 3. genia_produtor — perfil do usuario, ligado a auth.users
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.genia_produtor (
  id              uuid        NOT NULL DEFAULT uuid_generate_v4(),
  user_id         uuid,
  nome            text        NOT NULL,
  cpf             text        UNIQUE,
  telefone        text,
  municipio       text        NOT NULL DEFAULT '',
  estado          text        NOT NULL DEFAULT 'CE',
  nome_fazenda    text,
  hectares        numeric,
  foto_url        text,
  ativo           boolean     NOT NULL DEFAULT true,
  criado_em       timestamptz NOT NULL DEFAULT now(),
  atualizado_em   timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT genia_produtor_pkey PRIMARY KEY (id),
  CONSTRAINT genia_produtor_user_id_fkey FOREIGN KEY (user_id)
    REFERENCES auth.users(id) ON DELETE CASCADE
);

-- -----------------------------------------------------------------------------
-- 4. genia_animal
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.genia_animal (
  id                    uuid        NOT NULL DEFAULT uuid_generate_v4(),
  produtor_id           uuid        NOT NULL,
  nome                  text        NOT NULL,
  especie               text        NOT NULL,   -- 'bovino' | 'ovino' | 'caprino'
  raca                  text        NOT NULL DEFAULT '',
  linhagem              text,
  sexo                  text        NOT NULL,   -- 'macho' | 'femea'
  data_nascimento       date,
  rfid_tag              text        UNIQUE,
  slug_publico          text        DEFAULT (uuid_generate_v4())::text UNIQUE,
  peso_kg               numeric,
  escore_corporal       numeric     CHECK (escore_corporal >= 1 AND escore_corporal <= 5),
  coef_endogamia        numeric     DEFAULT 0,
  foto_url              text,
  ativo                 boolean     NOT NULL DEFAULT true,
  criado_em             timestamptz NOT NULL DEFAULT now(),
  atualizado_em         timestamptz NOT NULL DEFAULT now(),

  -- Localizacao / pedigree textual
  fazenda               text        NOT NULL DEFAULT '',
  nome_pai              text        NOT NULL DEFAULT '',
  raca_pai              text        NOT NULL DEFAULT '',
  rfid_pai              text        NOT NULL DEFAULT '',
  nome_mae              text        NOT NULL DEFAULT '',
  raca_mae              text        NOT NULL DEFAULT '',
  rfid_mae              text        NOT NULL DEFAULT '',

  -- Atributos de matriz (femea)
  numero_partos         integer     NOT NULL DEFAULT 0,
  abortos               integer     NOT NULL DEFAULT 0,
  dias_ultimo_parto     integer     NOT NULL DEFAULT 0,
  filhos_matriz         integer     NOT NULL DEFAULT 0,
  producao_leite_diaria numeric     NOT NULL DEFAULT 0,  -- litros/dia

  -- Atributos de reprodutor (macho)
  qualidade_semen       numeric     NOT NULL DEFAULT 3.0,
  filhos_macho          integer     NOT NULL DEFAULT 0,

  -- Saida do modelo ONNX
  chance_prenhez        numeric,
  prenhou               boolean     NOT NULL DEFAULT false,

  -- NFC
  nfc_ativo             boolean     NOT NULL DEFAULT false,
  nfc_gravada_em        timestamptz,

  -- GeneMatch (opt-in)
  disponivel_match      boolean     NOT NULL DEFAULT true,

  CONSTRAINT genia_animal_pkey     PRIMARY KEY (id),
  CONSTRAINT genia_animal_produtor FOREIGN KEY (produtor_id)
    REFERENCES public.genia_produtor(id) ON DELETE CASCADE
);

-- -----------------------------------------------------------------------------
-- 5. genia_pedigree
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.genia_pedigree (
  id         uuid        NOT NULL DEFAULT uuid_generate_v4(),
  animal_id  uuid        NOT NULL,
  pai_id     uuid,
  mae_id     uuid,
  geracao    integer     NOT NULL DEFAULT 0,
  criado_em  timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT genia_pedigree_pkey   PRIMARY KEY (id),
  CONSTRAINT genia_pedigree_animal FOREIGN KEY (animal_id) REFERENCES public.genia_animal(id) ON DELETE CASCADE,
  CONSTRAINT genia_pedigree_pai    FOREIGN KEY (pai_id)    REFERENCES public.genia_animal(id),
  CONSTRAINT genia_pedigree_mae    FOREIGN KEY (mae_id)    REFERENCES public.genia_animal(id)
);

-- -----------------------------------------------------------------------------
-- 6. genia_semen
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.genia_semen (
  id               uuid        NOT NULL DEFAULT uuid_generate_v4(),
  produtor_id      uuid        NOT NULL,
  nome_reprodutor  text        NOT NULL,
  raca             text        NOT NULL,
  especie          text        NOT NULL,
  registro         text,
  motilidade_pct   numeric,
  concentracao     integer,
  origem           text,
  preco_dose       numeric,
  estoque_doses    integer     DEFAULT 0,
  ativo            boolean     NOT NULL DEFAULT true,
  criado_em        timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT genia_semen_pkey     PRIMARY KEY (id),
  CONSTRAINT genia_semen_produtor FOREIGN KEY (produtor_id) REFERENCES public.genia_produtor(id) ON DELETE CASCADE
);

-- -----------------------------------------------------------------------------
-- 7. genia_ciclo_cio
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.genia_ciclo_cio (
  id               uuid        NOT NULL DEFAULT uuid_generate_v4(),
  animal_id        uuid        NOT NULL,
  data_deteccao    date        NOT NULL,
  proxima_previsao date,
  inseminado       boolean     NOT NULL DEFAULT false,
  observacoes      text,
  criado_em        timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT genia_ciclo_cio_pkey   PRIMARY KEY (id),
  CONSTRAINT genia_ciclo_cio_animal FOREIGN KEY (animal_id) REFERENCES public.genia_animal(id) ON DELETE CASCADE
);

-- -----------------------------------------------------------------------------
-- 8. genia_evento_reprodutivo
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.genia_evento_reprodutivo (
  id                  uuid        NOT NULL DEFAULT uuid_generate_v4(),
  animal_id           uuid        NOT NULL,
  tipo                text        NOT NULL,   -- 'cio'|'inseminacao'|'diagnostico'|'parto'|'desmame'
  data_evento         date        NOT NULL,
  semen_id            uuid,
  semen_reprodutor    text        NOT NULL DEFAULT '',
  tecnico_responsavel text,
  gestacao_confirmada boolean,
  data_parto_previsto date,
  score_ia_prenhez    numeric,
  fatores_ia          jsonb,
  observacoes         text,
  criado_em           timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT genia_evento_pkey   PRIMARY KEY (id),
  CONSTRAINT genia_evento_animal FOREIGN KEY (animal_id) REFERENCES public.genia_animal(id) ON DELETE CASCADE,
  CONSTRAINT genia_evento_semen  FOREIGN KEY (semen_id)  REFERENCES public.genia_semen(id)
);

-- -----------------------------------------------------------------------------
-- 9. genia_gene_match
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.genia_gene_match (
  id                      uuid        NOT NULL DEFAULT uuid_generate_v4(),
  animal_a_id             uuid        NOT NULL,
  animal_b_id             uuid        NOT NULL,
  produtor_solicitante_id uuid        NOT NULL,
  score_compatibilidade   numeric     NOT NULL DEFAULT 0,
  coef_parentesco         numeric     DEFAULT 0,
  dgc_estimado            numeric,
  score_peso_prole        numeric,
  status                  text        NOT NULL DEFAULT 'pendente',
  criado_em               timestamptz NOT NULL DEFAULT now(),
  atualizado_em           timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT genia_match_pkey     PRIMARY KEY (id),
  CONSTRAINT genia_match_animal_a FOREIGN KEY (animal_a_id)             REFERENCES public.genia_animal(id) ON DELETE CASCADE,
  CONSTRAINT genia_match_animal_b FOREIGN KEY (animal_b_id)             REFERENCES public.genia_animal(id) ON DELETE CASCADE,
  CONSTRAINT genia_match_produtor FOREIGN KEY (produtor_solicitante_id) REFERENCES public.genia_produtor(id) ON DELETE CASCADE
);

-- -----------------------------------------------------------------------------
-- 10. genia_genetico_alerta
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS public.genia_genetico_alerta (
  id               uuid        NOT NULL DEFAULT uuid_generate_v4(),
  animal_a_id      uuid        NOT NULL,
  animal_b_id      uuid        NOT NULL,
  nivel_risco      text        NOT NULL,   -- 'baixo' | 'medio' | 'alto'
  coef_parentesco  numeric,
  descricao        text        NOT NULL,
  resolvido        boolean     NOT NULL DEFAULT false,
  criado_em        timestamptz NOT NULL DEFAULT now(),
  CONSTRAINT genia_alerta_pkey     PRIMARY KEY (id),
  CONSTRAINT genia_alerta_animal_a FOREIGN KEY (animal_a_id) REFERENCES public.genia_animal(id) ON DELETE CASCADE,
  CONSTRAINT genia_alerta_animal_b FOREIGN KEY (animal_b_id) REFERENCES public.genia_animal(id) ON DELETE CASCADE
);

-- -----------------------------------------------------------------------------
-- 11. Indices
-- -----------------------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_produtor_user_id        ON public.genia_produtor(user_id);
CREATE INDEX IF NOT EXISTS idx_animal_produtor_id      ON public.genia_animal(produtor_id);
CREATE INDEX IF NOT EXISTS idx_animal_disponivel_match ON public.genia_animal(disponivel_match);
CREATE INDEX IF NOT EXISTS idx_evento_animal_id        ON public.genia_evento_reprodutivo(animal_id);
CREATE INDEX IF NOT EXISTS idx_ciclo_animal_id         ON public.genia_ciclo_cio(animal_id);

-- =============================================================================
-- 12. ROW LEVEL SECURITY
-- =============================================================================
ALTER TABLE public.genia_produtor           ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.genia_animal             ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.genia_evento_reprodutivo ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.genia_ciclo_cio          ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.genia_pedigree           ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.genia_semen              ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.genia_gene_match         ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.genia_genetico_alerta    ENABLE ROW LEVEL SECURITY;

-- Helper: ids de produtor pertencentes ao usuario autenticado
CREATE OR REPLACE FUNCTION public.genia_meus_produtores()
RETURNS SETOF uuid
LANGUAGE sql STABLE SECURITY INVOKER
SET search_path = public
AS $fn$
  SELECT id FROM public.genia_produtor WHERE user_id = auth.uid();
$fn$;

-- --- genia_produtor ----------------------------------------------------------
DROP POLICY IF EXISTS "produtor_select" ON public.genia_produtor;
DROP POLICY IF EXISTS "produtor_insert" ON public.genia_produtor;
DROP POLICY IF EXISTS "produtor_update" ON public.genia_produtor;
DROP POLICY IF EXISTS "produtor_delete" ON public.genia_produtor;

CREATE POLICY "produtor_select" ON public.genia_produtor
  FOR SELECT USING (user_id = auth.uid());
CREATE POLICY "produtor_insert" ON public.genia_produtor
  FOR INSERT WITH CHECK (user_id = auth.uid());
CREATE POLICY "produtor_update" ON public.genia_produtor
  FOR UPDATE USING (user_id = auth.uid()) WITH CHECK (user_id = auth.uid());
CREATE POLICY "produtor_delete" ON public.genia_produtor
  FOR DELETE USING (user_id = auth.uid());

-- --- genia_animal ------------------------------------------------------------
-- SELECT: os proprios animais + os de terceiros marcados para GeneMatch
DROP POLICY IF EXISTS "animal_select" ON public.genia_animal;
DROP POLICY IF EXISTS "animal_insert" ON public.genia_animal;
DROP POLICY IF EXISTS "animal_update" ON public.genia_animal;
DROP POLICY IF EXISTS "animal_delete" ON public.genia_animal;

CREATE POLICY "animal_select" ON public.genia_animal
  FOR SELECT USING (
    disponivel_match = true
    OR produtor_id IN (SELECT public.genia_meus_produtores())
  );
CREATE POLICY "animal_insert" ON public.genia_animal
  FOR INSERT WITH CHECK (produtor_id IN (SELECT public.genia_meus_produtores()));
CREATE POLICY "animal_update" ON public.genia_animal
  FOR UPDATE USING (produtor_id IN (SELECT public.genia_meus_produtores()))
           WITH CHECK (produtor_id IN (SELECT public.genia_meus_produtores()));
CREATE POLICY "animal_delete" ON public.genia_animal
  FOR DELETE USING (produtor_id IN (SELECT public.genia_meus_produtores()));

-- --- genia_evento_reprodutivo ------------------------------------------------
DROP POLICY IF EXISTS "evento_dono" ON public.genia_evento_reprodutivo;
CREATE POLICY "evento_dono" ON public.genia_evento_reprodutivo
  FOR ALL USING (
    animal_id IN (
      SELECT id FROM public.genia_animal
      WHERE produtor_id IN (SELECT public.genia_meus_produtores())
    )
  ) WITH CHECK (
    animal_id IN (
      SELECT id FROM public.genia_animal
      WHERE produtor_id IN (SELECT public.genia_meus_produtores())
    )
  );

-- --- genia_ciclo_cio ---------------------------------------------------------
DROP POLICY IF EXISTS "ciclo_dono" ON public.genia_ciclo_cio;
CREATE POLICY "ciclo_dono" ON public.genia_ciclo_cio
  FOR ALL USING (
    animal_id IN (
      SELECT id FROM public.genia_animal
      WHERE produtor_id IN (SELECT public.genia_meus_produtores())
    )
  ) WITH CHECK (
    animal_id IN (
      SELECT id FROM public.genia_animal
      WHERE produtor_id IN (SELECT public.genia_meus_produtores())
    )
  );

-- --- genia_pedigree ----------------------------------------------------------
DROP POLICY IF EXISTS "pedigree_dono" ON public.genia_pedigree;
CREATE POLICY "pedigree_dono" ON public.genia_pedigree
  FOR ALL USING (
    animal_id IN (
      SELECT id FROM public.genia_animal
      WHERE produtor_id IN (SELECT public.genia_meus_produtores())
    )
  ) WITH CHECK (
    animal_id IN (
      SELECT id FROM public.genia_animal
      WHERE produtor_id IN (SELECT public.genia_meus_produtores())
    )
  );

-- --- genia_semen -------------------------------------------------------------
DROP POLICY IF EXISTS "semen_dono" ON public.genia_semen;
CREATE POLICY "semen_dono" ON public.genia_semen
  FOR ALL USING (produtor_id IN (SELECT public.genia_meus_produtores()))
           WITH CHECK (produtor_id IN (SELECT public.genia_meus_produtores()));

-- --- genia_gene_match --------------------------------------------------------
DROP POLICY IF EXISTS "match_dono" ON public.genia_gene_match;
CREATE POLICY "match_dono" ON public.genia_gene_match
  FOR ALL USING (
    produtor_solicitante_id IN (SELECT public.genia_meus_produtores())
    OR animal_b_id IN (
      SELECT id FROM public.genia_animal
      WHERE produtor_id IN (SELECT public.genia_meus_produtores())
    )
  ) WITH CHECK (
    produtor_solicitante_id IN (SELECT public.genia_meus_produtores())
  );

-- --- genia_genetico_alerta ---------------------------------------------------
DROP POLICY IF EXISTS "alerta_dono" ON public.genia_genetico_alerta;
CREATE POLICY "alerta_dono" ON public.genia_genetico_alerta
  FOR ALL USING (
    animal_a_id IN (
      SELECT id FROM public.genia_animal
      WHERE produtor_id IN (SELECT public.genia_meus_produtores())
    )
  ) WITH CHECK (
    animal_a_id IN (
      SELECT id FROM public.genia_animal
      WHERE produtor_id IN (SELECT public.genia_meus_produtores())
    )
  );

-- =============================================================================
-- 13. PRIVILEGIOS DE TABELA (GRANT)
--
--  No Postgres, RLS e GRANT sao camadas independentes e AMBAS precisam passar:
--    - GRANT  -> o role pode tocar na tabela?      (erro 42501 se faltar)
--    - RLS    -> quais LINHAS ele pode ver/gravar? (filtra o resultado)
--
--  Sem os GRANTs abaixo o app recebe "permission denied for table ..." mesmo
--  com as policies corretas. Concedemos a 'authenticated' apenas, pois o app
--  sempre faz login antes de acessar qualquer tabela. O role 'anon' fica sem
--  acesso de proposito: se a sessao se perder, o erro aparece explicito em vez
--  de retornar lista vazia em silencio.
-- =============================================================================
GRANT USAGE ON SCHEMA public TO anon, authenticated;

GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES    IN SCHEMA public TO authenticated;
GRANT USAGE, SELECT                 ON ALL SEQUENCES  IN SCHEMA public TO authenticated;
GRANT EXECUTE                       ON ALL FUNCTIONS  IN SCHEMA public TO authenticated;

-- Vale tambem para tabelas criadas depois deste script
ALTER DEFAULT PRIVILEGES IN SCHEMA public
  GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO authenticated;
ALTER DEFAULT PRIVILEGES IN SCHEMA public
  GRANT USAGE, SELECT ON SEQUENCES TO authenticated;

-- =============================================================================
-- 14. FICHA PUBLICA DA TAG NFC
--
--  A tag NFC grava https://<site>/a/<slug_publico>. Quem encosta o celular e
--  um visitante qualquer: sem conta, sem sessao, role 'anon'. Como anon nao tem
--  GRANT nenhum (secao 13) e as policies exigem auth.uid(), a pagina do site
--  nao conseguiria ler nada. Esta funcao e o unico caminho publico, e e
--  estreito de proposito.
--
--  Por que SECURITY DEFINER e nao um GRANT na tabela: assim o anon continua
--  sem poder tocar em genia_animal. Ele so pode chamar esta funcao, que devolve
--  uma linha, exige o slug exato e expoe apenas os campos da ficha.
--
--  Por que pelo slug_publico e nao pelo id: o slug e um token aleatorio por
--  animal, sem relacao com nada. Com o id, quem lesse uma tag poderia deduzir
--  e varrer as fichas do rebanho inteiro.
--
--  LGPD: de fora ficam produtor, municipio, RFID, peso, escore, producao de
--  leite, historico reprodutivo, chance de prenhez e disponibilidade no
--  GeneMatch. Sai so o que identifica o animal e o pedigree por nome.
-- =============================================================================
CREATE OR REPLACE FUNCTION public.rpc_genia_ficha_publica(p_slug text)
RETURNS TABLE (
  slug_publico    text,
  nome            text,
  especie         text,
  raca            text,
  linhagem        text,
  sexo            text,
  data_nascimento date,
  foto_url        text,
  nome_pai        text,
  raca_pai        text,
  nome_mae        text,
  raca_mae        text
)
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path = public
AS $ficha$
  SELECT a.slug_publico, a.nome, a.especie, a.raca, a.linhagem, a.sexo,
         a.data_nascimento, a.foto_url,
         a.nome_pai, a.raca_pai, a.nome_mae, a.raca_mae
  FROM public.genia_animal a
  WHERE a.slug_publico = p_slug
    AND a.ativo = true
  LIMIT 1;
$ficha$;

-- Sem isto, nem o site nem o app de um visitante conseguem chamar a funcao.
REVOKE ALL   ON FUNCTION public.rpc_genia_ficha_publica(text) FROM public;
GRANT EXECUTE ON FUNCTION public.rpc_genia_ficha_publica(text) TO anon, authenticated;

-- O anon precisa enxergar o schema para alcancar a funcao; segue sem GRANT em
-- tabela nenhuma, entao isto nao abre acesso a dados.
GRANT USAGE ON SCHEMA public TO anon;

-- Garante slug em animais criados antes desta versao, para que suas tags
-- tenham para onde apontar.
UPDATE public.genia_animal
   SET slug_publico = gen_random_uuid()::text
 WHERE slug_publico IS NULL;

-- =============================================================================
-- FIM. Verificacao rapida:
--   SELECT tablename, rowsecurity FROM pg_tables  WHERE schemaname = 'public';
--   SELECT tablename, policyname  FROM pg_policies WHERE schemaname = 'public';
--   SELECT table_name, grantee, privilege_type
--     FROM information_schema.role_table_grants
--    WHERE table_schema = 'public' AND grantee = 'authenticated'
--    ORDER BY table_name, privilege_type;
--
--   Ficha publica (troque pelo slug de um animal real):
--   SELECT * FROM public.rpc_genia_ficha_publica('<slug>');
--
--   O anon NAO pode ler a tabela (deve falhar com 42501):
--   SET ROLE anon; SELECT * FROM public.genia_animal LIMIT 1; RESET ROLE;
-- =============================================================================
