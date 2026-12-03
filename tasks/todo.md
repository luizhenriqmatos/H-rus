# Tarefas: módulo identity + base

Comandos: build `./mvnw -B clean verify` · teste focado `./mvnw -B test -Dtest=<Classe>`

## Fase 1: Fundação

- [x] **T1 Esqueleto do projeto com layout e tokens de design** (M)
  - Aceite: projeto Spring Boot 4.1.2/Java 21 compila; `GET /` devolve página com layout (menu lateral do Hórus, tokens do guia); Spotless e JaCoCo ligados.
  - Verificar: `./mvnw -B clean verify` verde; teste `HomeControllerTest` (200 e título "Hórus, o Sentinela").
  - Arquivos: `pom.xml`, `mvnw*`, `src/main/java/com/horus/HorusApplication.java`, `templates/fragments/layout.html`, `static/css/tokens.css`, teste.
  - Depende de: nada.

- [x] **T2 CI no GitHub Actions + ambiente de desenvolvimento** (S)
  - Aceite: workflow roda `./mvnw -B clean verify` em push e PR; `infra/dev/compose.yml` com Postgres 16 e Mailpit; README com como rodar.
  - Verificar: CI verde no primeiro push.
  - Arquivos: `.github/workflows/ci.yml`, `infra/dev/compose.yml`, `README.md`, `.gitignore`.
  - Depende de: T1.

- [x] **T3 Publicar o esqueleto na Vercel com Postgres** (M)
  - Aceite: projeto Vercel ligado ao repositório; Postgres criado pelo Marketplace; `Dockerfile.vercel` sobe o app; `/` abre por HTTPS; `/actuator/health` diz banco UP; tempo de partida a frio medido.
  - Verificar: abrir a URL `*.vercel.app`; registrar tempo da primeira resposta.
  - Arquivos: `Dockerfile.vercel`, `vercel.json` (se preciso), `application-prod.yml`.
  - Depende de: T1, T2.

### Checkpoint 1
- [x] Build e CI verdes · [x] `/` em HTTPS na Vercel · [x] partida a frio aceitável (≤ 10 s; medido 9,2 s em 03/12) · [ ] revisar com Luiz

## Fase 2: Entrar no sistema

- [x] **T4 Banco V1, entidades e isolamento por empresa** (M)
  - Aceite: Flyway `V1__identity.sql` (empresa, usuario, token_acesso, login_auditoria) + `V2__spring_session.sql`; entidades `Empresa`, `Usuario`, enum `Papel`; `TenantContext` + filtro Hibernate.
  - Verificar: `UsuarioRepositoryTest` e `IsolamentoEmpresaTest` (empresa A não enxerga dados de B).
  - Arquivos: migrations, `identity/domain/*`, `shared/tenant/*`, testes.
  - Depende de: T1.

- [x] **T5 Cadastro da empresa e login com senha** (M)
  - Aceite: `/cadastro` cria empresa + DONO (BCrypt 12, senha ≥ 10, ≠ e-mail); `/entrar` com e-mail/senha; `/sair`; sessão JDBC; CSRF em tudo.
  - Verificar: `CadastroFlowTest`, `LoginTest`, `CsrfTest` (POST sem token = 403).
  - Arquivos: `config/SecurityConfig`, `identity/web/CadastroController`, `identity/service/CadastroService`, templates, testes.
  - Depende de: T4.

- [x] **T6 2FA: configurar e exigir no login** (M)
  - Aceite: `/2fa/configurar` mostra QR e confirma 1º código; DONO/OPERADOR sem 2FA ficam presos nessa tela; login pede `/entrar/codigo`; segredo cifrado AES-GCM (`HORUS_CHAVE_CIFRA`).
  - Verificar: `DoisFatoresTest` (código certo entra, errado não, sem 2FA redireciona).
  - Arquivos: `identity/service/TotpService`, `shared/cripto/Cifra`, controller, templates, testes.
  - Depende de: T5.

- [x] **T7 Bloqueio por tentativas e auditoria de login** (S)
  - Aceite: 5 erros em 15 min por e-mail+IP bloqueiam 15 min; mensagem sempre genérica; `login_auditoria` grava sucesso/falha com IP.
  - Verificar: `BloqueioLoginTest`, `AuditoriaLoginTest`.
  - Arquivos: `identity/service/TentativasLogin`, handlers de sucesso/falha, testes.
  - Depende de: T5.

### Checkpoint 2
- [x] Cadastro → 2FA → login de ponta a ponta (testes + navegador local) · [x] isolamento e CSRF verdes · [x] cobertura ≥ 80% em service · [x] em produção (03/12) · [ ] Luiz criar a própria conta e ativar o 2FA no celular

## Fase 3: Gestão de pessoas

- [x] **T8 Convite por e-mail e lista de usuários** (M)
  - Aceite: `/usuarios` (só DONO) lista a empresa; convite gera token (hash, 72 h, uso único) e e-mail; `/convite?token=` define nome e senha.
  - Verificar: `ConviteTest` (token reusado/expirado falha; outra empresa = 404).
  - Arquivos: `identity/web/UsuarioController`, `ConviteService`, `EnviadorEmail` (+ impl SMTP e memória), templates, testes.
  - Depende de: T6.

- [x] **T9 Desativar usuário (derruba sessões)** (S)
  - Aceite: DONO desativa; sessões do usuário são apagadas; próxima requisição dele vai para `/entrar`.
  - Verificar: `DesativarUsuarioTest`.
  - Arquivos: `UsuarioService`, controller, teste.
  - Depende de: T8.

- [x] **T10 Recuperação de senha** (S)
  - Aceite: `/senha/esqueci` responde igual para e-mail existente ou não; link de 30 min, uso único; `/senha/nova` troca a senha.
  - Verificar: `RecuperarSenhaTest`.
  - Arquivos: `RecuperacaoSenhaService`, controller, templates, teste.
  - Depende de: T8.

- [ ] **T11 Deploy final e verificação dos 10 critérios em produção** (S)
  - Aceite: critérios 1–10 de `SPEC-identity.md` conferidos na URL da Vercel; variáveis de ambiente documentadas.
  - Verificar: roteiro manual + CI verde.
  - Arquivos: `README.md`, `docs/deploy.md`.
  - Depende de: T7, T9, T10.

### Checkpoint 3
- [ ] Critérios 1–10 conferidos · [ ] revisão final com Luiz antes de começar o módulo `cameras`

## Notas de execução (03/12/2026)
- Produção: https://horus-painel.vercel.app (branch `main`), com T1–T7.
- Partida a frio: 15,7 s → 9,2 s. Correções: cache CDS no mesmo caminho do treino, arquivos estáticos na CDN,
  inicialização preguiçosa e região `gru1` junto do Neon (`sa-east-1`). O Neon também dorme quando ocioso (~3 s para acordar).
- Achado da T5: o Spring Session ignorava `server.servlet.session.cookie.*`; cookie agora configurado em `SessaoConfig` e coberto por teste.
- Testes locais rodam como usuário `dev` (o Postgres embutido não roda como root).
- T6: chave `HORUS_CHAVE_CIFRA` criada por Luiz na Vercel (Sensitive, só Production). Prévias de branch não têm a chave: telas de 2FA falham nelas.
- T7: IP vem do `X-Forwarded-For` definido pela Vercel (`server.forward-headers-strategy: framework`).
- T8–T10: e-mail por SMTP do Gmail (`HORUS_SMTP_USUARIO`, `HORUS_SMTP_SENHA_APP`, Sensitive, Production); espaços da senha de app são removidos no código. Sem essas variáveis o app só registra o assunto (nunca o link). Links usam `horus.url-publica`, nunca o cabeçalho Host.

# Módulo `conta` (spec: specs/SPEC-conta.md) — aguardando aprovação

- [ ] **C1 Base: migração V3 e auditoria** (M) — V3; `Auditoria` (gravar e listar por empresa); auditar as ações que já existem (convite, aceite, desativar, redefinir senha). Teste: ação de A não aparece para B.
- [ ] **C2 Minha conta: perfil, senha e e-mail** (M) — `/conta`, trocar nome, trocar senha (atual + sair dos outros), trocar e-mail com link de 24 h e aviso ao antigo.
- [ ] **C3 2FA: códigos de recuperação e troca de celular** (M) — gerar 10 códigos (mostra uma vez), usar no login, trocar celular; DONO redefine 2FA de alguém.
- [ ] **C4 Sessões abertas e histórico de acesso** (S) — guardar navegador/IP no login; listar e encerrar; últimas 20 tentativas.
- [ ] **C5 Configurações da empresa** (M) — dados da empresa, exigir 2FA de clientes, sessão máxima por empresa, tela de auditoria.
- [ ] **C6 Publicar e conferir** (S) — deploy, critérios 1–7 da spec na URL de produção.
