# Sentinel v0.7.4 — Efficiency

Atualização incremental da v0.7.3 Studio. Não inclui alterações em wrangler.jsonc, Firebase, configuração do repositório ou migrações. Mantém identidade, permissões, criptografia DTLS-SRTP e a verificação contínua de autorização de 15 segundos.

## Instalação
1. Faça uma cópia da pasta atual. Extraia o ZIP na raiz do projeto v0.7.3, substituindo os arquivos.
2. `npm test` e `npm run deploy`.
3. `git add .`, `git commit -m "Sentinel v0.7.4 - Efficiency"`, `git push origin main`.
4. No GitHub Actions, baixe `Sentinel-Camera-v0.7.4-APK` após a compilação. Atualize ambos os aparelhos. Preserve o APK anterior e as credenciais; não desinstale sem necessidade.

## Economia e desempenho
- Android câmera: inicializa os recursos WebRTC e mantém o serviço em primeiro plano, mas não abre a captura física de vídeo até receber uma lista de espectadores autorizados. Quando a lista fica vazia ou a comunicação falha, desabilita as faixas e suspende a captura. O serviço, notificação, sensor de orientação e wake lock parcial permanecem ativos para permitir a retomada. A operação depende das políticas de energia e permissões de cada aparelho.
- Perfis: Eco (480p/15 fps), Equilibrada (720p/20 fps), Detalhe (1080p/24 fps). Padrão Eco; preferência persistida no APK. São alvos de captura, não garantia de resolução real. Em Android 10 ou superior, a condição térmica severa aciona 480p/12 fps; o perfil é restaurado após resfriamento, com histerese. Limitação de bitrate de vídeo por perfil e por quantidade de espectadores, quando aceita pela implementação WebRTC. Tetos de 600 kbps, 1,2 Mbps e 2,2 Mbps por espectador, com orçamento total pretendido de 2,4 Mbps de vídeo por câmera. Não inclui áudio, sinalização ou overhead de transporte. O codec por software anterior permanece para evitar uma mudança não validada no Android.
- Web: faixas de mídia desabilitadas quando ociosa ou sem autorização, perfis de FPS e limites de bitrate. O navegador pode continuar mantendo o hardware ativo, e a captura exige a página visível. A prévia local fica escura em espera. Espectador individual e grade liberam conexões ao ocultar a página. Diagnóstico de áudio a cada 5 s em vez de 2 s.
- Central: botão Eco em foco libera conexões das demais câmeras ao ampliar uma; ao voltar à grade, reconecta. Preferência por conta no armazenamento local. Desligado por padrão para manter alternância rápida, ligue para economizar energia.
- Sinalização: consulta ociosa 6 s em vez de 4 s (14.400 versus 21.600 consultas/dia por câmera, estimativa sem RTT ou outras chamadas). Negociação rápida de 1 s e consulta ativa de 3 s preservadas. Pode aumentar a descoberta inicial em até cerca de 2 s em condições ideais, mais o tempo de reabrir o sensor. Não alteramos os prazos de autorização, expiração e revogação.
- Atividade: em Acessos > Consultar atividade, somente proprietário consulta sessões autorizadas e até 50 eventos recentes de entrada/saída. Não prova que houve reprodução. Não retorna tokens, mídia ou dados de IP. Eventos anteriores à atualização não são recuperados. Não é auditoria imutável.

## Validação
35 testes Node passaram. 13 verificações da política de energia/bitrate passaram em Java. Chromium: 5 resoluções, fluxo de autorização, atividade, zoom, compartilhamento, captura web com faixas pausadas, grade com mídia sintética e Eco em foco liberando 3 sessões e restaurando a grade. Não foi compilado o APK neste ambiente; a reabertura física da câmera com tela apagada, estabilidade de áudio, ajuste térmico, bitrate real, autonomia e latência em celulares continuam pendentes. Não houve deploy Cloudflare.

## Teste de aceitação
- Ative Eco no Android câmera, com microfone autorizado se desejar áudio. Bloqueie a tela; sem espectadores, confirme o estado Em espera econômica. Abra o monitor, confira vídeo e áudio, encerre a visualização e confirme retorno à espera.
- Teste 3 espectadores e revogue um durante a transmissão. Verifique as permissões e a atividade. Confirme que encerrar a câmera não remove o vínculo.
- Na central, ligue Eco em foco, amplie uma câmera, volte para grade. Alterne aplicativos e confirme que o vídeo não continua em segundo plano no espectador.
- Compare v0.7.3 e v0.7.4 no mesmo aparelho, rede e temperatura, por 60 minutos sem espectadores e 60 minutos com um espectador em 480p. Anote % de bateria, aquecimento e tempo até primeiro quadro. Não confunda porcentagem de consultas com economia de bateria.
- Para monitoramento contínuo, use alimentação e ventilação adequadas; não desative globalmente as proteções de energia do Android. Caso a retomada com a tela apagada falhe, teste com a tela ligada e reporte o modelo e status do serviço. Para rollback, preserve o ZIP anterior e as versões do Worker. Não desinstale o APK sem backup/novo pareamento.

## Próximas fases
WebSockets autenticados com hibernação e fallback, controle remoto, telemetria detalhada, detecção de movimento, notificações, temas, distribuição assinada e verificação criptográfica independente do servidor ainda não fazem parte desta atualização. Detecção de movimento contínua exigirá modo separado que mantenha a captura ativa, com maior custo de energia. A criptografia atual protege mídia em trânsito; continua confiando na sinalização e não elimina riscos de endpoints comprometidos.
