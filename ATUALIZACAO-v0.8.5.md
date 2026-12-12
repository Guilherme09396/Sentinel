# Sentinel v0.8.5 — Performance

Atualização incremental sobre v0.8.4 + correção v0.8.4.1. Inclui a correção de sinalização do Replay Android já presente no backend. Substitua os arquivos pelas mesmas rotas do ZIP. Não altera vínculos, Firebase, chaves VAPID ou schema. O Worker e o APK precisam ser atualizados.

## Mudanças
- Android: `DefaultVideoEncoderFactory` em lugar do encoder exclusivamente por software. O WebRTC pode escolher encoder por hardware quando disponível, com fallback por software quando suportado. Compatibilidade de cada telefone precisa ser testada.
- Android: vídeo ao vivo encaminhado antes das tarefas auxiliares. Replay e Vigia recebem amostras pequenas em I420, desacopladas da textura do sensor, sem reter a textura durante a codificação ou inferência assíncrona. A leitura inicial ainda ocorre no callback; a conversão RGB e a inferência do Vigia ocorrem no executor. Replay passa de até 8 para até 5 amostras/s quando há espectadores autorizados (8 em espera). Mantém 320x240, vídeo sem áudio, retenção máxima 60 min e 128 MiB.
- Android: evita reconfigurar a captura de 480p para a qualidade selecionada quando o primeiro espectador chega, ou quando sai. Enquanto Replay ou Vigia exigirem o sensor, mantém a qualidade escolhida, salvo proteção térmica; isso pode elevar o consumo em repouso nesses modos. Sensor continua suspenso quando não há demanda.
- Web: Replay usa canvas separado de 320x240, preserva proporção com barras, amostra até 8 FPS em espera / 5 FPS com espectadores. Fonte ao vivo permanece intacta. O Replay fica menos fluido e não altera o áudio ao vivo. Captura de canvas depende do navegador; se indisponível, Replay informa falha em vez de gravar em resolução integral. Vigia web ainda executa a inferência no thread principal.
- Limites máximos de bitrate ao vivo, Android/web: 480p 900 kbps, 720p 1800 kbps, 1080p 2800 kbps. Limite agregado teórico de vídeo 3600 kbps por câmera, repartido entre até 3 espectadores. WebRTC pode escolher bitrate inferior segundo a rede. Aumentar o teto pode elevar o consumo de internet e bateria; não é garantia de qualidade.
- Transferência Replay em blocos de 16 KiB com pausa de 35 ms nos dois modos, preservando verificação de autorização e limite de buffer. Pode levar mais tempo para carregar o histórico. Reconexão web tolera interrupções breves antes de renegociar; perda de autorização continua encerrando mídia sem tolerância adicional.
- Controles individuais mostram resolução decodificada, FPS e kb/s calculados entre amostras das estatísticas WebRTC; quadros descartados quando disponíveis. Não representam latência fim a fim. Sem envio de telemetria de mídia ao servidor.
- Download aponta para APK da nova versão e cache do shell atualizado. Não se publica automaticamente sem build bem-sucedido; repositório público necessário para o fluxo GitHub Releases atual.

## Publicação
1. Extraia na raiz do Sentinel. `npm test`.
2. `git add .`; `git commit -m "Sentinel v0.8.5 - Performance"`; `git push origin main`.
3. Confirme o build em https://github.com/Guilherme09396/sentiel/actions. Artefato `Sentinel-Camera-v0.8.5-APK`.
4. Verifique a Release `sentinel-v0.8.5` e o asset `Sentinel-Android-v0.8.5.apk`. Caso necessário, publique manualmente com os mesmos nomes. Não altere a visibilidade do repositório nem a assinatura do APK. Teste o link em janela anônima. Se a Release não estiver pronta, o link novo não funcionará.
5. `npm install` (se dependências ausentes); `npm run deploy`. Não gere VAPID novamente.
6. Atualize câmera e espectador, mantendo assinatura e dados existentes. Feche/reabra PWA/site. A parada da câmera elimina o Replay existente, como antes.

## Teste de campo recomendado
No mesmo ambiente Wi-Fi e distância, selecione 720p Equilibrada. Compare 2 minutos por configuração: só vídeo; vídeo + áudio; vídeo + áudio + Vigia armado; todas as opções + Replay. Observe resolução/FPS/bitrate/quadros descartados em Controles. Teste site e APK como espectadores e câmera web e nativa separadamente. Abra o Replay depois de 30–60 s e observe o vídeo ao vivo enquanto carrega o trecho. Repita em rede móvel. Se travar em todos os cenários, teste 480p. Se apenas com Replay/Vigia, envie os indicadores antes e depois de ativar; se somente em outra rede, investigar ICE/NAT e perda de pacotes. Não envie tokens, credenciais ou imagens privadas. Compare autonomia em intervalos iguais e condições térmicas semelhantes; não é possível quantificar economia sem aparelho.

## Validação local
- `npm test`: 54/54.
- `PowerPolicyTest`: 13 assertions.
- Chromium: gravação/decodificação sintética real, inclusive fonte 1280x720 e Replay 320x240, encerramento sem parar a fonte; UI de áudio com estatísticas simuladas; layout 360x800, 390x844, 768x1024, 1280x800, 1920x1080; central multicâmeras, Vigia, Replay, tela cheia e página de download.
- Limitações: não foi compilado APK neste ambiente; não foram testados hardware, precisão de IA, latência, fluxo remoto real ou consumo de bateria. A transferência Replay e a segurança de autorização são validadas por testes automatizados/simulações, não por transmissão entre celulares. Não altera a arquitetura de polling nem acrescenta TURN ou WebSockets.
