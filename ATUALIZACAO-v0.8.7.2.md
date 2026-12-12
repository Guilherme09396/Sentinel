# Sentinel v0.8.7.2 — Clean View

Atualização incremental sobre v0.8.7.1. Em tela cheia, Ocultar recolhe os controles e mantém somente Mostrar no canto inferior direito, em uma faixa de 44 px fora da imagem. Toques no vídeo não restauram os controles; zoom e gestos existentes continuam independentes. O botão Mostrar e a tecla C restauram o painel sem reiniciar a sessão ou mudar o Replay. Sair da tela cheia restaura a interface normal.

Aplique os arquivos na raiz do projeto, execute `npm test` e `npm run deploy`. Feche e reabra o aplicativo espectador ou atualize o navegador. Não exige novo APK, Release ou migração. A versão do APK permanece 0.8.7.

Validação: 54 testes automatizados Node aprovados; Chromium em seis resoluções (360x800, 390x844, 844x390, 768x1024, 1280x800, 1920x1080) com sessão simulada: toque não revela, botão explícito, zoom, preservação do estado de Replay, teclado, saída de tela cheia e ausência de sobreposição do botão com a imagem. Android físico não testado.
