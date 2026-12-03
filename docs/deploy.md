# Publicação do painel (Vercel)

- Projeto Vercel: `horus-painel` (time "Luiz's projects"), ligado a `luizhenriqmatos/H-rus`.
- Branch de produção: `main`. Cada push em outra branch gera uma prévia.
- A Vercel constrói o `Dockerfile.vercel` (runtime Container, beta) e roteia todo o tráfego para ele.
- Região das funções: `gru1` (São Paulo), a mesma do banco Neon (`sa-east-1`).
- O contêiner desliga após 5 min sem tráfego em produção (30 s em prévia); a primeira requisição depois disso acorda o app.

## Variáveis de ambiente

| Variável | Onde | Quem define | Para quê |
|---|---|---|---|
| `PORT` | todos | já definida (`8080`) | porta HTTP do app |
| `PGHOST`, `PGHOST_UNPOOLED`, `PGUSER`, `PGPASSWORD`, `PGDATABASE` | todos | integração Neon (já ligada) | banco; migrações usam o host sem pooler |
| `HORUS_URL_PUBLICA` | opcional | — | endereço usado nos links de e-mail (padrão `https://horus-painel.vercel.app`) |
| `HORUS_CHAVE_CIFRA` | produção | Luiz (criada 03/12) | chave AES de 32 bytes em Base64 (segredos 2FA) |
| `HORUS_SMTP_USUARIO` | produção | Luiz (criada 03/12) | conta Gmail que envia os e-mails |
| `HORUS_SMTP_SENHA_APP` | produção | Luiz (criada 03/12) | senha de app do Gmail (nunca a senha da conta) |

Segredos são cadastrados como **Sensitive** no painel da Vercel e nunca entram no repositório.
