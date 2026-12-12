# Sentinel v0.8.6 — Performance / Replay contínuo (beta)

Aplicar sobre v0.8.5. Atualização incremental; não substitui o projeto inteiro. Requer APK novo na câmera Android; atualize também o espectador para manter as versões alinhadas. Não há migração nem novas chaves.

## Reprodução
- Uma única área visual: a imagem histórica substitui a imagem ao vivo, inclusive em tela cheia. A conexão ao vivo continua autorizada e disponível para retorno rápido; fica sem som durante Replay, que ainda é somente vídeo.
- Linha do tempo por horário, busca dentro do segmento, pausa, saltos de 10 s e botão Ao vivo. A lista de gravações é atualizada periodicamente. O próximo segmento é solicitado enquanto o atual toca e preparado em um segundo elemento de vídeo oculto, limitado a um segmento à frente. Nenhum seletor de segmentos é necessário. Internamente os segmentos continuam necessários para expiração, segurança e memória.
- Se a conexão não entregar o próximo segmento a tempo, a reprodução aguarda; se houver intervalo real na captura, o sistema informa e não inventa vídeo. Não é uma garantia de transição sem pausas.
- Histórico de acesso exclusivo do proprietário, sem gravação no servidor. Ao sair, expirar ou perder autorização, URLs temporárias são revogadas e buffers controlados são limpos; não há garantia de apagamento forense de cópias internas do navegador/SO.

## Qualidade e desempenho
- Ao vivo: mantidos os perfis 480p/15 fps/900 kbps, 720p/20 fps/1,8 Mbps, 1080p/24 fps/2,8 Mbps e os limites por espectadores. Preferência WebRTC por preservar FPS e adaptar resolução quando suportado; não garante FPS nem latência. Aceleração de hardware existente mantida.
- Replay: resolução-alvo 640×360 (antes 320×240), até 10 FPS sem espectadores e até 8 FPS com espectadores, bitrate pretendido 400 kbps (antes 200). Proporção preservada com barras quando necessário; a fonte real pode ter menos detalhes. Android otimiza cópia por linhas quando a geometria permite. Web preserva a fonte ao vivo e grava uma cópia reduzida.
- 400 kbps por 60 min ≈ 180 MB (171,7 MiB), sem overhead. Teto 192 MiB; navegador com deviceMemory <= 2 usa 96 MiB. Android limita pelo heap disponível (um terço do heap máximo, mínimo de 16 MiB, teto de 192 MiB). O histórico poderá ser menor que 60 min e varia com o bitrate efetivo, RAM e disponibilidade. A análise Vigia, codificação e captura contínuas ainda consomem energia e CPU; qualidade maior pode aumentar consumo. Não atribuir todo travamento à internet.
- Transferência por WebRTC autenticado, com backpressure e limite de tamanho; o prefetch pode disputar banda com vídeo ao vivo, especialmente em upload lento. Mantidas proteções térmicas e de sessão. Não há TURN novo nem WebSockets nesta versão.

## Publicação
1. Extraia o ZIP na pasta do projeto.
2. `npm test`
3. `git add .`
4. `git commit -m "Sentinel v0.8.6 - Replay continuo"`
5. `git push origin main`
6. Actions: Sentinel-Camera-v0.8.6-APK. Se publicação automática não ocorrer, anexe Sentinel-Android-v0.8.6.apk à tag sentinel-v0.8.6 (repositório público). Preserve a assinatura para atualizar sem desinstalar.
7. `npm run deploy` (mantém Firebase, VAPID, endereço do Worker e vínculos). Instale o novo APK. Se houver erro HTTP 429 na resolução Gradle, não confunda com erro do código; reexecute posteriormente.
8. Câmera: autorize Replay, ative monitoramento; aguarde primeiro segmento. Espectador proprietário: Central > Controles; arraste a linha do tempo, veja a reprodução avançar, volte Ao vivo. Teste também Vigia e áudio simultâneos, compare 720p e 480p, compare FPS/bitrate nos controles e observe autonomia/aquecimento.

## Validação realizada
- npm test: 54/54.
- Java isolado ReplayBuffer: limite de RAM, expiração, zeragem e primeiro quadro-chave.
- Chromium com vídeo sintético real: gravação 640×360 independente da fonte 1280×720, decodificação, busca, pré-carregamento, avanço automático, mesmo palco, retorno ao vivo; canal de dados simulado.
- Testes de layout em 360×800, 390×844, 768×1024, 1280×800, 1920×1080; central, Vigia, tela cheia, áudio.
- Pendente: compilação completa do APK (SDK ausente), codificador Android físico, transferência real via internet e medições de FPS, latência, consumo e fluidez. O download será disponibilizado após a Release existir; não foi publicado por nós.
