-- Módulo conta: dados e segurança da empresa, troca de e-mail, códigos de recuperação do 2FA e auditoria.

ALTER TABLE empresa
    ADD COLUMN documento          varchar(14),
    ADD COLUMN telefone           varchar(20),
    ADD COLUMN fuso_horario       varchar(40) NOT NULL DEFAULT 'America/Bahia',
    ADD COLUMN exigir_2fa_cliente boolean     NOT NULL DEFAULT false,
    ADD COLUMN sessao_max_horas   integer     NOT NULL DEFAULT 12 CHECK (sessao_max_horas BETWEEN 1 AND 24);

-- Troca de e-mail: o endereço novo fica no token até ser confirmado.
ALTER TABLE token_acesso DROP CONSTRAINT token_acesso_tipo_check;
ALTER TABLE token_acesso ADD CONSTRAINT token_acesso_tipo_check
    CHECK (tipo IN ('CONVITE', 'REDEFINIR_SENHA', 'TROCAR_EMAIL'));
ALTER TABLE token_acesso ADD COLUMN dado varchar(254);

CREATE TABLE codigo_recuperacao (
    id           uuid PRIMARY KEY,
    empresa_id   uuid        NOT NULL REFERENCES empresa (id),
    usuario_id   uuid        NOT NULL REFERENCES usuario (id),
    hash_codigo  char(64)    NOT NULL,
    usado_em     timestamptz,
    criado_em    timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX codigo_recuperacao_usuario_idx ON codigo_recuperacao (usuario_id) WHERE usado_em IS NULL;

CREATE TABLE auditoria (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    empresa_id  uuid         NOT NULL REFERENCES empresa (id),
    usuario_id  uuid         REFERENCES usuario (id),
    acao        varchar(40)  NOT NULL,
    alvo        varchar(200),
    ip          varchar(45),
    em          timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX auditoria_empresa_em_idx ON auditoria (empresa_id, em DESC);
