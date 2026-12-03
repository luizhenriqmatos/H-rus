# Capability Map: Hórus, o Sentinela — MVP ("Agora" do roadmap)

Fonte: PRD "Software de Videomonitoramento com IA" (épicos E1–E5, requisitos P0) e Demo VMS.
Objetivo do MVP: rodar o piloto da pousada (4–6 câmeras) com alerta real de pessoa na área do muro,
gravação fora do local e acesso por usuário. Meta do Portão 1: piloto ≥ 30 dias, custo por câmera medido,
≤ 3 falsos alertas por câmera por noite.

| Module id | Responsabilidade | Depende de |
|---|---|---|
| identity | Empresas (tenant), usuários, papéis (DONO, OPERADOR, CLIENTE, VISITANTE), login com 2FA, filtro por empresa em toda consulta | — |
| conta | Minha conta (perfil, senha, e-mail, códigos de recuperação do 2FA, sessões abertas, histórico de acesso) e Configurações da empresa (dados, segurança, auditoria) | identity |
| cameras | Clientes, locais e câmeras; cadastro por URL RTSP com teste de conexão; senha RTSP cifrada; retenção por câmera | identity |
| access | Grupos de acesso: quais câmeras cada usuário vê e em que dias/horários | identity, cameras |
| video-pipeline | Ponte (MediaMTX no Windows do cliente) envia por SRT ao MediaMTX da VPS; ao vivo em HLS; gravação na nuvem em clipes de 12 h por 30 dias; player e recorte de trecho | cameras |
| health | Monitor de saúde: online/offline por câmera, aviso de offline > 5 min | cameras, video-pipeline |
| ai-detection | Worker Python separado: pessoa/veículo em área desenhada, tempo de permanência, horário, nível de precisão; publica eventos na fila | video-pipeline |
| events-alerts | Fila de eventos com foto e clipe, assumir/encerrar com histórico, notificação (e-mail e push web), acionar sirene por webhook/relé | identity, cameras, health, ai-detection |
| web-ui | Painel Thymeleaf no design do Hórus: Central, Câmeras, IA da câmera, Gravações, Acessos | todos acima (entregue fatia por fatia, junto de cada módulo) |

Ordem de construção: identity → conta → cameras → access, video-pipeline → health, ai-detection → events-alerts
(web-ui é feito em fatias: cada módulo entrega a sua tela junto, não no fim)

Fora do MVP (vai para "Próximo"/"Depois" no PRD): agente local ONVIF, app nativo iOS/Android, placas,
contagem/mapa de calor, white label, cobrança, integração Moni/Sigma, API pública, PDF de ocorrência.

## Suposições (corrija agora ou sigo com elas)
1. Um único sistema Java 21 + Spring Boot 3 (MVC, Thymeleaf, Spring Security, JPA, DTOs em `record`), como no PRD.
2. Banco PostgreSQL 16 com migrações Flyway.
3. Vídeo fica fora do Java: MediaMTX recebe o RTSP e entrega ao vivo (HLS no MVP; WebRTC depois) e grava segmentos.
4. Armazenamento de gravação compatível com S3 (MinIO no desenvolvimento).
5. IA: worker Python com YOLO (modelo pequeno, em CPU no piloto) lendo o substream a 2–5 quadros/s; conversa com o Java por RabbitMQ.
6. Alerta no celular no MVP via notificação web (PWA) e e-mail, não app nativo.
7. **Hospedagem híbrida (decidido em 03/12/2026):**
   - **Vercel:** painel Spring Boot como imagem de contêiner (runtime Container, `Dockerfile.vercel`) + Postgres gerenciado (Neon, pelo Marketplace da Vercel). Sessões no banco (Spring Session JDBC), porque o contêiner desliga quando ocioso e pode ter várias instâncias.
   - **Servidor de vídeo (VPS pequeno):** MediaMTX, MinIO/S3, RabbitMQ e worker de IA, via Docker Compose. Fala com o painel por HTTPS (webhooks assinados) e pela fila.
   - Motivo: a Vercel não aceita entrada RTSP/TCP nem disco persistente.
8. Repositório: github.com/luizhenriqmatos/H-rus (vazio em 03/12/2026). CI no GitHub Actions rodando testes.
9. Para desenvolver e testar sem câmera real, uso um vídeo de teste publicado como RTSP pelo próprio MediaMTX.

## Respostas de 03/12/2026
- Publicação: Vercel (painel) + servidor de vídeo à parte (híbrido).
- Câmeras do piloto: Intelbras (RTSP padrão da marca).
- E-mail: Gmail por SMTP com senha de app, até ter domínio.
- Domínio: ainda não; usa o endereço *.vercel.app.

## Perguntas abertas (antigas)
1. **Onde publicar?** Opções que vejo: (a) VPS (ex.: Hetzner/Contabo/Magalu Cloud) com Docker Compose — mais barato e roda vídeo;
   (b) Railway — fácil, mas vídeo contínuo e disco ficam caros. Qual você tem ou prefere?
2. **Repositório:** crio um repositório novo no seu GitHub? Com que nome (ex.: `horus-sentinela`)?
3. **Câmeras do piloto:** já sabe marca/modelo das 4–6 câmeras da pousada e se elas têm RTSP? A internet de lá tem IP fixo ou vamos precisar do agente local já no MVP?
4. **E-mail de alerta:** usa algum serviço (Resend, SendGrid, SMTP do seu domínio)?
5. **Domínio:** tem domínio para o painel (ex.: painel.horus…)?

## Decisões de 03/12/2026 (levantamento de câmeras e IA)
- Novo módulo `conta` antes de `cameras` (pedido do Luiz após usar o painel).
- Piloto: 3 câmeras Intelbras. Servidor de vídeo: Qnax ou HostGator (em decisão).
- Ponte Hórus = PC (tipo NVR) no cliente, enviando o vídeo por conexão de saída.
- Plano Básico grava contínuo; plano Pro também gera alertas com IA. Gravação (decidido por Luiz, 03/12): um clipe novo a cada 12 horas, guardados por 30 dias (rotação mensal).
- IA: RF-DETR (Apache 2.0) no lugar do YOLO da Ultralytics (AGPL, exige licença paga em SaaS fechado). Suposição 5 atualizada.
- Levantamento completo: doc "Hórus — Levantamento: Minha conta, Configurações, Câmeras e IA" (claude.ai/artifact/5JTZYCdW4Z6sCYuaGpaV5Z).

## Decisões de 03/12/2026 (tarde)
- Gravação **na nuvem** (opção A): tudo gravado na VPS; custo de armazenamento repassado ao cliente (painel mostra espaço por câmera).
- Ponte roda em **Windows**; internet fornecida pelo cliente.
- `cameras` e `video-pipeline` especificados juntos em `specs/SPEC-cameras.md` (aguardando aprovação).
