# Spec: identity (empresas, usuários, papéis, login com 2FA)

Módulo `identity` do `CAPABILITY-MAP.md`. Depende de: nada. Regras comuns em `SPEC.md`.
Requisitos do PRD cobertos: RF22 (multiempresa), RF23 (papéis), requisito não funcional de 2FA e auditoria de login.

## Objective
Permitir que um dono crie a empresa dele, convide pessoas com papéis e que todos entrem com segurança.
Toda consulta do sistema passa a saber "de qual empresa é este usuário", base para os outros módulos.

Histórias:
1. Como **dono**, crio minha conta e minha empresa em uma tela, para começar a cadastrar câmeras.
2. Como **dono ou operador**, entro com e-mail, senha e código do app autenticador (2FA), para que senha vazada não basta.
3. Como **dono**, convido uma pessoa por e-mail com um papel, e ela define a própria senha pelo link.
4. Como **qualquer usuário**, recupero a senha por e-mail se esquecer.
5. Como **dono**, desativo um usuário e ele perde o acesso na hora.

## Modelo de dados (Flyway V1)
| Tabela | Campos | Regras |
|---|---|---|
| empresa | id uuid PK, nome, criada_em | nome 2–120 caracteres |
| usuario | id uuid PK, empresa_id FK, nome, email, senha_hash, papel, totp_segredo_cifrado, totp_ativo, ativo, criado_em, ultimo_login_em | email único global (minúsculo); papel ∈ DONO, OPERADOR, CLIENTE, VISITANTE |
| token_acesso | id uuid PK, usuario_id FK, empresa_id FK, tipo (CONVITE, REDEFINIR_SENHA), hash_token, expira_em, usado_em | guarda só o hash; convite expira em 72 h, redefinição em 30 min; uso único |
| login_auditoria | id, email, empresa_id null, sucesso, motivo, ip, em | registra toda tentativa |
| spring_session* | tabelas do Spring Session JDBC | sessões sobrevivem a reinício do contêiner |

## Telas e rotas
| Rota | O que faz | Quem acessa |
|---|---|---|
| GET/POST `/cadastro` | Cria empresa + usuário DONO; leva para configurar 2FA | anônimo |
| GET/POST `/entrar` | E-mail e senha | anônimo |
| GET/POST `/entrar/codigo` | Código de 6 dígitos do autenticador | quem passou da senha |
| GET/POST `/2fa/configurar` | QR Code + confirmação do primeiro código | logado sem 2FA |
| POST `/sair` | Encerra a sessão | logado |
| GET/POST `/senha/esqueci`, `/senha/nova?token=` | Recuperação por e-mail | anônimo |
| GET `/usuarios` | Lista da empresa, convidar, desativar | DONO |
| POST `/usuarios/convites`, `/usuarios/{id}/desativar` | Ações | DONO |
| GET/POST `/convite?token=` | Pessoa convidada define nome e senha | anônimo com token válido |
| GET `/` | Painel inicial (vazio por enquanto: "Cadastre a primeira câmera") | logado |

Telas no design do Hórus (preto, cartões #0e0f11, botão principal Live Wire, Inter), com o menu lateral da demo.

## Regras
- Senha: mínimo 10 caracteres; BCrypt (custo 12); não pode ser igual ao e-mail.
- 2FA (TOTP, 30 s, 6 dígitos) **obrigatório** para DONO e OPERADOR; opcional para CLIENTE; VISITANTE não loga com senha (fica para o módulo access, por link).
- Segredo TOTP cifrado com AES-GCM, chave em variável de ambiente `HORUS_CHAVE_CIFRA`.
- Limite: 5 tentativas erradas por e-mail+IP em 15 min → bloqueio de 15 min; mensagem sempre genérica ("e-mail ou senha incorretos").
- "Esqueci a senha" responde igual exista ou não o e-mail (não revela contas).
- Sessão: cookie HttpOnly, Secure, SameSite=Lax; expira após 12 h ou 30 min sem uso; CSRF ligado em todo formulário.
- Desativar usuário invalida as sessões dele imediatamente.
- Isolamento: `TenantContext` lê a empresa do usuário logado; filtro Hibernate `empresaFiltro` ligado em toda requisição; o DONO não vê nem altera usuário de outra empresa.
- E-mail: Spring Mail via SMTP do Gmail (`HORUS_SMTP_USUARIO`, `HORUS_SMTP_SENHA_APP`); em dev, Mailpit.

## Success Criteria (testáveis)
1. Cadastro cria empresa + DONO e redireciona para `/2fa/configurar`.
2. DONO sem 2FA confirmado não acessa nenhuma outra página (redireciona para configurar).
3. Login com senha certa e código TOTP certo abre `/`; código errado mostra erro e não loga.
4. 6ª tentativa errada em 15 min é bloqueada mesmo com a senha certa.
5. Convite gera e-mail com link; link usado duas vezes ou após 72 h falha.
6. Usuário desativado tem a sessão encerrada na próxima requisição.
7. Teste de isolamento: DONO da empresa A recebe 404 ao acessar `/usuarios/{id}` de um usuário da empresa B.
8. Nenhum formulário aceita POST sem token CSRF (teste MockMvc).
9. `login_auditoria` registra sucesso e falha com IP.
10. Publicado na Vercel: `/entrar` abre por HTTPS e o cadastro funciona contra o Postgres da Vercel.

## Fora deste módulo
Grupos de câmeras e horário (access), link sem login para visitante (access), SSO, login social.

## Open Questions
1. Pode criar o projeto na sua conta Vercel e o banco Postgres (Neon) pelo Marketplace da Vercel? O plano grátis basta para o piloto.
2. A senha de app do Gmail: você mesmo coloca nas variáveis de ambiente da Vercel (eu não manuseio a senha). Ok?
