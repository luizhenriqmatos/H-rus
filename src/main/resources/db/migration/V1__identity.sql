-- Módulo identity: empresas, usuários, tokens de convite/recuperação e auditoria de login.

CREATE TABLE empresa (
    id         uuid PRIMARY KEY,
    nome       varchar(120) NOT NULL CHECK (char_length(nome) BETWEEN 2 AND 120),
    criada_em  timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE usuario (
    id                   uuid PRIMARY KEY,
    empresa_id           uuid         NOT NULL REFERENCES empresa (id),
    nome                 varchar(120) NOT NULL,
    email                varchar(254) NOT NULL,
    senha_hash           varchar(100),
    papel                varchar(20)  NOT NULL CHECK (papel IN ('DONO', 'OPERADOR', 'CLIENTE', 'VISITANTE')),
    totp_segredo_cifrado varchar(200),
    totp_ativo           boolean      NOT NULL DEFAULT false,
    ativo                boolean      NOT NULL DEFAULT true,
    criado_em            timestamptz  NOT NULL DEFAULT now(),
    ultimo_login_em      timestamptz,
    CONSTRAINT usuario_email_minusculo CHECK (email = lower(email))
);
CREATE UNIQUE INDEX usuario_email_uk ON usuario (email);
CREATE INDEX usuario_empresa_idx ON usuario (empresa_id);

CREATE TABLE token_acesso (
    id          uuid PRIMARY KEY,
    usuario_id  uuid        NOT NULL REFERENCES usuario (id),
    empresa_id  uuid        NOT NULL REFERENCES empresa (id),
    tipo        varchar(20) NOT NULL CHECK (tipo IN ('CONVITE', 'REDEFINIR_SENHA')),
    hash_token  char(64)    NOT NULL,
    expira_em   timestamptz NOT NULL,
    usado_em    timestamptz,
    criado_em   timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX token_acesso_hash_uk ON token_acesso (hash_token);

CREATE TABLE login_auditoria (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email       varchar(254) NOT NULL,
    empresa_id  uuid REFERENCES empresa (id),
    sucesso     boolean      NOT NULL,
    motivo      varchar(40)  NOT NULL,
    ip          varchar(45)  NOT NULL,
    em          timestamptz  NOT NULL DEFAULT now()
);
-- Usado na contagem de tentativas recentes (bloqueio após 5 erros em 15 min).
CREATE INDEX login_auditoria_tentativas_idx ON login_auditoria (email, ip, em DESC);
