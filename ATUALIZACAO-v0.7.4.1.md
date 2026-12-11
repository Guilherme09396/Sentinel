# Sentinel 0.7.4.1 — correção de câmera e áudio

Aplicar sobre a v0.7.4. O pacote contém somente arquivos alterados; não substitui wrangler.jsonc, o banco, a configuração Firebase ou credenciais de pareamento.

## Correções
- `Map.size` é propriedade, não método. Corrigida a exceção na política de bitrate da câmera web.
- Câmera web solicita áudio ambiente mono sem cancelamento de eco, supressão de ruído ou ganho automático quando o usuário autoriza. Se não houver faixa de áudio, informa a falha em vez de continuar silenciosamente.
- Android: inicialização explícita da gravação WebRTC, reprodução local desabilitada no transmissor e ajustes de processamento de áudio. Indicador local de presença de som baseado em amostras PCM quando o microfone foi autorizado. Não salva, registra ou envia amostras de diagnóstico; apenas o pico agregado permanece em memória. O diagnóstico adiciona alguma atividade de processamento durante a captura de áudio.
- Visualização individual: botão Saída de áudio alternativa, usando a mesma faixa WebRTC em um elemento de áudio separado. A reprodução anterior é silenciada, e a saída alternativa é encerrada junto com a sessão e na perda de autorização. Não cria outra transmissão.
- Mantém a política Eco, autenticação, autorização, HTTPS e DTLS-SRTP existentes.

## Publicação
1. Extraia na raiz do projeto e substitua os arquivos.
2. `npm test` e `npm run deploy`.
3. `git add .`, `git commit -m "Sentinel v0.7.4.1 - Camera and Audio Fix"`, `git push origin main`.
4. GitHub Actions: aguarde a compilação e baixe Sentinel-Camera-v0.7.4.1-APK. Atualize os dois Androids, se aplicável, sem desinstalar a versão anterior quando possível.

## Validação
- Atualize o site (Ctrl+F5) e confirme a versão 0.7.4.1.
- Na câmera, marque Permitir/Capturar áudio ambiente antes de ativar e conceda permissão do microfone.
- No monitor, abra Controles e toque Ativar som. Ajuste o volume de mídia; se não ouvir, tente Saída de áudio alternativa. A prévia local da câmera é silenciada de propósito.
- Com um espectador conectado, leia o status do microfone no APK câmera e o diagnóstico de áudio nos Controles do espectador. Se persistir, envie essas duas mensagens, sem credenciais ou links privados.
- Testes locais: 35 testes Node aprovados; interface Chromium simulada de captura com áudio/vídeo, SDP com faixa de áudio, saída alternativa e limpeza após expiração da autorização, central e compartilhamento aprovados. Não há compilação Android nem teste de microfone/alto-falante físico neste ambiente. A origem da falha persistente de áudio no aparelho ainda não foi confirmada.
