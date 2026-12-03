# Hórus, o Sentinela

Painel de videomonitoramento em nuvem com IA. Este repositório tem o **painel web** (Spring Boot + Thymeleaf),
publicado na Vercel. O servidor de vídeo (ingestão RTSP, gravação, IA) vem em módulos seguintes, numa VPS.

- Regras do projeto: [`SPEC.md`](SPEC.md)
- Mapa dos módulos: [`CAPABILITY-MAP.md`](CAPABILITY-MAP.md)
- Especificação do módulo atual: [`specs/SPEC-identity.md`](specs/SPEC-identity.md)
- Plano e tarefas: [`tasks/plan.md`](tasks/plan.md), [`tasks/todo.md`](tasks/todo.md)

## Requisitos

- Java 21
- Docker (só para o ambiente local; os testes não precisam de Docker)

## Rodar localmente

```bash
docker compose -f infra/dev/compose.yml up -d
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Painel em http://localhost:8080 · e-mails de teste em http://localhost:8025.

## Comandos

| O quê | Comando |
|---|---|
| Build completo (testes, formatação, cobertura) | `./mvnw -B clean verify` |
| Só testes | `./mvnw -B test` |
| Um teste | `./mvnw -B test -Dtest=NomeDaClasse` |
| Formatar o código | `./mvnw -B spotless:apply` |
| Imagem para a Vercel | `docker build -f Dockerfile.vercel -t horus-painel .` |

## Segredos

Nenhuma senha ou chave vai para o repositório. Em produção, tudo fica nas variáveis de ambiente da Vercel
(lista em [`docs/deploy.md`](docs/deploy.md), que chega na tarefa T3).
