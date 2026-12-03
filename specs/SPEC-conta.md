# Spec: módulo `conta` (Minha conta e Configurações)

Regras comuns em `SPEC.md`. Depende de `identity`. Pedido do Luiz em 03/12/2026, a partir do levantamento.

## Objetivo
Cada pessoa cuida do próprio acesso sem depender do dono (perfil, senha, e-mail, 2FA, sessões, histórico),
e o dono configura a empresa (dados, regras de segurança) e vê quem fez o quê (auditoria).

## Histórias
1. Como **qualquer usuário**, troco meu nome e minha senha (informando a atual) e, se quiser, saio dos outros aparelhos.
2. Como **qualquer usuário**, troco meu e-mail: informo o novo e minha senha; o novo só vale depois que eu clicar no link
   enviado a ele (válido 24 h); o endereço antigo recebe um aviso da troca.
3. Como **usuário com 2FA**, gero 10 códigos de recuperação (informando um código do app). Eles aparecem **uma vez**;
   gerar de novo invalida os anteriores. No login, posso usar um deles no lugar do código do app (cada um vale uma vez).
4. Como **usuário com 2FA**, troco de celular: confirmo com um código atual e configuro o app de novo.
5. Como **qualquer usuário**, vejo minhas sessões abertas (navegador, rede, início, último uso, "esta sessão")
   e encerro uma ou todas as outras.
6. Como **qualquer usuário**, vejo as últimas 20 entradas e tentativas na minha conta (data, rede, resultado).
7. Como **DONO**, edito os dados da empresa: nome, CPF ou CNPJ, telefone, fuso horário (padrão America/Bahia).
8. Como **DONO**, defino a segurança: exigir 2FA também de clientes; duração máxima da sessão (1 a 24 h, padrão 12).
9. Como **DONO**, redefino o 2FA de alguém da empresa que perdeu o celular e os códigos (a pessoa configura de novo no próximo login).
10. Como **DONO**, vejo a auditoria da empresa: últimas 100 ações, com quem, o quê, alvo, data e rede.

## Modelo de dados (Flyway V3)
| Mudança | Detalhe |
|---|---|
| `empresa` + colunas | `documento` (até 18, só dígitos guardados), `telefone`, `fuso_horario` (padrão `America/Bahia`), `exigir_2fa_cliente` (padrão false), `sessao_max_horas` (1–24, padrão 12) |
| `token_acesso` | novo tipo `TROCAR_EMAIL` + coluna `dado` (o e-mail novo) |
| `codigo_recuperacao` (nova) | id, empresa_id, usuario_id, hash_codigo (SHA-256), usado_em, criado_em |
| `auditoria` (nova) | id, empresa_id, usuario_id (quem), acao, alvo, ip, em |

Sessões: navegador e IP gravados como atributos da sessão no login; a lista lê as sessões do próprio usuário no Spring Session.

Ações auditadas: CONVITE_ENVIADO, CONVITE_ACEITO, USUARIO_DESATIVADO, SENHA_TROCADA, SENHA_REDEFINIDA, EMAIL_TROCADO,
CODIGOS_GERADOS, CODIGO_RECUPERACAO_USADO, DOIS_FATORES_TROCADO, DOIS_FATORES_REDEFINIDO, SESSAO_ENCERRADA, EMPRESA_ALTERADA, SEGURANCA_ALTERADA.

## Telas e rotas
| Rota | O que faz | Quem |
|---|---|---|
| GET `/conta` | Perfil, e-mail, senha, 2FA (status e ações) | logado |
| POST `/conta/perfil`, `/conta/senha`, `/conta/email` | Ações | logado |
| GET `/conta/email/confirmar?token=` | Confirma o e-mail novo | quem recebeu o link |
| POST `/conta/2fa/codigos`, `/conta/2fa/trocar` | Gerar códigos; trocar de celular | logado com 2FA |
| GET `/conta/sessoes`; POST `/conta/sessoes/{id}/encerrar`, `/conta/sessoes/encerrar-outras` | Sessões | logado |
| GET `/conta/acessos` | Histórico de acesso | logado |
| GET/POST `/configuracoes` | Dados da empresa e segurança | DONO |
| GET `/configuracoes/auditoria` | Auditoria | DONO |
| POST `/usuarios/{id}/redefinir-2fa` | Redefinir 2FA de alguém | DONO |

Menu lateral ganha **Minha conta** (todos) e **Configurações** (DONO).

## Regras
- Trocar senha ou e-mail exige a senha atual; ações de 2FA exigem um código atual. Erro conta para o bloqueio de 5 tentativas.
- Códigos de recuperação: 10 por vez, formato `XXXX-XXXX` (alfabeto sem letras ambíguas, ~40 bits), guardados só como hash.
- Encerrar sessão de outro usuário: só o DONO, indiretamente (desativar ou redefinir 2FA). Ninguém vê sessões de outro.
- "Exigir 2FA de clientes" vale no próximo login de cada cliente (cai no fluxo de configurar).
- Duração máxima da sessão passa a ler `sessao_max_horas` da empresa (hoje fixa em 12 h).
- Auditoria só é gravada, nunca editada ou apagada pela tela; DONO vê só a da própria empresa.

## Critérios de sucesso
1. Trocar senha com a senha atual errada falha e não altera nada; com a certa, entra com a nova e, se pedido, as outras sessões caem.
2. E-mail novo só muda após o link; link vale 24 h e uma vez; o antigo recebe aviso.
3. Código de recuperação entra no lugar do código do app uma única vez; gerar novos invalida os antigos.
4. Lista de sessões mostra só as minhas; encerrar uma derruba aquele navegador na hora.
5. Cliente de empresa com "exigir 2FA" é levado a configurar no próximo login.
6. Toda ação da lista acima aparece na auditoria da empresa certa; outra empresa não vê.
7. Testes verdes no CI, cobertura ≥ 80% nos services, publicado na Vercel.

## Fora deste módulo
Notificações por evento, preferências de mosaico, exportar dados (LGPD), plano e cobrança, marca de revenda, encerrar conta.
