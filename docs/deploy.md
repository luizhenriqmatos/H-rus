# Publicação do painel (Vercel)

- Projeto Vercel: `horus-painel` (time "Luiz's projects"), ligado a `luizhenriqmatos/H-rus`.
- Branch de produção: `main`. Cada push em outra branch gera uma prévia.
- A Vercel constrói o `Dockerfile.vercel` (runtime Container, beta) e roteia todo o tráfego para ele.
- O contêiner desliga após 5 min sem tráfego em produção (30 s em prévia); a primeira requisição depois disso acorda o app.

## Variáveis de ambiente

| Variável | Onde | Quem define | Para quê |
|---|---|---|---|
| `PORT` | todos | já definida (`8080`) | porta HTTP do app |
| `DATABASE_URL` (e afins) | todos | integração Postgres do Marketplace | banco (chega na T3, parte 2) |
| `HORUS_CHAVE_CIFRA` | produção | Luiz | chave AES de 32 bytes em Base64 (segredos 2FA) |
| `HORUS_SMTP_USUARIO` | produção | Luiz | conta Gmail que envia os e-mails |
| `HORUS_SMTP_SENHA_APP` | produção | Luiz | senha de app do Gmail (nunca a senha da conta) |

Segredos são cadastrados como **Sensitive** no painel da Vercel e nunca entram no repositório.
