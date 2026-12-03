# Spec: Hórus, o Sentinela — MVP (regras comuns a todos os módulos)

Índice dos módulos e ordem: `CAPABILITY-MAP.md`. Cada módulo tem sua spec em `specs/SPEC-<module-id>.md`.
Fonte de requisitos: PRD "Software de Videomonitoramento com IA" (RF01–RF39) e Demo VMS.

## Objective
Painel web multiempresa para quem cuida de câmeras (dono da operação, operador de central, cliente):
cadastrar câmeras, ver ao vivo e gravado, receber alerta de IA filtrado e agir (assumir, sirene, encerrar).
Sucesso do MVP: piloto da pousada (4–6 câmeras Intelbras) rodando 30 dias com ≤ 3 falsos alertas/câmera/noite
e alerta chegando ao responsável em ≤ 10 s.

## Tech Stack
- Java 21, Spring Boot 4.1.3 (Spring MVC, Thymeleaf, Spring Security, Spring Data JPA/Hibernate, Validation, Mail, Session JDBC)
- PostgreSQL 16 (Neon na Vercel; Postgres embutido `zonky embedded-postgres` nos testes) · Flyway
- Maven (wrapper `./mvnw`) · Docker
- Front: Thymeleaf + HTMX (atualizações parciais) + CSS de tokens do guia de design (`static/css/tokens.css`)
- Servidor de vídeo (módulos video-pipeline e ai-detection): MediaMTX, MinIO, RabbitMQ, Python 3.12 + YOLO

## Commands
```
Build:        ./mvnw -B clean verify
Test:         ./mvnw -B test
Teste único:  ./mvnw -B test -Dtest=NomeDaClasseTest
Rodar local:  docker compose -f infra/dev/compose.yml up -d && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
Formatar:     ./mvnw -B spotless:apply
Imagem:       docker build -f Dockerfile.vercel -t horus-painel .
Deploy:       vercel deploy --prod   (via integração GitHub → Vercel)
```

## Project Structure
```
pom.xml, mvnw                 → build
Dockerfile.vercel             → imagem do painel para o runtime Container da Vercel
src/main/java/com/horus/
  config/                     → Security, Web, Mail, Session
  shared/                     → TenantContext, BaseEntity, erros, utilidades
  <modulo>/                   → um pacote por módulo do mapa (identity, cameras, access, …)
    web/                      → controllers MVC + DTOs de formulário (record)
    service/                  → regras de negócio
    domain/                   → entidades JPA e enums
    repository/               → Spring Data
src/main/resources/
  templates/<modulo>/         → páginas Thymeleaf
  templates/fragments/        → layout, menu lateral, componentes
  static/css/tokens.css       → tokens do guia de design (Twingate-like)
  db/migration/V*__*.sql      → Flyway
src/test/java/com/horus/      → testes espelhando os pacotes
infra/dev/compose.yml         → Postgres, Mailpit para desenvolvimento
infra/video/                  → compose do servidor de vídeo (módulos seguintes)
specs/                        → specs por módulo
tasks/                        → plan.md e todo.md
```

## Code Style
Pacote por funcionalidade, controller fino, regra no service, DTO como `record`, entidade nunca sai do controller.
```java
@Controller
@RequestMapping("/usuarios")
class UsuarioController {
    private final UsuarioService usuarios;

    UsuarioController(UsuarioService usuarios) { this.usuarios = usuarios; }

    @PostMapping("/convites")
    String convidar(@Valid ConviteForm form, BindingResult erros, RedirectAttributes flash) {
        if (erros.hasErrors()) return "identity/usuarios";
        usuarios.convidar(form.email(), form.papel());
        flash.addFlashAttribute("aviso", "Convite enviado para " + form.email());
        return "redirect:/usuarios";
    }
}

record ConviteForm(@NotBlank @Email String email, @NotNull Papel papel) {}
```
- Nomes de domínio em português (Empresa, Camera, Evento); termos técnicos do Spring em inglês.
- Injeção por construtor; sem Lombok; `final` em campos.
- Textos de tela em pt-BR, frases curtas, sem jargão sem explicação.
- Formatação: Spotless + Palantir Java Format.

## Testing Strategy
- JUnit 5 + AssertJ + Spring Boot Test; Postgres embutido (`io.zonky.test:embedded-postgres`, Postgres real, sem Docker) para repositórios e integração. Decidido em 03/12/2026: o ambiente de trabalho não tem Docker.
- Camadas: unidade (services), web (`@WebMvcTest` + MockMvc, incluindo segurança/CSRF), integração (fluxos ponta a ponta com banco).
- Todo requisito de segurança e de isolamento entre empresas tem teste que falha se a regra quebrar.
- Cobertura mínima de linhas: 80% nos pacotes `service` (JaCoCo no `verify`).
- CI: GitHub Actions roda `./mvnw -B clean verify` em todo push e PR.

## Boundaries
- Always: testes passando antes de cada commit; validar toda entrada; filtrar por empresa em toda consulta; segredos só em variáveis de ambiente; atualizar a spec antes de mudar o comportamento.
- Ask first: nova dependência fora da stack acima; mudança de esquema que apague dados; mudar provedor de hospedagem ou de banco; qualquer custo recorrente novo.
- Never: commitar segredo (senha do Gmail, chaves, URLs com senha RTSP); logar senha ou token; desligar CSRF; remover teste que falha sem aprovação; push direto em `main` sem testes verdes.

## Success Criteria (MVP inteiro)
- Painel publicado na Vercel, acessível por HTTPS, com login e 2FA.
- 1 câmera Intelbras (ou o vídeo de teste) visível ao vivo e gravada, com a gravação tocando no painel.
- Pessoa parada ≥ N s na área desenhada gera evento com foto, e-mail ao responsável e item na fila em ≤ 10 s.
- Usuário de uma empresa não vê nada de outra (teste automatizado).
- `./mvnw -B clean verify` verde no CI.

## Open Questions
- Servidor de vídeo: qual provedor (Hetzner, Contabo, Magalu Cloud, Oracle grátis)? Necessário só a partir do módulo video-pipeline.
