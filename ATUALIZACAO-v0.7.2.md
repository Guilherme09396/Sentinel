# Sentinel 0.7.2 — Live Center

Pacote incremental para aplicar sobre a v0.7.1 Audio & Privacy. Preserve `.git`, `wrangler.jsonc`, configurações de Firebase e credenciais locais. Não exclua o Worker nem desinstale o APK anterior se a assinatura permitir atualização.

## Publicação

```powershell
npm test
npm run deploy
git add .
git commit -m "Sentinel v0.7.2 - Live Center"
git push origin main
```

Confirme a versão 0.7.2 no site. Se estiver usando PWA, feche e abra novamente ou recarregue. No GitHub Actions, aguarde a compilação e baixe `Sentinel-Camera-v0.7.2-APK`. Instale no celular câmera e, caso utilize, no monitor Android. Não altere `SENTINEL_SERVER_ORIGIN`.

## Central ao vivo

- Todas as câmeras: prévias de até quatro por página, com as demais acessíveis por paginação. Câmeras indisponíveis mantêm o vínculo e não iniciam uma conexão até aparecerem online na lista.
- Minha central · 4: selecione um dispositivo em cada posição. A disposição é salva no navegador por conta (não sincronizada entre dispositivos). Não há credenciais de mídia no armazenamento do painel.
- Som: inicialmente silenciado. Ative apenas uma câmera por vez. Amplie para abrir os controles completos, zoom, orientação e gravação manual pelo navegador.
- Pausar prévias: encerra as conexões do painel para economizar recursos. Ao sair da central ou colocar o painel em segundo plano, as prévias são encerradas. Cada prévia ativa usa um dos três lugares de espectador da câmera correspondente; não é uma quarta conexão à mesma câmera. O retorno de uma câmera offline depende da atualização periódica da lista (15 s em primeiro plano), da rede e da negociação WebRTC.

## Áudio

O Android agora seleciona explicitamente o microfone (`AudioSource.MIC`) no módulo WebRTC. O seletor de captura continua opcional, com consentimento local; a escolha feita ao iniciar a captura é lembrada. O serviço distingue microfone aguardando, capturando ou com falha. No espectador, as teclas físicas de volume ajustam o volume de mídia. O painel individual usa estatísticas `inbound-rtp` para diagnosticar falta de pacotes ou nível de áudio não detectável.

1. Encerre o monitoramento antes de atualizar. Inicie com **Capturar áudio ambiente** marcado e permissão Android concedida. Confira a chave geral de acesso ao microfone do Android e use 480p para teste inicial.
2. Abra a câmera em outro dispositivo. Toque em **Ativar som** (ou **Som** na central), aumente o volume de mídia e fale próximo ao aparelho câmera.
3. Abra a visualização individual e leia os indicadores de áudio. Se houver falha, envie o texto da câmera e os indicadores do monitor, informe o modelo Android e se testou no Chrome ou APK. Não compartilhe credenciais nem registros contendo tokens.
4. Se continuar falhando, use `adb logcat -s SentinelCamera WebRtcAudioRecord WebRtcAudioTrack` com o aparelho conectado ao computador e depuração USB autorizada; o diagnóstico do serviço registra apenas a etapa da falha do microfone, não amostras de áudio. Revise e oculte dados privados antes de compartilhar logs.

O recurso captura o ambiente pelo microfone, não o áudio interno de outros aplicativos Android. Não captura áudio sem consentimento.

## Privacidade e desempenho

As novas prévias usam as mesmas rotas autenticadas, sessões individuais, verificação de autorização de 15 segundos e DTLS-SRTP. Não criam endpoints públicos de vídeo nem armazenamento de imagens. Não há garantia absoluta contra dispositivos comprometidos ou servidor de sinalização comprometido. Quatro câmeras simultâneas consomem internet, bateria e cotas do Worker; pause quando não estiver assistindo. Não foram alteradas migrações, configuração de autenticação ou limite de três espectadores por câmera.

## Validação

`npm test`: 33 testes de servidor (armazenamento simulado). Testes de interface Chromium: `python test/audio_ui_test.py`, `python test/unified_ui_test.py`, `python test/layout_test.py` e `python test/live_center_ui_test.py`. Estes usam API e faixas sintéticas; a negociação SDP e associação de faixas de quatro pares foram exercitadas, mas o transporte ICE não foi estabelecido no ambiente, portanto não houve comprovação de vídeo decodificado ou som audível simultâneo. A compilação do APK (SDK/Gradle não disponíveis), teste de microfone físico, rotação e transmissão real em quatro aparelhos continuam pendentes. Teste via GitHub Actions antes de considerar a correção concluída em produção.
