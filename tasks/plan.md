# Implementation Plan: módulo identity + base do projeto

Spec: `specs/SPEC-identity.md` (aprovada em 03/12/2026) e `SPEC.md`.
Lista de tarefas: `tasks/todo.md`.

## Overview
Criar o projeto Spring Boot do painel do Hórus do zero (repositório vazio), com CI e publicação na Vercel
logo no começo, e entregar o módulo `identity` em fatias verticais: cadastro → login com 2FA → bloqueio e
auditoria → convites e usuários → recuperação de senha. Cada fatia tem tela, regra, banco e teste.

## Architecture Decisions
- **Publicar cedo (tarefa 3):** o risco maior é o Spring Boot no runtime Container da Vercel (tempo de partida
  a frio, conexão com o Postgres). Testamos isso com o esqueleto, antes de escrever as regras.
- **Sessões no banco (Spring Session JDBC):** o contêiner desliga quando ocioso e pode ter várias cópias.
- **Isolamento por empresa:** `TenantContext` + filtro Hibernate ligado por um interceptor em toda requisição;
  repositórios nunca recebem `empresaId` "na mão" vindo da tela.
- **2FA com TOTP:** biblioteca `dev.samstevens.totp` (pequena, sem dependências pesadas) + QR em SVG gerado no servidor.
- **Banco nos testes: Postgres embutido (`io.zonky.test:embedded-postgres`) em vez de Testcontainers.**
  Mudança em relação à `SPEC.md`: este ambiente de trabalho não tem Docker, e o Postgres embutido roda
  igual no GitHub Actions. Continua sendo Postgres de verdade, não H2. (Atualizo a `SPEC.md` ao aprovar.)
- **E-mail:** interface `EnviadorEmail`; em dev e testes grava em memória/log; em produção usa SMTP do Gmail.

## Dependency Graph
```
esqueleto (pom, layout, tokens) ─┬─ CI
                                 └─ deploy Vercel + Postgres
V1 migração + entidades + TenantContext
  └─ cadastro + Spring Security + sessão JDBC
       └─ 2FA (configurar + desafio)
            └─ bloqueio + auditoria
                 └─ usuários: convite (e-mail) + desativar
                      └─ recuperação de senha
                           └─ deploy final + checagem dos 10 critérios
```

## Task List (detalhes em tasks/todo.md)
### Fase 1: Fundação
- [ ] T1 Esqueleto do projeto com layout e tokens de design
- [ ] T2 CI no GitHub Actions + ambiente de desenvolvimento
- [ ] T3 Publicar o esqueleto na Vercel com Postgres
### Checkpoint 1: build verde, CI verde, `/` abre por HTTPS na Vercel
### Fase 2: Entrar no sistema
- [ ] T4 Banco V1, entidades e isolamento por empresa
- [ ] T5 Cadastro da empresa e login com senha
- [ ] T6 2FA: configurar e exigir no login
- [ ] T7 Bloqueio por tentativas e auditoria de login
### Checkpoint 2: cadastro → 2FA → login funcionando ponta a ponta; testes de isolamento e CSRF verdes
### Fase 3: Gestão de pessoas
- [ ] T8 Convite por e-mail e lista de usuários
- [ ] T9 Desativar usuário (derruba sessões)
- [ ] T10 Recuperação de senha
- [ ] T11 Deploy final e verificação dos 10 critérios em produção
### Checkpoint 3: critérios 1–10 da spec conferidos; revisão com você

## Risks and Mitigations
| Risco | Impacto | Mitigação |
|---|---|---|
| Spring Boot demora para partir a frio no Container da Vercel | Médio | Medir na T3; JVM com `-XX:TieredStopAtLevel=1`, CDS/AOT do Spring; se ficar > 10 s, avisar antes de seguir |
| Limite de conexões do Postgres da Vercel (Neon) | Médio | Pool Hikari pequeno (máx. 3), URL com pooler |
| Contas: criar projeto/banco na Vercel exige seu login no conector | Alto | O conector da Vercel está nesta sessão; se pedir login, você entra pelo cartão |
| Gmail bloquear SMTP sem senha de app | Baixo | Você gera a senha de app e coloca na Vercel; até lá, e-mails ficam no log |
| Dependências novas (`totp`, `zonky`) | Baixo | Listadas aqui para sua aprovação |

## Open Questions
- Nenhuma bloqueando. Aprovação do plano + das duas dependências novas (TOTP e Postgres embutido nos testes).
