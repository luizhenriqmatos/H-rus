# Spec: módulos `cameras` e `video-pipeline` (Ponte, câmeras, ao vivo e gravação)

Regras comuns em `SPEC.md`. Depende de `identity` e `conta`. Decisões do Luiz em 03/12/2026:
gravação **na nuvem** (opção A, custo repassado ao cliente), clipe novo a cada **12 h**, guardado **30 dias**,
Ponte = PC (tipo NVR) do cliente com **Windows**, internet fornecida pelo cliente, piloto com 3 câmeras Intelbras.

Os dois módulos saem juntos porque um não se testa sem o outro: `cameras` cadastra, `video-pipeline` leva o vídeo.

## Objetivo
O dono cadastra a Ponte e as câmeras no painel, instala a Ponte no PC do cliente com um único pacote, e a partir daí
o vídeo de cada câmera chega ao servidor de vídeo, é gravado em clipes de 12 h por 30 dias e pode ser visto ao vivo
e nas gravações pelo navegador — só por quem é da empresa.

## Como o vídeo anda (arquitetura)
```
Câmera Intelbras ──RTSP (rede local)──> Ponte (PC Windows do cliente)
   Ponte = MediaMTX como serviço do Windows; só faz conexão de SAÍDA, sem abrir porta no roteador
Ponte ──SRT cifrado (saída, internet do cliente)──> Servidor de vídeo (VPS)
   VPS = MediaMTX + Caddy (HTTPS) via Docker Compose; grava em disco
Navegador ──HTTPS──> VPS (ao vivo em HLS; gravação pelo servidor de playback)
Painel (Vercel) ──HTTPS──> VPS (API de controle: status, lista de gravações)
```
- **RTSP**: o "link" de vídeo da câmera. **SRT**: protocolo de envio de vídeo pela internet que aguenta perda de pacote e é cifrado.
- **MediaMTX**: servidor de vídeo de código aberto (MIT), um único executável que roda em Windows e Linux.
- **HLS**: vídeo em pedacinhos por HTTPS; funciona em qualquer navegador e rede, com 2–5 s de atraso.
- Só o fluxo principal (alta qualidade) sobe da Ponte. O ao vivo reusa o que já chega na VPS: assistir não gasta mais internet do cliente.
- O vídeo não passa pela Vercel (ela não aceita RTSP/SRT nem disco). O painel só gera as permissões e lista os dados.

## Histórias
1. Como **DONO**, cadastro uma Ponte (nome, local) e baixo o **pacote de instalação** para Windows (MediaMTX + configuração + script).
   No PC do cliente, rodo o script como administrador e a Ponte vira um serviço que liga sozinho com o Windows.
2. Como **DONO**, cadastro uma câmera numa Ponte: nome, local, IP, porta, usuário e senha da câmera, canal/fluxo.
   O caminho RTSP já vem preenchido no padrão Intelbras (`/cam/realmonitor?channel=1&subtype=0`) e pode ser editado.
3. Como **DONO**, clico **Testar conexão** e vejo se a câmera está mandando vídeo (online, resolução, codec) ou o motivo da falha.
4. Como **DONO**, ao mudar câmeras, baixo o pacote atualizado (ou a Ponte busca sozinha — ver Pergunta 4).
5. Como **qualquer usuário da empresa**, vejo a lista de câmeras com status (online/offline, desde quando) e um **mosaico ao vivo**.
6. Como **qualquer usuário da empresa**, abro **Gravações**: escolho câmera e dia, vejo os clipes de 12 h
   (00:00–12:00 e 12:00–24:00 no fuso da empresa), assisto, pulo para um horário e baixo um **trecho** (início + duração, até 30 min) em MP4.
7. Como **DONO**, desativo uma câmera: para de gravar; as gravações existentes seguem a regra de 30 dias.
8. Como **DONO**, vejo o **espaço usado** por câmera e no total (base para repassar o custo ao cliente).

## Regra de gravação
- Gravação contínua de toda câmera ativa, em fMP4 (formato que não corrompe se a energia ou a internet cair no meio).
- **Clipe de 12 h**: o MediaMTX grava em segmentos de 12 h (`recordSegmentDuration: 12h`); o clipe fecha e um novo começa.
  Se a Ponte cair, o clipe em curso fecha e outro abre quando ela volta — a falta fica visível na linha do tempo.
- **30 dias**: o MediaMTX apaga sozinho o que passar de 30 dias (`recordDeleteAfter: 720h`). Sem ação manual.
- Estimativa de espaço (para orçar a VPS): ~0,45 GB/h por câmera a 1 Mbps → ~325 GB/câmera/30 dias;
  a 2 Mbps, ~650 GB. Piloto de 3 câmeras: **1 a 2 TB**. Recomendação: configurar as Intelbras em **H.265, 1080p, 1–2 Mbps**.

## Modelo de dados (Flyway V4)
| Tabela | Colunas |
|---|---|
| `ponte` | id, empresa_id, nome, local, hash_segredo (SHA-256), criada_em, ultimo_contato_em |
| `camera` | id, empresa_id, ponte_id, nome, local, ip, porta (padrão 554), caminho_rtsp, usuario, senha_cifrada (AES-GCM, `Cifra`), ativa, criada_em |

Caminho do vídeo na VPS: `e<empresaId>/c<cameraId>` — separa empresas também no disco.
Auditoria ganha: PONTE_CRIADA, PACOTE_BAIXADO, CAMERA_CRIADA, CAMERA_ALTERADA, CAMERA_DESATIVADA, TRECHO_BAIXADO.

## Segurança
- **Ninguém abre porta no roteador do cliente**: a Ponte só faz conexões de saída.
- A senha da câmera fica cifrada no banco; só sai dentro do pacote da Ponte (que fica no PC do cliente, na mesma rede da câmera).
- A Ponte publica com um **JWT** de longa duração assinado pelo painel, que só permite publicar nos caminhos da própria empresa.
  Recriar a Ponte troca o segredo e invalida o antigo.
- Quem assiste recebe do painel um **JWT de leitura** de 10 min, só para as câmeras da própria empresa
  (depois, o módulo `access` limita por câmera e horário). A VPS confere a assinatura pela chave pública do painel (JWKS).
- **JWT**: um "crachá" digital assinado; a VPS confere a assinatura sem precisar perguntar ao painel a cada pedido.
- API de controle e de playback da VPS só por HTTPS (Caddy com certificado automático) e com token.
- CSP do painel passa a permitir o domínio da VPS em `media-src`/`connect-src`.

## Telas e rotas
| Rota | O que faz | Quem |
|---|---|---|
| GET `/cameras` | Lista com status + mosaico ao vivo | logado |
| GET/POST `/cameras/nova`, `/cameras/{id}` | Cadastrar/editar câmera | DONO |
| POST `/cameras/{id}/testar`, `/cameras/{id}/desativar` | Ações | DONO |
| GET `/cameras/{id}/ao-vivo` | Uma câmera em tela cheia | logado |
| GET/POST `/pontes`, GET `/pontes/{id}/pacote` | Pontes e pacote de instalação (.zip) | DONO |
| GET `/gravacoes?camera=&dia=` | Clipes do dia + player | logado |
| GET `/gravacoes/trecho?camera=&inicio=&duracao=` | Baixar trecho MP4 | logado |
| GET `/.well-known/jwks.json` | Chave pública para a VPS | público |

Menu: **Câmeras** e **Gravações** deixam de ser itens apagados.

## Comandos
```
Painel:  ./mvnw -B clean verify          (testes + cobertura + Spotless)
VPS:     docker compose -f infra/video/compose.yml up -d
Ponte:   powershell -ExecutionPolicy Bypass -File instalar-ponte.ps1   (no PC do cliente, como administrador)
Teste local sem câmera: MediaMTX publicando um vídeo de teste como RTSP (já previsto no CAPABILITY-MAP)
```

## Estrutura
```
src/main/java/com/horus/cameras/...        cadastro de Ponte e câmera, pacote, status
src/main/java/com/horus/video/...          JWT/JWKS, cliente da API do MediaMTX, gravações e trechos
infra/video/        compose.yml, mediamtx.yml, Caddyfile (VPS)
infra/ponte/        mediamtx.yml (modelo), instalar-ponte.ps1, WinSW (serviço do Windows)
```

## Testes
- Unidade: montagem do caminho RTSP Intelbras, geração do `mediamtx.yml` da Ponte, JWT (claims e validade), cálculo dos clipes de 12 h no fuso.
- Integração (embedded Postgres + MockMvc): DONO cadastra/edita/desativa; OPERADOR/CLIENTE não cadastram (403);
  empresa B não vê câmera nem gravação da empresa A (404); pacote só sai para o DONO e é auditado.
- Integração com vídeo real: MediaMTX em contêiner de teste recebendo um vídeo de teste; confere gravação, lista e trecho.
- Manual no piloto: 3 câmeras por 72 h; queda de internet do cliente e volta; queda de energia do PC.
- Cobertura ≥ 80% nos services (mesma regra do CI).

## Limites
- **Sempre:** testes antes de commit; senha de câmera só cifrada; um tenant nunca vê caminho de outro.
- **Perguntar antes:** mudar o formato do JWT ou das portas da VPS; qualquer custo novo de nuvem.
- **Nunca:** pedir que o cliente abra porta no roteador; gravar senha de câmera em texto no banco ou em log; commitar segredos.

## Critérios de sucesso
1. Com o pacote instalado num Windows, a Ponte volta sozinha depois de reiniciar o PC.
2. Câmera cadastrada aparece online em até 30 s; com senha errada, o teste mostra "usuário ou senha da câmera inválidos".
3. Ao vivo abre em até 5 s no Chrome do celular e do computador, com atraso de até 5 s.
4. Gravação contínua: clipes de 12 h na lista; nada além de 30 dias no disco; buraco visível quando a Ponte cai.
5. Trecho de 5 min baixa em MP4 e toca no Windows e no celular.
6. Link de vídeo copiado e aberto depois de 10 min, ou por outra empresa, é recusado.
7. Painel mostra o espaço usado por câmera.
8. CI verde e publicado (painel na Vercel, VPS no ar).

## Perguntas abertas
1. **VPS:** o plano escolhido (Qnax ou HostGator) tem **1–2 TB de disco** e permite Docker? Se o disco for pequeno, a alternativa
   é VPS pequena + armazenamento de objetos (tipo S3) cobrado por GB — mudo a gravação para enviar os clipes fechados para lá.
2. **Alinhamento dos clipes:** aceita que o clipe de 12 h comece quando a câmera conectou (ex.: 08:13–20:13)? Alinhar exatamente em
   00:00/12:00 exige um passo extra; valido isso no primeiro teste e, se o MediaMTX não alinhar sozinho, faço o corte por agendamento.
3. **Áudio:** grava o áudio das câmeras que tiverem microfone? (Padrão proposto: não.)
4. **Atualizar a Ponte:** no MVP, mudou câmera = baixar e rodar o pacote de novo. Depois, a Ponte busca a configuração sozinha. OK?
5. **Quem cadastra:** só o DONO, ou o OPERADOR também?
6. **Modelos das câmeras:** você vai mandar; o caminho RTSP padrão Intelbras já cobre a maioria.

## Fora deste módulo
Permissão por câmera e horário (`access`), alerta de câmera offline por e-mail (`health`), IA RF-DETR e alertas do plano Pro
(`ai-detection`, `events-alerts`), PTZ, áudio bidirecional, cobrança automática por GB.
