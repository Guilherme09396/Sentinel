# Sentinel v0.8.4.1 — Correção de conexão do Replay Android

Aplicar sobre v0.8.4. Hotfix exclusivo do servidor e dos testes; não modifica o APK, a interface nem o link público de download da v0.8.4.

## Causa reproduzida
A política de sinalização permitia SDP contendo `m=application ... UDP/DTLS/SCTP webrtc-datachannel` somente se a câmera fosse web (`r.webSid`) e o espectador fosse o proprietário. O APK v0.8.4 cria esse canal quando o Replay está habilitado para o proprietário. Assim, o servidor rejeitava com HTTP 400 a oferta inteira, inclusive as mídias de vídeo e áudio. Vigia e áudio não são necessários para reproduzir a rejeição.

## Correção
A autorização do canal passa a depender da identidade do espectador proprietário, independentemente do tipo de câmera. As verificações de credencial da câmera, sessão do espectador, epoch, DTLS/SRTP, DTLS/SCTP e fingerprint SHA-256 permanecem. Convidados não recebem permissão de Replay. Nenhum armazenamento de vídeo foi acrescentado. O endpoint /api/health passa a informar 0.8.4.1; o site e o APK continuam identificados como 0.8.4.

## Publicar
Extraia o ZIP na raiz do projeto, substituindo os arquivos indicados. Execute `npm test` e `npm run deploy`. Não altere Firebase, VAPID, banco, configuração do Worker ou APK. Opcionalmente, registre no Git com `git add .`, `git commit -m "Sentinel v0.8.4.1 - Replay signaling fix"` e `git push origin main`.

Após publicar, confirme a versão em `/api/health` no domínio do seu Worker. Saia da visualização no espectador e reabra os controles da câmera. Se necessário, reinicie o monitoramento na câmera, selecione áudio, Vigia e Replay e arme novamente o Vigia no painel. Reiniciar o monitoramento elimina o Replay temporário anterior. Aguarde o primeiro segmento completo (cerca de 20–45 segundos) para verificar a reprodução. Teste vídeo ao vivo e áudio (ative o som no espectador) antes de testar o Replay.

## Validação
O novo teste de regressão falhou com HTTP 400 no código original e passou após a correção. `npm test`: 54/54 aprovados, incluindo oferta e resposta com três mídias, Vigia armado e relatórios, bloqueio de convidados, rejeição de transporte sem DTLS e sem fingerprint, revogação da sessão e credenciais antigas. `git diff --check`: sem erros.

Não houve teste em aparelhos físicos, nem medição de desempenho simultâneo do codificador, Vigia e microfone. Se a transmissão continuar sem imagem após o deploy, teste 480p e informe o estado mostrado no aparelho câmera e no espectador. Este hotfix corrige a rejeição da sinalização, não garante disponibilidade de ICE, desempenho do encoder ou funcionamento físico do microfone.
