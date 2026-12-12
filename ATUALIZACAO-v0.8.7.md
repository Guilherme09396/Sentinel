# Sentinel v0.8.7 — Studio

Atualização incremental sobre v0.8.6. Extraia na raiz do projeto. Preserva o código de captura, os perfis de vídeo, Replay 640×360 e as permissões de servidor; não requer migrações, novas chaves Firebase/VAPID ou mudança de Worker.

## Alterações
- Central com resumo compacto e uma única grade de câmeras; clique na imagem ou em Abrir câmera para acessar o player completo (reaproveita peer autorizado quando possível). Destaque rápido ainda disponível pelo ícone de expansão do cartão. Paginação somente quando necessária. Gerenciar dispositivos abre uma página própria, com busca, atualização, vinculação e Acessos. Vigia permanece na navegação.
- Tela cheia: o elemento fullscreen é agora o contêiner `watch-stage`, não a imagem. Controles e Replay são irmãos do quadro de vídeo e possuem faixa própria, abaixo em retrato/desktop e lateral em telas horizontais baixas. A imagem é contida na área restante, sem controles sobrepostos. Gestos e zoom preservados; expansão automática desativada por padrão (opção ainda disponível).
- Replay: painel visível para proprietário mesmo antes de o canal abrir. Informa como ativar quando indisponível; linha do tempo fica habilitada somente ao receber trechos. Convidados não recebem painel de disponibilidade. A origem ainda exige habilitar Replay antes da captura. A análise de autorização e o canal WebRTC não foram relaxados. A interface verifica também a disponibilidade do canal após a conexão e evita reaproveitar canal fechado.
- Android: tela inicial de escolha de modo mais compacta; remoção do segundo controle nativo de tela cheia e do botão flutuante sobre a WebView. A tela cheia do player usa WebChromeClient existente; voltar continua suportado. Link de APK externo restrito a releases versionadas correspondentes do repositório Sentinel, com gesto do usuário; restante da navegação continua bloqueado. O APK 0.8.7 substitui o 0.8.6 quando publicado.
- Cache PWA versionado. Site e APK espectador compartilham a interface web; a nova compilação é necessária para remover o botão nativo redundante do APK e atualizar a tela inicial.

## Publicação
1. `npm test`
2. `git add .`
3. `git commit -m "Sentinel v0.8.7 - Studio"`
4. `git push origin main`
5. Acompanhe https://github.com/Guilherme09396/sentiel/actions e confira o APK gerado. Artefato `Sentinel-Camera-v0.8.7-APK`.
6. Se necessário, publique manualmente em https://github.com/Guilherme09396/sentiel/releases/new: tag `sentinel-v0.8.7`, título `Sentinel v0.8.7 — Studio`, arquivo `Sentinel-Android-v0.8.7.apk`, pre-release. Não substitua a release antiga. Confirme download em janela anônima antes do deploy. Se a assinatura não coincidir, o Android pode exigir reinstalação; preserve vínculo quando possível.
7. `npm run deploy` (npm install somente se dependências ainda não estiverem instaladas). Atualize a página com Ctrl+F5; no APK feche/reabra o espectador. Instale o APK 0.8.7. A câmera nativa 0.8.6 é compatível; atualize ambos para uniformizar, mas não há mudança no codificador/captura desta versão.

## Testar
- Navegador câmera: Câmera web → Replay · última hora → Ativar câmera. Mantenha a aba aberta e a tela ligada. Aguarde aproximadamente 20–60 segundos com gravação ativa. Se houver falha de gravação, confira a mensagem ao lado do Replay e a compatibilidade do navegador.
- Espectador proprietário: Central → toque na imagem → Replay · última hora abaixo do vídeo → escolha horário. Não há player extra. Se estiver indisponível mesmo com gravação ativa, toque Reconectar e confirme a versão 0.8.7. Convidados não têm acesso ao Replay.
- Tela cheia: use o botão Tela cheia abaixo do vídeo. Em telas horizontais baixas os controles ficam à direita, em vez de por cima. Saia por Sair ou Voltar (Android).
- O histórico continua temporário, sem áudio e sujeito ao limite de memória; não é salvo na nuvem. Não reinicie a câmera se quiser manter o histórico existente.

## Validação local
54 testes Node passaram; testes Chromium de layout (5 resoluções), Studio (6 resoluções, incluindo 844×390), Replay contínuo (mídia sintética e canal simulado), gravação web (MediaRecorder real e fonte sintética), Vigia web e UI (simulados), áudio, notificações, fullscreen, central multicâmeras e interface Android emulada via user-agent passaram. A compilação Android, funcionamento da tela cheia no WebView real e transferência remota de Replay não foram validados neste ambiente. Não foi medida latência real. Não foi possível confirmar a causa exata de ausência de Replay no aparelho do usuário; corrigida a ocultação do painel e mantida a indicação de estado.
