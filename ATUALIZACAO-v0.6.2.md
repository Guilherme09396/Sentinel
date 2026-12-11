# Sentinel 0.6.2 — Vision

Atualização incremental sobre a v0.6.1 Firebase com a correção Auth Signup. Extraia na raiz do projeto existente, preservando `.git`, `wrangler.jsonc`, secrets e o Worker atual. Nenhuma migração ou alteração no Firebase. A correção Auth Signup não é substituída.

1. `npm test` e `npm run deploy`.
2. `git add .`, `git commit -m "Sentinel v0.6.2 - Vision"`, `git push origin main`.
3. No GitHub Actions, obtenha o artefato `Sentinel-Camera-v0.6.2-APK`. O workflow usa a variável existente `SENTINEL_SERVER_ORIGIN`. Não é necessário informá-la novamente.
4. Instale por cima do APK anterior se a assinatura coincidir. Builds debug do GitHub podem ter assinaturas diferentes; se o Android não permitir atualizar, não apague os dados sem considerar que o novo pareamento será necessário. O banco e os acessos no servidor não são removidos automaticamente.
5. Atualize o navegador/PWA. O novo cache de shell é v62.

## Mudanças
- Sensor físico de orientação no serviço Android, independente da rotação da interface; ajuste por câmera frontal/traseira e orientação do sensor. Sem nova negociação por espectador. Se o sensor não estiver disponível, mantém comportamento original. Se o fabricante suspender sensores com a tela bloqueada, a última orientação conhecida pode permanecer até a reativação do sensor.
- Monitor acompanha a proporção real do vídeo. No celular, vídeo horizontal expande automaticamente no viewport, simulando a posição horizontal inclusive com o monitor bloqueado em retrato. Pode sair, desativar o modo automático e ajustar zoom pelo controle na imagem. O botão Tela cheia solicita fullscreen nativo quando suportado; expansão automática não pode ocultar a interface do navegador sem gesto do usuário. Mantém a imagem inteira, podendo haver barras se as proporções forem diferentes.
- Pareamento com 8 caracteres aleatórios (alfabeto de 32 símbolos, sem I/O/0/1), apresentado como ABCD-2345. Aceita letras minúsculas e hífen. Continua válido por 5 min, de uso único, vinculado a sessão autenticada. Limites de 15 tentativas por IP e 300 globais por 5 min para resgate de código; em caso de abuso coletivo, novos pareamentos podem ficar temporariamente bloqueados. Tokens de dispositivo, sessão e mídia não foram encurtados. Códigos antigos de 24 caracteres não são aceitos para novos vínculos, mas dispositivos já vinculados continuam funcionando. Não compartilhe o código com desconhecidos.

## Teste físico
Com a rotação automática do celular câmera desligada, inicie a captura, assista em outro aparelho e gire a câmera para a esquerda, direita e retrato. Repita com a câmera frontal. Teste bloquear a tela, mover o aparelho e conferir a orientação; nem todos os Android disponibilizam eventos do sensor com tela apagada. Confira saída da tela expandida, zoom, desligamento e reconexão com a mesma identidade. Gere novo código para um novo aparelho, tente reutilizá-lo e confira a recusa.

## Validação de desenvolvimento
29 testes Node aprovados com armazenamento/provedor simulados; cinco resoluções Chromium com API e dimensões de vídeo simuladas; teste Java da matemática da orientação aprovado. APK não compilado neste ambiente; Android real, WebRTC real e deploy Cloudflare não validados nesta atualização.
