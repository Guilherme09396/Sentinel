# Sentinel v0.8.3 — Replay (beta web)

Aplicar sobre a v0.8.2. Atualização web/Worker, sem mudanças no APK nativo nem migrações. Preserve Firebase, VAPID, configuração Worker e vínculos existentes.

## Uso

1. No aparelho que funciona como câmera, entre em Câmera web, marque **Replay · última hora** e Ativar câmera. É opcional, independente do Vigia. Deixe a aba visível e a tela ligada. Não grava áudio. A captura permanece ativa mesmo sem espectadores; o consumo de energia aumenta.
2. Em outro aparelho, na conta do proprietário, abra a câmera individual (Controles/Visualizar). Se a conexão de dados for estabelecida, aparecerá **Replay · Última hora**. Aguarde o primeiro trecho, cerca de 20 segundos, e Atualizar. Selecione o horário pela linha do tempo ou lista e Reproduzir trecho. Anterior/Próximo e reprodução sequencial opcional. A central ao vivo continua disponível. Convidados não recebem o canal Replay.
3. No aparelho câmera, **Desativar Replay e apagar histórico** elimina o buffer e avisa espectadores ativos. Encerrar captura, fechar/ocultar a aba ou perder autorização também descarta o buffer. Para reativar, encerre e inicie a câmera com a opção marcada.

## Limites e privacidade

- Segmentos independentes de aproximadamente 20 s, vídeo apenas, meta de 200 kbit/s. Aproximadamente 90 MB por hora se respeitado o bitrate (não medido); limite de 128 MiB de dados de clipes, mais memória transitória do navegador. Segmentos de mais de 2 MiB ou duração anormal são descartados. Portanto, a janela é de **até** 60 minutos e pode conter lacunas ou ser menor.
- O trecho inteiro é retirado quando seu início chega a 60 minutos; bytes do buffer são zerados. O servidor não recebe bytes de vídeo, apenas a sinalização autenticada existente. O navegador guarda apenas em memória de aplicação, sem arquivos deliberados, IndexedDB, Firebase, R2 ou uploads de clipes. O navegador/SO podem usar memória virtual, arquivos temporários e cópias internas de mídia; não existe garantia de apagamento forense ou de execução pontual de timers quando o processo é suspenso. Ao voltar à atividade, a janela expirada é podada antes de disponibilizar trechos. Não é possível recuperar histórico após interrupção da câmera.
- Canal de dados SCTP sobre DTLS, permitido pelo backend apenas entre câmera web e sessão proprietária, com a validação DTLS-SRTP existente preservada. A transferência é por trecho, com limite de 2 MiB, verificação de lease e fila limitada; ao expirar a autorização ou fechar a tela, a reprodução é descartada. O espectador recebe o vídeo temporariamente em memória e o URL de reprodução é revogado. Não impede gravação externa ou captura manual previamente autorizada; a função manual de gravação existente continua separada.
- O replay não está disponível na captura Android nativa nesta versão. O espectador web/PWA é a plataforma prevista para validação; WebView do APK não validada. Sem garantia de replay com a tela apagada. Necessita conexão WebRTC direta compatível. Ainda não integra cliques de alertas Vigia ao histórico.

## Deploy

```
npm install
npm test
npm run deploy
git add .
git commit -m "Sentinel v0.8.3 - Replay Web"
git push origin main
```

Não regenere a chave VAPID. Não precisa reinstalar o APK. Reabra o site/PWA ou atualize com Ctrl+F5.

## Testes

- `npm test`: 53/53, incluindo expiração e zeragem dos bytes, limite, autorização exclusiva do proprietário, rejeição de SCTP não protegido, bloqueio para convidados e nativo, transferência simulada e cancelamento por lease.
- `python test/replay_browser_test.py`: gravação MediaRecorder e decodificação de vídeo sintético no Chromium, com intervalo acelerado para o teste.
- `python test/replay_ui_test.py`: seleção, solicitação e descarte com canal simulado em mobile e desktop.
- `python test/layout_test.py`: cinco resoluções, fluxos existentes (antes dos últimos ajustes internos ao buffer).
- Tentativa de estabelecer dois peers WebRTC locais no ambiente não abriu o canal ICE/DTLS; entrega remota real, funcionamento no Worker publicado, autonomia e retenção prolongada em dispositivo físico ainda não validados.
