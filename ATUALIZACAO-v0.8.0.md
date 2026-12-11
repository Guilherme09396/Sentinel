# Sentinel v0.8.0 — Vigia (beta)

Pacote incremental acumulado desde v0.7.3 Studio. Pode aplicar também sobre v0.7.4, v0.7.4.1, v0.7.4.2 ou v0.7.4.3. Inclui as correções Fast Connect, áudio, câmera web e notificações da série 0.7.4. Não inclui `.git`, `wrangler.jsonc`, banco, credenciais ou arquivos de dados. Preserve as suas configurações personalizadas; faça backup do código antes de substituir.

## Publicação

1. Extraia na raiz do projeto existente. Não exclua o Worker nem altere `SENTINEL_SERVER_ORIGIN` ou a chave Firebase.
2. Execute `npm test` e `npm run deploy`.
3. Execute `git add .`, `git commit -m "Sentinel v0.8.0 - Vigia"` e `git push origin main`.
4. No GitHub Actions, confira o workflow Sentinel Android APK. A etapa Download pinned Vigia model baixa o EfficientDet-Lite0 float32 versão 1 do repositório de modelos Google, por HTTPS. O modelo será incorporado ao APK na compilação; não é baixado em execução. O ZIP não contém o modelo, devido à indisponibilidade de DNS no ambiente de desenvolvimento. O workflow também inclui a dependência MediaPipe Tasks Vision 0.10.21.
5. Se a compilação passar, baixe `Sentinel-Camera-v0.8.0-APK` e extraia o APK. Instale sobre a versão anterior se as assinaturas forem compatíveis; não desinstale sem considerar a perda do vínculo local.
6. Atualize o site e reabra o modo espectador do APK. O novo APK é obrigatório no celular câmera para o Vigia. Não há migração nova de Durable Objects.

## Uso

- Na câmera Android, escolha Usar como câmera e marque **Permitir modo Vigia nesta câmera** antes de ativar o monitoramento. O recurso fica desmarcado em cada novo início por padrão.
- Na Central do proprietário, selecione a câmera e a quantidade esperada (0 a 8) de pessoas. Clique **Ativar Vigia** somente quando desejar a análise.
- Aguarde o estado **Análise local ativa**. Uma solicitação de ativação não comprova que o detector está funcionando.
- O Android analisa amostras de vídeo aproximadamente a cada quatro segundos, com modelo local de detecção de objetos filtrado para pessoas. A API recebe apenas contagens e estados. Duas amostras consecutivas acima do limite geram um evento, com deduplicação e limite de um alerta por minuto por câmera. A lista guarda até 30 eventos por câmera. A central consulta a API a cada 5 s enquanto houver câmera armada e estiver visível.
- O proprietário pode desativar remotamente. Fechar o serviço ou perder presença por mais de 22 s desarma o Vigia no servidor. É necessário armar novamente após retorno. A perda de rede ou de autorização interrompe a análise local; o painel diferencia espera, erro, aquecimento e offline. A análise é suspensa sob aquecimento severo.
- Para economizar energia, não há análise quando desarmado. Enquanto armado, a câmera física precisa capturar imagens mesmo sem espectadores. A captura usa o perfil econômico quando não há conexões de vídeo. Não habilita o microfone automaticamente. Nenhuma imagem é armazenada ou enviada pela função Vigia; transmissões ao vivo convencionais continuam com suas permissões e criptografia WebRTC.
- A correção de avisos flutuantes (4,5 s sucesso, 8,5 s erro, 12 s informação, botão × e supressão de repetições) está incluída. O histórico de alertas do Vigia permanece consultável. A notificação Android obrigatória do serviço de câmera não é escondida.

## Limites importantes

Vigia beta não reconhece identidade, idade, rosto, altura ou parentesco. Não utiliza fotos de crianças. Não detecta a substituição de uma pessoa por outra se a quantidade permanecer a mesma. Oclusões, pouca luz, ângulo, distância, amostragem e erros de classificação podem produzir omissões e alarmes falsos. Não é um alarme certificado nem substitui supervisão responsável de crianças. Use apenas em ambientes autorizados.

A análise funciona somente no novo APK câmera; o site e APK espectador controlam a função e mostram os eventos. A câmera web continua disponível para monitoramento convencional. Nesta versão os alertas aparecem no painel da Central aberto e visível e ficam no histórico; não há entrega push com app fechado, nem alertas de identidade individual. WebSockets, zonas de detecção, rastreamento, reconhecimento individual e demais etapas do roadmap não estão incluídos.

## Validação realizada

- 38/38 testes Node passaram (API simulada / armazenamento em memória), incluindo autorização exclusiva do proprietário, rejeição de relatório inválido ou antigo, contagem excedente, deduplicação, aquecimento, expiração e desarme.
- Teste Chromium de layout/navegação e Vigia com API simulada passou em 360x800, 390x844, 768x1024, 1280x800 e 1920x1080.
- Teste de notificações passou em 360x800 e 1280x800.
- Não foi possível baixar o modelo, compilar o Android ou executar inferência física neste ambiente. Não houve deploy real. Precisam ser validados: compatibilidade da dependência/modelo no GitHub, detecção local, qualidade da contagem, latência, tela apagada, temperatura, autonomia e entrega de alertas em condições reais. Não tratar como sistema de segurança pronto para uso crítico.

Referências técnicas: https://developers.google.com/edge/mediapipe/solutions/vision/object_detector e https://developers.google.com/edge/api/mediapipe/java/com/google/mediapipe/tasks/vision/objectdetector/ObjectDetector
