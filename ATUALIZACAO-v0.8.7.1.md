# Sentinel v0.8.7.1 — Clean View

Atualização incremental sobre v0.8.7. Somente interface web (também carregada pelo APK espectador existente). O backend, a versão nativa e a Release do APK permanecem em 0.8.7.

## Utilização

- Abra uma câmera e entre em Tela cheia.
- Clique em **Ocultar** na barra de controles. A linha do tempo, os botões e os indicadores sobre o vídeo desaparecem e a imagem ocupa toda a área disponível, respeitando sua proporção original.
- Um toque/clique curto na imagem restaura os controles (após cerca de 380 ms, para distinguir o toque duplo de zoom). No teclado, C alterna o modo; Enter/Espaço também restauram quando o vídeo está focado.
- A ação não troca a fonte, pausa o Replay, altera o áudio ou fecha a conexão. Avisos indispensáveis de indisponibilidade/carregamento continuam visíveis. Sair da tela cheia restaura os controles.

## Publicar

Extraia o ZIP na raiz do projeto v0.8.7. Execute `npm test` e `npm run deploy`. Feche e reabra o APK espectador e atualize a página web. O cache do service worker foi incrementado. Não é necessário recompilar o APK nem criar Release. O link de download permanece na v0.8.7.

## Validação

54 testes Node aprovados; testes Chromium de tela cheia em 360x800, 390x844, 844x390, 768x1024, 1280x800 e 1920x1080: área de vídeo ocupa o estágio inteiro, restauração por toque/clique, duplo clique de zoom, preservação do estado simulado do Replay e da fonte, teclado e restauração ao sair. Também passaram os testes Studio e fullscreen/download. Não foi testado em Android físico ou com transmissão remota real.
